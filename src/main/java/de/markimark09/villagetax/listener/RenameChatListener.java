package de.markimark09.villagetax.listener;

import de.markimark09.villagetax.VillageTaxPlugin;
import de.markimark09.villagetax.VillageTaxPoint;
import de.markimark09.villagetax.logic.NameValidator;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Nimmt den neuen Dorfnamen aus dem Chat entgegen (GUI-Button "Umbenennen"). */
public final class RenameChatListener implements Listener {

    private final VillageTaxPlugin plugin;
    private final Map<UUID, String> pending = new ConcurrentHashMap<>();

    public RenameChatListener(VillageTaxPlugin plugin) {
        this.plugin = plugin;
    }

    public void begin(Player player, VillageTaxPoint village) {
        pending.put(player.getUniqueId(), village.id());
        plugin.messages().send(player, "rename-prompt", "max", String.valueOf(plugin.settings().maxNameLength));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        String villageId = pending.remove(event.getPlayer().getUniqueId());
        if (villageId == null) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        String text = event.getMessage();
        // Bukkit-API nur auf dem Main-Thread
        Bukkit.getScheduler().runTask(plugin, () -> apply(player, villageId, text));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pending.remove(event.getPlayer().getUniqueId());
    }

    private void apply(Player player, String villageId, String text) {
        if (text.equalsIgnoreCase("abbrechen") || text.equalsIgnoreCase("cancel")) {
            plugin.messages().send(player, "rename-cancelled");
            return;
        }
        VillageTaxPoint village = plugin.manager().get(villageId);
        if (village == null) {
            plugin.messages().send(player, "not-found", "id", villageId);
            return;
        }
        if (!plugin.manager().canManage(player, village)) {
            plugin.messages().send(player, "not-owner");
            return;
        }
        int max = plugin.settings().maxNameLength;
        Optional<String> name = NameValidator.sanitize(text, max);
        if (name.isEmpty()) {
            plugin.messages().send(player, "rename-invalid", "max", String.valueOf(max));
            return;
        }
        plugin.manager().rename(village, name.get());
        plugin.messages().send(player, "renamed", "name", name.get());
    }
}
