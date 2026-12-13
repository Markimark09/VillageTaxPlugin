package de.markimark09.villagetax.gui;

import de.markimark09.villagetax.Messages;
import de.markimark09.villagetax.VillageTaxPlugin;
import de.markimark09.villagetax.VillageTaxPoint;
import de.markimark09.villagetax.logic.Paging;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;

/** Seitenweise Übersicht aller Dörfer, die der Spieler verwalten darf. */
public final class VillageListMenu extends MenuHolder {

    private static final int SIZE = 54;
    private static final int PER_PAGE = 45;
    private static final int SLOT_PREV = 45;
    private static final int SLOT_PAGE = 49;
    private static final int SLOT_NEXT = 53;

    private final Player viewer;
    private final int page;
    private final int pages;
    private final List<String> slotIds = new ArrayList<>();

    public VillageListMenu(VillageTaxPlugin plugin, Player viewer, int requestedPage) {
        super(plugin);
        this.viewer = viewer;
        List<VillageTaxPoint> villages = plugin.manager().visibleTo(viewer);
        this.pages = Paging.pageCount(villages.size(), PER_PAGE);
        this.page = Paging.clampPage(requestedPage, pages);

        Messages m = plugin.messages();
        create(SIZE, m.raw("gui.list.title", "page", String.valueOf(page + 1), "pages", String.valueOf(pages)));

        int from = page * PER_PAGE;
        int to = Math.min(villages.size(), from + PER_PAGE);
        for (int i = from; i < to; i++) {
            VillageTaxPoint village = villages.get(i);
            String[] ph = plugin.manager().placeholders(village);
            getInventory().setItem(slotIds.size(), Items.of(Material.BEACON,
                    m.raw("gui.list.village-name", ph), m.list("gui.list.village-lore", ph)));
            slotIds.add(village.id());
        }
        if (villages.isEmpty()) {
            getInventory().setItem(22, Items.of(Material.BARRIER, m.raw("gui.list.empty")));
        }
        if (page > 0) {
            getInventory().setItem(SLOT_PREV, Items.of(Material.ARROW, m.raw("gui.list.prev")));
        }
        getInventory().setItem(SLOT_PAGE, Items.of(Material.PAPER,
                m.raw("gui.list.page", "page", String.valueOf(page + 1), "pages", String.valueOf(pages))));
        if (page < pages - 1) {
            getInventory().setItem(SLOT_NEXT, Items.of(Material.ARROW, m.raw("gui.list.next")));
        }
        Items.fillEmpty(getInventory());
        // Slots ohne Dorf bleiben als Füller sichtbar, reagieren aber nicht (slotIds.size() Grenze)
    }

    @Override
    public void handleClick(InventoryClickEvent event, Player player) {
        int slot = event.getRawSlot();
        if (slot >= 0 && slot < slotIds.size()) {
            VillageTaxPoint village = plugin.manager().get(slotIds.get(slot));
            if (village == null || !plugin.manager().canManage(player, village)) {
                later(() -> new VillageListMenu(plugin, player, page).open(player));
                return;
            }
            later(() -> new VillageDetailMenu(plugin, player, village.id()).open(player));
        } else if (slot == SLOT_PREV && page > 0) {
            later(() -> new VillageListMenu(plugin, viewer, page - 1).open(viewer));
        } else if (slot == SLOT_NEXT && page < pages - 1) {
            later(() -> new VillageListMenu(plugin, viewer, page + 1).open(viewer));
        }
    }
}
