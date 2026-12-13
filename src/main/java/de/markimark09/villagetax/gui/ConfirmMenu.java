package de.markimark09.villagetax.gui;

import de.markimark09.villagetax.Messages;
import de.markimark09.villagetax.VillageTaxPlugin;
import de.markimark09.villagetax.VillageTaxPoint;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

/** Sicherheitsabfrage vor dem Löschen eines Dorfs. */
public final class ConfirmMenu extends MenuHolder {

    private static final int SLOT_CONFIRM = 11;
    private static final int SLOT_INFO = 13;
    private static final int SLOT_CANCEL = 15;

    private final String villageId;

    public ConfirmMenu(VillageTaxPlugin plugin, String villageId) {
        super(plugin);
        this.villageId = villageId;
        VillageTaxPoint village = plugin.manager().get(villageId);
        String[] ph = village == null ? new String[]{"name", villageId} : plugin.manager().placeholders(village);
        Messages m = plugin.messages();
        create(27, m.raw("gui.confirm.title", ph));
        getInventory().setItem(SLOT_CONFIRM, Items.of(Material.LIME_CONCRETE, m.raw("gui.confirm.accept", ph), m.list("gui.confirm.accept-lore", ph)));
        getInventory().setItem(SLOT_INFO, Items.of(Material.BEACON, m.raw("gui.confirm.info", ph)));
        getInventory().setItem(SLOT_CANCEL, Items.of(Material.RED_CONCRETE, m.raw("gui.confirm.decline", ph)));
        Items.fillEmpty(getInventory());
    }

    @Override
    public void handleClick(InventoryClickEvent event, Player player) {
        int slot = event.getRawSlot();
        if (slot != SLOT_CONFIRM && slot != SLOT_CANCEL) {
            return;
        }
        VillageTaxPoint village = plugin.manager().get(villageId);
        if (village == null) {
            plugin.messages().send(player, "not-found", "id", villageId);
            later(player::closeInventory);
            return;
        }
        if (!plugin.manager().canManage(player, village)) {
            plugin.messages().send(player, "not-owner");
            later(player::closeInventory);
            return;
        }
        if (slot == SLOT_CANCEL) {
            later(() -> new VillageDetailMenu(plugin, player, villageId).open(player));
            return;
        }
        plugin.manager().remove(village);
        plugin.messages().send(player, "removed", "name", village.name());
        later(() -> new VillageListMenu(plugin, player, 0).open(player));
    }
}
