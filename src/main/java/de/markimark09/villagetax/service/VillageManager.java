package de.markimark09.villagetax.service;

import de.markimark09.villagetax.BlockKey;
import de.markimark09.villagetax.Messages;
import de.markimark09.villagetax.Settings;
import de.markimark09.villagetax.VillageTaxPlugin;
import de.markimark09.villagetax.VillageTaxPoint;
import de.markimark09.villagetax.logic.NameValidator;
import de.markimark09.villagetax.logic.PayoutSchedule;
import de.markimark09.villagetax.storage.VillageStorage;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Zentrale Dorf-Verwaltung. ALLE Methoden dürfen nur auf dem Main-Thread laufen
 * (Bukkit-Scheduler, Events, Befehle); die Datenstrukturen sind bewusst nicht synchronisiert.
 */
public final class VillageManager {

    public enum CreateStatus { CREATED, NO_STRUCTURE, ALREADY_EXISTS, NO_PERMISSION, LIMIT_REACHED, WORLD_DISABLED }

    public record CreateResult(CreateStatus status, VillageTaxPoint village) { }

    public enum PayoutStatus { PAID, PARTIAL, NOTHING_PENDING, CHEST_FULL, CHEST_UNAVAILABLE }

    public record PayoutResult(PayoutStatus status, int amount) { }

    private final VillageTaxPlugin plugin;
    private final VillageStorage storage;
    private final Map<String, VillageTaxPoint> villages = new LinkedHashMap<>();
    private final Map<BlockKey, VillageTaxPoint> byBeacon = new HashMap<>();
    private final Map<BlockKey, VillageTaxPoint> byChest = new HashMap<>();
    private final Set<String> failedVillages = new HashSet<>();

    private PayoutSchedule schedule = new PayoutSchedule(12000, 6000);
    private BukkitTask processTask;
    private BukkitTask saveTask;
    private boolean dirty;

    public VillageManager(VillageTaxPlugin plugin) {
        this.plugin = plugin;
        this.storage = new VillageStorage(plugin);
    }

    // ==================== Lebenszyklus ====================

    public void start() {
        for (VillageTaxPoint village : storage.load(plugin.settings().defaultRadius).values()) {
            if (byBeacon.containsKey(village.beaconKey())) {
                plugin.getLogger().warning("Doppelter Beacon bei Dorf " + village.id() + ", wird ignoriert.");
                continue;
            }
            index(village);
        }
        scheduleTasks();
    }

    public void reload() {
        scheduleTasks();
    }

    public void shutdown() {
        cancelTasks();
        if (dirty) {
            dirty = false;
            storage.saveAsync(villages.values());
        }
        storage.close();
    }

    private void scheduleTasks() {
        cancelTasks();
        Settings s = plugin.settings();
        schedule = new PayoutSchedule(s.payoutIntervalTicks, s.payoutOffsetTicks);
        processTask = Bukkit.getScheduler().runTaskTimer(plugin, this::processAll, s.processIntervalTicks, s.processIntervalTicks);
        long autosaveTicks = s.autosaveSeconds * 20L;
        saveTask = Bukkit.getScheduler().runTaskTimer(plugin, this::saveIfDirty, autosaveTicks, autosaveTicks);
    }

    private void cancelTasks() {
        if (processTask != null) {
            processTask.cancel();
            processTask = null;
        }
        if (saveTask != null) {
            saveTask.cancel();
            saveTask = null;
        }
    }

    private void saveIfDirty() {
        if (dirty) {
            dirty = false;
            storage.saveAsync(villages.values());
        }
    }

    private void index(VillageTaxPoint village) {
        villages.put(village.id(), village);
        byBeacon.put(village.beaconKey(), village);
        byChest.put(village.chestKey(), village);
    }

    // ==================== Abfragen ====================

    public int count() {
        return villages.size();
    }

    public VillageTaxPoint get(String id) {
        return villages.get(id);
    }

    public VillageTaxPoint findByChest(BlockKey key) {
        return byChest.get(key);
    }

    /** Admins und Konsole sehen alle Dörfer, Spieler nur ihre eigenen. */
    public List<VillageTaxPoint> visibleTo(CommandSender sender) {
        if (!(sender instanceof Player) || sender.hasPermission("villagetax.admin")) {
            return new ArrayList<>(villages.values());
        }
        UUID uuid = ((Player) sender).getUniqueId();
        List<VillageTaxPoint> result = new ArrayList<>();
        for (VillageTaxPoint village : villages.values()) {
            if (uuid.equals(village.ownerUuid())) {
                result.add(village);
            }
        }
        return result;
    }

    public boolean canManage(CommandSender sender, VillageTaxPoint village) {
        if (!(sender instanceof Player player) || player.hasPermission("villagetax.admin")) {
            return true;
        }
        return player.hasPermission("villagetax.use") && player.getUniqueId().equals(village.ownerUuid());
    }

    private int countOwned(UUID owner) {
        int count = 0;
        for (VillageTaxPoint village : villages.values()) {
            if (owner.equals(village.ownerUuid())) {
                count++;
            }
        }
        return count;
    }

    // ==================== Erstellen / Ändern / Entfernen ====================

    public CreateResult create(Block beacon, Player owner) {
        if (beacon.getType() != Material.BEACON
                || beacon.getRelative(BlockFace.UP, VillageTaxPoint.CHEST_OFFSET).getType() != Material.CHEST) {
            return new CreateResult(CreateStatus.NO_STRUCTURE, null);
        }
        BlockKey key = BlockKey.of(beacon);
        if (byBeacon.containsKey(key)) {
            return new CreateResult(CreateStatus.ALREADY_EXISTS, byBeacon.get(key));
        }
        if (!owner.hasPermission("villagetax.create")) {
            return new CreateResult(CreateStatus.NO_PERMISSION, null);
        }
        Settings s = plugin.settings();
        if (s.disabledWorlds.contains(beacon.getWorld().getName().toLowerCase(Locale.ROOT))) {
            return new CreateResult(CreateStatus.WORLD_DISABLED, null);
        }
        if (s.maxVillagesPerPlayer > 0 && !owner.hasPermission("villagetax.limit.bypass")
                && countOwned(owner.getUniqueId()) >= s.maxVillagesPerPlayer) {
            return new CreateResult(CreateStatus.LIMIT_REACHED, null);
        }

        String id;
        do {
            id = "village_" + UUID.randomUUID().toString().substring(0, 8);
        } while (villages.containsKey(id));
        List<String> names = new ArrayList<>();
        for (VillageTaxPoint existing : villages.values()) {
            names.add(existing.name());
        }
        String name = "Dorf " + NameValidator.nextDefaultNumber(names);

        VillageTaxPoint village = new VillageTaxPoint(id, name, beacon.getWorld().getName(),
                beacon.getX(), beacon.getY(), beacon.getZ(), s.defaultRadius, owner.getUniqueId(), owner.getName());
        village.setLastPaidSlot(schedule.slotAt(beacon.getWorld().getFullTime()));
        index(village);
        dirty = true;
        saveIfDirty();
        plugin.getLogger().info("Neues Dorf " + name + " (" + id + ") von " + owner.getName());
        return new CreateResult(CreateStatus.CREATED, village);
    }

    public void rename(VillageTaxPoint village, String newName) {
        village.setName(newName);
        village.setLastSignText(null);
        dirty = true;
        refreshSign(village);
    }

    public void setRadius(VillageTaxPoint village, int radius) {
        village.setRadius(radius);
        village.setLastSignText(null);
        dirty = true;
    }

    public void remove(VillageTaxPoint village) {
        villages.remove(village.id());
        byBeacon.remove(village.beaconKey());
        byChest.remove(village.chestKey());
        failedVillages.remove(village.id());
        dirty = true;
        saveIfDirty();
    }

    // ==================== Auszahlung ====================

    /** Zahlt ausstehende Steuer in die Kiste, sofern deren Chunk geladen ist (lädt keine Chunks). */
    public PayoutResult payout(VillageTaxPoint village) {
        World world = Bukkit.getWorld(village.worldName());
        if (world == null || !world.isChunkLoaded(village.x() >> 4, village.z() >> 4)) {
            return new PayoutResult(PayoutStatus.CHEST_UNAVAILABLE, 0);
        }
        return payout(village, world.getBlockAt(village.x(), village.chestY(), village.z()));
    }

    private PayoutResult payout(VillageTaxPoint village, Block chestBlock) {
        int wanted = (int) Math.floor(village.pendingTax());
        if (wanted <= 0) {
            return new PayoutResult(PayoutStatus.NOTHING_PENDING, 0);
        }
        BlockState state = chestBlock.getState();
        if (!(state instanceof Chest chest)) {
            return new PayoutResult(PayoutStatus.CHEST_UNAVAILABLE, 0);
        }
        Map<Integer, ItemStack> leftover = chest.getInventory().addItem(new ItemStack(Material.EMERALD, wanted));
        int notPlaced = 0;
        for (ItemStack stack : leftover.values()) {
            notPlaced += stack.getAmount();
        }
        int placed = wanted - notPlaced;
        if (placed <= 0) {
            return new PayoutResult(PayoutStatus.CHEST_FULL, 0);
        }
        village.addPendingTax(-placed);
        village.addTotalPaid(placed);
        village.setLastSignText(null);
        dirty = true;
        return new PayoutResult(notPlaced > 0 ? PayoutStatus.PARTIAL : PayoutStatus.PAID, placed);
    }

    public void notifyPayout(CommandSender target, VillageTaxPoint village, PayoutResult result) {
        Messages m = plugin.messages();
        String pending = String.valueOf((long) Math.floor(village.pendingTax()));
        switch (result.status()) {
            case PAID -> m.send(target, "tax-paid", "amount", String.valueOf(result.amount()), "name", village.name());
            case PARTIAL -> {
                m.send(target, "tax-paid", "amount", String.valueOf(result.amount()), "name", village.name());
                m.send(target, "tax-chest-full", "pending", pending, "name", village.name());
            }
            case NOTHING_PENDING -> m.send(target, "tax-none", "name", village.name());
            case CHEST_FULL -> m.send(target, "tax-chest-full", "pending", pending, "name", village.name());
            case CHEST_UNAVAILABLE -> m.send(target, "tax-chest-unavailable", "name", village.name());
        }
    }

    // ==================== Periodische Verarbeitung ====================

    private void processAll() {
        if (villages.isEmpty()) {
            return;
        }
        Collection<? extends Player> online = Bukkit.getOnlinePlayers();
        if (online.isEmpty()) {
            return;
        }
        Settings s = plugin.settings();
        double rangeSquared = (double) s.activationRange * s.activationRange;
        for (VillageTaxPoint village : new ArrayList<>(villages.values())) {
            try {
                processOne(village, online, rangeSquared, s);
            } catch (RuntimeException e) {
                if (failedVillages.add(village.id())) {
                    plugin.getLogger().log(Level.WARNING, "Fehler bei Dorf " + village.id() + " (weitere Fehler werden nicht erneut geloggt)", e);
                }
            }
        }
        saveIfDirty();
    }

    private void processOne(VillageTaxPoint village, Collection<? extends Player> online, double rangeSquared, Settings s) {
        World world = Bukkit.getWorld(village.worldName());
        if (world == null || !world.isChunkLoaded(village.x() >> 4, village.z() >> 4)) {
            return;
        }
        if (!isPlayerNear(online, world, village, rangeSquared)) {
            return;
        }

        // Beacon und Kiste liegen im selben Chunk (gleiche x/z), der oben als geladen geprüft wurde.
        Block beacon = world.getBlockAt(village.x(), village.y(), village.z());
        Block chest = world.getBlockAt(village.x(), village.chestY(), village.z());
        if (beacon.getType() != Material.BEACON || chest.getType() != Material.CHEST) {
            plugin.getLogger().info("Dorf " + village.name() + " (" + village.id() + ") entfernt: Beacon oder Kiste fehlt.");
            Player ownerOnline = village.ownerUuid() == null ? null : Bukkit.getPlayer(village.ownerUuid());
            if (ownerOnline != null) {
                plugin.messages().send(ownerOnline, "village-removed", "name", village.name());
            }
            remove(village);
            return;
        }

        int villagers = countVillagers(world, village);
        if (villagers != village.cachedVillagerCount()) {
            village.setCachedVillagerCount(villagers);
            village.setLastSignText(null);
        }

        long slot = schedule.slotAt(world.getFullTime());
        long normalized = schedule.normalize(village.lastPaidSlot(), slot);
        if (normalized != village.lastPaidSlot()) {
            village.setLastPaidSlot(normalized);
            dirty = true;
        }
        long due = schedule.dueSlots(village.lastPaidSlot(), slot, s.maxCatchupSlots);
        if (due > 0) {
            double tax = villagers * s.taxPerVillager * due;
            double capped = Math.min(s.maxPendingTax, village.pendingTax() + tax);
            village.setPendingTax(Math.max(village.pendingTax(), capped));
            village.setLastPaidSlot(slot);
            village.setLastSignText(null);
            dirty = true;
        }

        if (village.pendingTax() >= 1) {
            payout(village, chest);
        }
        updateSign(world, village);
    }

    private boolean isPlayerNear(Collection<? extends Player> online, World world, VillageTaxPoint village, double rangeSquared) {
        double cx = village.x() + 0.5;
        double cy = village.y() + 0.5;
        double cz = village.z() + 0.5;
        for (Player player : online) {
            Location location = player.getLocation();
            if (!world.equals(location.getWorld())) {
                continue;
            }
            double dx = location.getX() - cx;
            double dy = location.getY() - cy;
            double dz = location.getZ() - cz;
            if (dx * dx + dy * dy + dz * dz <= rangeSquared) {
                return true;
            }
        }
        return false;
    }

    private int countVillagers(World world, VillageTaxPoint village) {
        Location center = new Location(world, village.x() + 0.5, village.y() + 0.5, village.z() + 0.5);
        double r = village.radius();
        return world.getNearbyEntities(center, r, r, r, entity -> entity instanceof Villager).size();
    }

    // ==================== Schild ====================

    public void refreshSign(VillageTaxPoint village) {
        World world = Bukkit.getWorld(village.worldName());
        if (world != null && world.isChunkLoaded(village.x() >> 4, village.z() >> 4)) {
            updateSign(world, village);
        }
    }

    private void updateSign(World world, VillageTaxPoint village) {
        Block signBlock = resolveSign(world, village);
        if (signBlock == null) {
            return;
        }
        String[] ph = placeholders(village);
        String[] lines = {
                plugin.messages().raw("sign.line1", ph),
                plugin.messages().raw("sign.line2", ph),
                plugin.messages().raw("sign.line3", ph),
                plugin.messages().raw("sign.line4", ph)
        };
        String joined = String.join("\n", lines);
        if (joined.equals(village.lastSignText())) {
            return;
        }
        if (!(signBlock.getState() instanceof Sign sign)) {
            village.setSignKey(null);
            village.setLastSignText(null);
            return;
        }
        SignSide side = sign.getSide(Side.FRONT);
        for (int i = 0; i < lines.length; i++) {
            side.setLine(i, lines[i]);
        }
        sign.update(true, false);
        village.setLastSignText(joined);
    }

    private Block resolveSign(World world, VillageTaxPoint village) {
        BlockKey cached = village.signKey();
        if (cached != null && world.isChunkLoaded(cached.x() >> 4, cached.z() >> 4)) {
            Block block = world.getBlockAt(cached.x(), cached.y(), cached.z());
            if (Tag.ALL_SIGNS.isTagged(block.getType())) {
                return block;
            }
        }
        village.setSignKey(null);
        village.setLastSignText(null);
        Block found = scanForSign(world, village.x(), village.y(), village.z());
        if (found == null) {
            found = scanForSign(world, village.x(), village.chestY(), village.z());
        }
        if (found != null) {
            village.setSignKey(BlockKey.of(found));
        }
        return found;
    }

    private Block scanForSign(World world, int cx, int cy, int cz) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                    continue;
                }
                for (int dy = -2; dy <= 2; dy++) {
                    int y = cy + dy;
                    if (y < world.getMinHeight() || y >= world.getMaxHeight()) {
                        continue;
                    }
                    Block block = world.getBlockAt(x, y, z);
                    if (Tag.ALL_SIGNS.isTagged(block.getType())) {
                        return block;
                    }
                }
            }
        }
        return null;
    }

    // ==================== Hilfen für Befehle und GUI ====================

    /** Platzhalter-Paare für Nachrichten. */
    public String[] placeholders(VillageTaxPoint v) {
        return new String[]{
                "id", v.id(),
                "name", v.name(),
                "owner", v.ownerName() == null ? "-" : v.ownerName(),
                "world", v.worldName(),
                "x", String.valueOf(v.x()),
                "y", String.valueOf(v.y()),
                "z", String.valueOf(v.z()),
                "radius", String.valueOf(v.radius()),
                "villagers", String.valueOf(v.cachedVillagerCount()),
                "pending", String.valueOf((long) Math.floor(v.pendingTax())),
                "total", String.valueOf(v.totalPaid()),
                "next", nextPayoutText(v)
        };
    }

    private String nextPayoutText(VillageTaxPoint village) {
        World world = Bukkit.getWorld(village.worldName());
        if (world == null) {
            return "-";
        }
        long seconds = schedule.ticksUntilNext(world.getFullTime()) / 20;
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    /** Sicherer Teleport-Punkt über der Kiste oder null, wenn die Welt fehlt bzw. kein Platz ist. */
    public Location teleportTarget(VillageTaxPoint village) {
        World world = Bukkit.getWorld(village.worldName());
        if (world == null) {
            return null;
        }
        for (int y = village.chestY() + 1; y < world.getMaxHeight() - 1; y++) {
            if (world.getBlockAt(village.x(), y, village.z()).isPassable()
                    && world.getBlockAt(village.x(), y + 1, village.z()).isPassable()) {
                return new Location(world, village.x() + 0.5, y, village.z() + 0.5);
            }
        }
        return null;
    }
}
