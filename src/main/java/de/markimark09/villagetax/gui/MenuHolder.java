package de.markimark09.villagetax.gui;

import de.markimark09.villagetax.VillageTaxPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** Basis aller Menüs. Der Holder dient dem {@link GuiListener} zur sicheren Erkennung. */
public abstract class MenuHolder implements InventoryHolder {

    protected final VillageTaxPlugin plugin;
    private Inventory inventory;

    protected MenuHolder(VillageTaxPlugin plugin) {
        this.plugin = plugin;
    }

    protected final void create(int size, String title) {
        this.inventory = Bukkit.createInventory(this, size, title);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public final void open(Player player) {
        player.openInventory(inventory);
    }

    /** Wird nur für Klicks im oberen (Menü-)Inventar aufgerufen. */
    public abstract void handleClick(InventoryClickEvent event, Player player);

    /** Führt die Aktion im nächsten Tick aus (sicher für Inventar-Wechsel aus Click-Events). */
    protected final void later(Runnable action) {
        Bukkit.getScheduler().runTask(plugin, action);
    }
}
