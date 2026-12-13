package de.markimark09.villagetax.gui;

import de.markimark09.villagetax.Messages;
import de.markimark09.villagetax.Settings;
import de.markimark09.villagetax.VillageTaxPlugin;
import de.markimark09.villagetax.VillageTaxPoint;
import de.markimark09.villagetax.service.VillageManager;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

/** Verwaltung eines einzelnen Dorfs: Info, Steuer abholen, umbenennen, Radius, Teleport, Löschen. */
public final class VillageDetailMenu extends MenuHolder {

    private static final int SIZE = 45;
    private static final int SLOT_INFO = 4;
    private static final int SLOT_COLLECT = 10;
    private static final int SLOT_RENAME = 12;
    private static final int SLOT_TELEPORT = 14;
    private static final int SLOT_DELETE = 16;
    private static final int SLOT_RADIUS_MINUS = 20;
    private static final int SLOT_RADIUS_VALUE = 22;
    private static final int SLOT_RADIUS_PLUS = 24;
    private static final int SLOT_BACK = 40;

    private final String villageId;
    private final boolean adminView;

    public VillageDetailMenu(VillageTaxPlugin plugin, Player viewer, String villageId) {
        super(plugin);
        this.villageId = villageId;
        this.adminView = viewer.hasPermission("villagetax.admin");
        VillageTaxPoint village = plugin.manager().get(villageId);
        String title = village == null ? villageId : village.name();
        create(SIZE, plugin.messages().raw("gui.detail.title", "name", title));
        render();
    }

    private void render() {
        VillageTaxPoint village = plugin.manager().get(villageId);
        if (village == null) {
            return;
        }
        Messages m = plugin.messages();
        String[] ph = plugin.manager().placeholders(village);
        getInventory().clear();

        getInventory().setItem(SLOT_INFO, Items.of(Material.BEACON, m.raw("gui.detail.info-name", ph), m.list("gui.detail.info-lore", ph)));
        getInventory().setItem(SLOT_COLLECT, Items.of(Material.EMERALD, m.raw("gui.detail.collect-name", ph), m.list("gui.detail.collect-lore", ph)));
        getInventory().setItem(SLOT_RENAME, Items.of(Material.NAME_TAG, m.raw("gui.detail.rename-name", ph), m.list("gui.detail.rename-lore", ph)));
        getInventory().setItem(SLOT_DELETE, Items.of(Material.TNT, m.raw("gui.detail.delete-name", ph), m.list("gui.detail.delete-lore", ph)));
        getInventory().setItem(SLOT_RADIUS_MINUS, Items.of(Material.RED_CONCRETE, m.raw("gui.detail.radius-minus", ph)));
        getInventory().setItem(SLOT_RADIUS_VALUE, Items.of(Material.COMPASS, m.raw("gui.detail.radius-value", ph), m.list("gui.detail.radius-lore", ph)));
        getInventory().setItem(SLOT_RADIUS_PLUS, Items.of(Material.LIME_CONCRETE, m.raw("gui.detail.radius-plus", ph)));
        getInventory().setItem(SLOT_BACK, Items.of(Material.ARROW, m.raw("gui.detail.back")));
        if (adminView) {
            getInventory().setItem(SLOT_TELEPORT, Items.of(Material.ENDER_PEARL, m.raw("gui.detail.teleport-name", ph), m.list("gui.detail.teleport-lore", ph)));
        }
        Items.fillEmpty(getInventory());
    }

    @Override
    public void handleClick(InventoryClickEvent event, Player player) {
        VillageManager manager = plugin.manager();
        Messages m = plugin.messages();
        VillageTaxPoint village = manager.get(villageId);
        if (village == null) {
            m.send(player, "not-found", "id", villageId);
            later(player::closeInventory);
            return;
        }
        if (!manager.canManage(player, village)) {
            m.send(player, "not-owner");
            later(player::closeInventory);
            return;
        }

        switch (event.getRawSlot()) {
            case SLOT_COLLECT -> {
                manager.notifyPayout(player, village, manager.payout(village));
                manager.refreshSign(village);
                render();
            }
            case SLOT_RENAME -> later(() -> {
                player.closeInventory();
                plugin.renameListener().begin(player, village);
            });
            case SLOT_TELEPORT -> teleport(player, village);
            case SLOT_DELETE -> later(() -> new ConfirmMenu(plugin, villageId).open(player));
            case SLOT_RADIUS_MINUS -> changeRadius(player, village, -plugin.settings().radiusStep);
            case SLOT_RADIUS_PLUS -> changeRadius(player, village, plugin.settings().radiusStep);
            case SLOT_BACK -> later(() -> new VillageListMenu(plugin, player, 0).open(player));
            default -> {
                // Füller
            }
        }
    }

    private void teleport(Player player, VillageTaxPoint village) {
        if (!player.hasPermission("villagetax.admin")) {
            return;
        }
        Location target = plugin.manager().teleportTarget(village);
        if (target == null) {
            plugin.messages().send(player, "teleport-unavailable", "name", village.name());
            return;
        }
        later(() -> {
            player.closeInventory();
            player.teleport(target);
            plugin.messages().send(player, "teleported", "name", village.name());
        });
    }

    private void changeRadius(Player player, VillageTaxPoint village, int delta) {
        Settings s = plugin.settings();
        int radius = village.radius() + delta;
        if (radius < s.minRadius || radius > s.maxRadius) {
            plugin.messages().send(player, "radius-limit", "min", String.valueOf(s.minRadius), "max", String.valueOf(s.maxRadius));
            return;
        }
        plugin.manager().setRadius(village, radius);
        plugin.messages().send(player, "radius-changed", "name", village.name(), "radius", String.valueOf(radius));
        render();
    }
}
