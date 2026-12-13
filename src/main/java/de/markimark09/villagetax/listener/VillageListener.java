package de.markimark09.villagetax.listener;

import de.markimark09.villagetax.BlockKey;
import de.markimark09.villagetax.Messages;
import de.markimark09.villagetax.VillageTaxPlugin;
import de.markimark09.villagetax.VillageTaxPoint;
import de.markimark09.villagetax.service.VillageManager;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.DoubleChest;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.InventoryHolder;

/** Dorf-Erkennung beim Platzieren und Auszahlung beim Öffnen der Steuer-Kiste. */
public final class VillageListener implements Listener {

    private final VillageTaxPlugin plugin;

    public VillageListener(VillageTaxPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * MONITOR + ignoreCancelled: läuft erst, nachdem Schutz-Plugins entschieden haben.
     * Abgebrochene Platzierungen registrieren kein Dorf.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Block placed = event.getBlockPlaced();
        Block beacon;
        if (placed.getType() == Material.BEACON) {
            beacon = placed;
        } else if (placed.getType() == Material.CHEST) {
            beacon = placed.getRelative(BlockFace.DOWN, VillageTaxPoint.CHEST_OFFSET);
        } else {
            return;
        }

        Player player = event.getPlayer();
        Messages messages = plugin.messages();
        VillageManager.CreateResult result = plugin.manager().create(beacon, player);
        switch (result.status()) {
            case CREATED -> {
                messages.send(player, "village-created", "name", result.village().name(), "id", result.village().id());
                messages.send(player, "village-created-hint");
            }
            case NO_PERMISSION -> messages.send(player, "no-permission");
            case LIMIT_REACHED -> messages.send(player, "village-limit",
                    "max", String.valueOf(plugin.settings().maxVillagesPerPlayer));
            case WORLD_DISABLED -> messages.send(player, "world-disabled");
            case NO_STRUCTURE, ALREADY_EXISTS -> {
                // nichts zu tun
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onChestOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        InventoryHolder holder = event.getInventory().getHolder();
        VillageTaxPoint village = null;
        if (holder instanceof Chest chest) {
            village = plugin.manager().findByChest(BlockKey.of(chest.getBlock()));
        } else if (holder instanceof DoubleChest doubleChest) {
            if (doubleChest.getLeftSide() instanceof Chest left) {
                village = plugin.manager().findByChest(BlockKey.of(left.getBlock()));
            }
            if (village == null && doubleChest.getRightSide() instanceof Chest right) {
                village = plugin.manager().findByChest(BlockKey.of(right.getBlock()));
            }
        }
        if (village == null) {
            return;
        }

        VillageManager.PayoutResult result = plugin.manager().payout(village);
        if (result.status() != VillageManager.PayoutStatus.NOTHING_PENDING
                && result.status() != VillageManager.PayoutStatus.CHEST_UNAVAILABLE) {
            plugin.manager().notifyPayout(player, village, result);
            plugin.manager().refreshSign(village);
        }
    }
}
