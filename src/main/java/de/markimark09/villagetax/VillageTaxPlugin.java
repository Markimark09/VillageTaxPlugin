package de.markimark09.villagetax;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public class VillageTaxPlugin extends JavaPlugin implements Listener, TabCompleter {

    private ConfigManager configManager;
    private Map<String, VillageTaxPoint> villagePoints = new HashMap<>();
    private BukkitTask taxCheckTask;
    private BukkitTask signUpdateTask;

    private final Map<String, Long> lastPayoutDay = new HashMap<>();

    private final List<String> subCommands = Arrays.asList(
            "list", "remove", "rename", "reload"
    );

    @Override
    public void onEnable() {
        configManager = new ConfigManager(this);
        configManager.createDefaultConfig();
        configManager.loadMainConfig();
        configManager.setupVillagesFile();

        villagePoints = configManager.loadVillages();

        getServer().getPluginManager().registerEvents(this, this);
        getCommand("villagetax").setTabCompleter(this);

        startTaxCheckLoop();
        startSignUpdateLoop();

        getLogger().info("VillageTaxPlugin aktiviert! " + villagePoints.size() + " Dörfer geladen.");
    }

    @Override
    public void onDisable() {
        if (taxCheckTask != null) taxCheckTask.cancel();
        if (signUpdateTask != null) signUpdateTask.cancel();
        configManager.saveVillages(villagePoints);
        getLogger().info("VillageTaxPlugin deaktiviert. Dörfer gespeichert.");
    }

    // ==================== BEACON PLACEMENT DETECTION ====================
    // Die Steuer-Kiste (normale CHEST) muss GENAU 3 Blöcke ÜBER dem Beacon stehen.

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        Block placed = event.getBlockPlaced();

        // Fall 1: Ein Beacon wurde platziert -> prüfen ob 3 Blöcke drüber eine Kiste steht
        if (placed.getType() == Material.BEACON) {
            tryRegisterVillage(placed.getLocation(), event.getPlayer());
            return;
        }

        // Fall 2: Eine Kiste wurde platziert -> prüfen ob 3 Blöcke drunter ein Beacon steht
        if (placed.getType() == Material.CHEST) {
            Block beaconCheck = placed.getRelative(BlockFace.DOWN, 3);
            if (beaconCheck.getType() == Material.BEACON) {
                tryRegisterVillage(beaconCheck.getLocation(), event.getPlayer());
            }
        }
    }

    private void tryRegisterVillage(Location beaconLoc, Player player) {
        Block beaconBlock = beaconLoc.getBlock();
        Block chestBlock = beaconBlock.getRelative(BlockFace.UP, 3);

        if (!(chestBlock.getState() instanceof Chest)) {
            return; // noch keine Kiste 3 Blöcke drüber -> kein Dorf
        }

        Location chestLoc = chestBlock.getLocation();

        // Bereits registriert?
        for (VillageTaxPoint existing : villagePoints.values()) {
            if (locationsEqual(existing.getBellLocation(), beaconLoc)) {
                return;
            }
        }

        int nextNum = configManager.getNextVillageNumber(villagePoints);
        String name = "Dorf " + nextNum;
        String id = "village_" + UUID.randomUUID().toString().substring(0, 8);

        VillageTaxPoint newVillage = new VillageTaxPoint(
                id, name, beaconLoc, chestLoc,
                configManager.defaultRadius
        );

        villagePoints.put(id, newVillage);
        configManager.saveVillages(villagePoints);

        updateSign(newVillage);

        if (player != null) {
            player.sendMessage("§a[VillageTax] §f" + name + " wurde erstellt! (ID: " + id + ")");
            player.sendMessage("§7Beacon + Steuer-Kiste (3 Blöcke drüber) erkannt.");
        }

        getLogger().info("Neues Dorf erstellt: " + name + " (" + id + ") bei " + beaconLoc);
    }

    // ==================== TAX CHECK LOOP ====================

    private void startTaxCheckLoop() {
        taxCheckTask = getServer().getScheduler().runTaskTimer(this, () -> {

            for (VillageTaxPoint village : villagePoints.values()) {

                Location beaconLoc = village.getBellLocation();
                if (beaconLoc == null || beaconLoc.getWorld() == null) continue;

                if (!isChestStillValid(village)) {
                    continue;
                }

                World world = beaconLoc.getWorld();

                int villagerCount = countVillagersNearby(beaconLoc, village.getRadius());
                village.setCachedVillagerCount(villagerCount);

                checkAndPayoutAtIngameTime(village, world, villagerCount);

                updateSign(village);
            }

            configManager.saveVillages(villagePoints);

        }, 20L, 20L); // jede Sekunde prüfen
    }

    /**
     * Prüft ob 3 Blöcke über dem Beacon noch eine Kiste steht.
     */
    private boolean isChestStillValid(VillageTaxPoint village) {
        Location beaconLoc = village.getBellLocation();
        if (beaconLoc == null || beaconLoc.getWorld() == null) return false;

        Block beaconBlock = beaconLoc.getBlock();
        if (beaconBlock.getType() != Material.BEACON) return false;

        Block chestBlock = beaconBlock.getRelative(BlockFace.UP, 3);
        return chestBlock.getState() instanceof Chest;
    }

    private void checkAndPayoutAtIngameTime(VillageTaxPoint village, World world, int villagerCount) {
        long time = world.getTime();
        long fullTime = world.getFullTime();
        long ingameDay = fullTime / 24000L;

        boolean isNoonWindow = (time >= 6000 && time < 6000 + 20);
        boolean isMidnightWindow = (time >= 18000 && time < 18000 + 20);

        if (!isNoonWindow && !isMidnightWindow) return;

        String windowKey = village.getId() + "_" + world.getName() + "_" + (isNoonWindow ? "NOON" : "MIDNIGHT");
        Long lastDay = lastPayoutDay.get(windowKey);

        if (lastDay != null && lastDay == ingameDay) return;

        double tax = villagerCount * configManager.taxPerVillager;
        village.addPendingTax(tax);
        village.setLastPayout(System.currentTimeMillis());

        payoutToChest(village);

        lastPayoutDay.put(windowKey, ingameDay);

        getLogger().info("[Steuer] " + village.getName() +
                ": " + villagerCount + " Villager, " + tax + " Smaragde Steuer ausgezahlt (" +
                (isNoonWindow ? "12 Uhr" : "24 Uhr") + " Ingame-Zeit).");
    }

    private int countVillagersNearby(Location center, int radius) {
        if (center == null || center.getWorld() == null) return 0;

        if (!center.getChunk().isLoaded()) {
            center.getChunk().load();
        }

        int count = 0;
        for (Entity e : center.getWorld().getNearbyEntities(center, radius, radius, radius)) {
            if (e.getType() == EntityType.VILLAGER) {
                count++;
            }
        }
        return count;
    }

    // ==================== AUTOMATISCHE AUSZAHLUNG IN DIE KISTE ====================

    private void payoutToChest(VillageTaxPoint village) {
        if (village.getPendingTax() <= 0) return;

        Location chestLoc = village.getChestLocation();
        if (chestLoc == null || chestLoc.getWorld() == null) return;

        Block block = chestLoc.getBlock();
        if (!(block.getState() instanceof Chest)) {
            getLogger().warning("[Steuer] Keine Kiste mehr an der gespeicherten Location für " + village.getName());
            return;
        }

        Chest chest = (Chest) block.getState();

        int emeraldsToGive = (int) Math.floor(village.getPendingTax());
        if (emeraldsToGive <= 0) return;

        int amountToPlace = Math.min(emeraldsToGive, 64 * 27);
        ItemStack emeralds = new ItemStack(Material.EMERALD, amountToPlace);

        Map<Integer, ItemStack> leftover = chest.getInventory().addItem(emeralds);

        int actuallyGiven = amountToPlace;
        if (!leftover.isEmpty()) {
            actuallyGiven -= leftover.values().stream().mapToInt(ItemStack::getAmount).sum();
        }

        if (actuallyGiven > 0) {
            village.addPendingTax(-actuallyGiven);
            getLogger().info("[Steuer] " + actuallyGiven + " Smaragde automatisch in die Kiste gelegt! (" + village.getName() + ")");
        }
    }

    // ==================== CHEST OPEN - INFO ONLY ====================

    @EventHandler
    public void onChestOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player)) return;

        InventoryHolder holder = event.getInventory().getHolder();
        if (!(holder instanceof Chest)) return;

        Chest chest = (Chest) holder;
        Location chestLoc = chest.getLocation();

        for (VillageTaxPoint village : villagePoints.values()) {
            if (locationsEqual(village.getChestLocation(), chestLoc)) {

                payoutToChest(village);
                updateSign(village);
                configManager.saveVillages(villagePoints);

                Player player = (Player) event.getPlayer();
                player.sendMessage("§a[Steuer] §f" + village.getName() + " §7- Ausstehende Steuer: " + (int) village.getPendingTax());

                break;
            }
        }
    }

    // ==================== SIGN AUTO-UPDATE LOOP ====================

    private void startSignUpdateLoop() {
        signUpdateTask = getServer().getScheduler().runTaskTimer(this, () -> {
            for (VillageTaxPoint village : villagePoints.values()) {
                updateSign(village);
            }
        }, 40L, 100L); // alle 5 Sekunden
    }

    // ==================== SIGN UPDATE ====================

    private void updateSign(VillageTaxPoint village) {
        Block signBlock = findNearbySign(village.getBellLocation());

        if (signBlock == null) {
            signBlock = findNearbySign(village.getChestLocation());
        }

        if (signBlock != null && signBlock.getState() instanceof org.bukkit.block.Sign) {
            org.bukkit.block.Sign sign = (org.bukkit.block.Sign) signBlock.getState();
            sign.setLine(0, "§l" + village.getName());
            sign.setLine(1, "Villager: " + village.getCachedVillagerCount());
            sign.setLine(2, "Steuer: " + (int) village.getPendingTax() + " §a$");
            sign.setLine(3, "");
            sign.update(true, false);
        }
    }

    private Block findNearbySign(Location center) {
        if (center == null || center.getWorld() == null) return null;
        Block centerBlock = center.getBlock();

        BlockFace[] faces = {
                BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST,
                BlockFace.UP, BlockFace.DOWN,
                BlockFace.NORTH_EAST, BlockFace.NORTH_WEST,
                BlockFace.SOUTH_EAST, BlockFace.SOUTH_WEST
        };

        for (BlockFace face : faces) {
            Block rel = centerBlock.getRelative(face);
            if (rel.getState() instanceof org.bukkit.block.Sign) {
                return rel;
            }
        }

        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    Block b = centerBlock.getRelative(dx, dy, dz);
                    if (b.getState() instanceof org.bukkit.block.Sign) {
                        return b;
                    }
                }
            }
        }

        return null;
    }

    // ==================== UTIL ====================

    private boolean locationsEqual(Location a, Location b) {
        if (a == null || b == null) return false;
        if (a.getWorld() == null || b.getWorld() == null) return false;
        return a.getWorld().equals(b.getWorld())
                && a.getBlockX() == b.getBlockX()
                && a.getBlockY() == b.getBlockY()
                && a.getBlockZ() == b.getBlockZ();
    }

    // ==================== TAB COMPLETE ====================

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        if (!command.getName().equalsIgnoreCase("villagetax")) return completions;

        if (args.length == 1) {
            String input = args[0].toLowerCase();
            completions = subCommands.stream()
                    .filter(s -> s.startsWith(input))
                    .collect(Collectors.toList());
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase();
            if (sub.equals("remove") || sub.equals("rename")) {
                String input = args[1].toLowerCase();
                completions = villagePoints.keySet().stream()
                        .filter(id -> id.toLowerCase().startsWith(input))
                        .collect(Collectors.toList());
            }
        }

        return completions;
    }

    // ==================== COMMANDS ====================

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("villagetax")) return false;

        if (!sender.hasPermission("villagetax.admin")) {
            sender.sendMessage("§cDazu hast du keine Berechtigung!");
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage("§e/villagetax <list|remove|rename|reload>");
            return true;
        }

        switch (args[0].toLowerCase()) {

            case "list":
                if (villagePoints.isEmpty()) {
                    sender.sendMessage("§7Keine Dörfer registriert.");
                    return true;
                }
                sender.sendMessage("§a=== Registrierte Dörfer ===");
                for (VillageTaxPoint v : villagePoints.values()) {
                    sender.sendMessage("§e" + v.getId() + " §7- §f" + v.getName() +
                            " §7(Villager: " + v.getCachedVillagerCount() +
                            ", Steuer: " + (int) v.getPendingTax() + ")");
                }
                return true;

            case "remove":
                if (args.length < 2) {
                    sender.sendMessage("§cNutzung: /villagetax remove <id>");
                    return true;
                }
                if (villagePoints.remove(args[1]) != null) {
                    configManager.saveVillages(villagePoints);
                    sender.sendMessage("§aDorf " + args[1] + " wurde entfernt.");
                } else {
                    sender.sendMessage("§cDorf mit ID '" + args[1] + "' nicht gefunden.");
                }
                return true;

            case "rename":
                if (args.length < 3) {
                    sender.sendMessage("§cNutzung: /villagetax rename <id> <neuer_name>");
                    return true;
                }
                VillageTaxPoint villageRename = villagePoints.get(args[1]);
                if (villageRename == null) {
                    sender.sendMessage("§cDorf mit ID '" + args[1] + "' nicht gefunden.");
                    return true;
                }
                StringBuilder newName = new StringBuilder();
                for (int i = 2; i < args.length; i++) {
                    newName.append(args[i]).append(" ");
                }
                villageRename.setName(newName.toString().trim());
                configManager.saveVillages(villagePoints);
                updateSign(villageRename);
                sender.sendMessage("§aDorf umbenannt zu: " + villageRename.getName());
                return true;

            case "reload":
                configManager.loadMainConfig();
                villagePoints = configManager.loadVillages();
                sender.sendMessage("§aConfig und Dörfer neu geladen!");
                return true;

            default:
                sender.sendMessage("§cUnbekannter Subcommand. Nutze: list, remove, rename, reload");
                return true;
        }
    }
}