package de.markimark09.villagetax.gui;

import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

/** Kleine Hilfen zum Bauen von Menü-Items. */
final class Items {

    private Items() {
    }

    static ItemStack of(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore != null && !lore.isEmpty()) {
                meta.setLore(lore);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    static ItemStack of(Material material, String name) {
        return of(material, name, null);
    }

    /** Füllt alle leeren Slots mit einer unsichtbar benannten Glasscheibe. */
    static void fillEmpty(Inventory inventory) {
        ItemStack filler = of(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < inventory.getSize(); i++) {
            if (inventory.getItem(i) == null) {
                inventory.setItem(i, filler);
            }
        }
    }
}
