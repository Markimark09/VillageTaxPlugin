package de.markimark09.villagetax.command;

import de.markimark09.villagetax.Messages;
import de.markimark09.villagetax.VillageTaxPlugin;
import de.markimark09.villagetax.VillageTaxPoint;
import de.markimark09.villagetax.gui.VillageListMenu;
import de.markimark09.villagetax.logic.NameValidator;
import de.markimark09.villagetax.service.VillageManager;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** /villagetax (Alias /vt): gui, list, info, rename, collect, tp, remove, reload. */
public final class VillageTaxCommand implements CommandExecutor, TabCompleter {

    private static final List<String> PLAYER_SUBS = List.of("gui", "list", "info", "rename", "collect", "remove");
    private static final List<String> ADMIN_SUBS = List.of("tp", "reload");

    private final VillageTaxPlugin plugin;

    public VillageTaxCommand(VillageTaxPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Messages m = plugin.messages();
        if (!sender.hasPermission("villagetax.use")) {
            m.send(sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            if (sender instanceof Player player) {
                new VillageListMenu(plugin, player, 0).open(player);
            } else {
                m.send(sender, "usage");
            }
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "gui" -> {
                if (sender instanceof Player player) {
                    new VillageListMenu(plugin, player, 0).open(player);
                } else {
                    m.send(sender, "player-only");
                }
            }
            case "list" -> list(sender);
            case "info" -> withVillage(sender, args, 1, village -> {
                for (String line : m.list("info-lines", plugin.manager().placeholders(village))) {
                    sender.sendMessage(line);
                }
            });
            case "rename" -> rename(sender, args);
            case "collect" -> withVillage(sender, args, 1, village -> {
                plugin.manager().notifyPayout(sender, village, plugin.manager().payout(village));
                plugin.manager().refreshSign(village);
            });
            case "remove" -> withVillage(sender, args, 1, village -> {
                plugin.manager().remove(village);
                m.send(sender, "removed", "name", village.name());
            });
            case "tp" -> teleport(sender, args);
            case "reload" -> {
                if (!sender.hasPermission("villagetax.admin")) {
                    m.send(sender, "no-permission");
                } else {
                    plugin.reloadAll();
                    m.send(sender, "reload-done");
                }
            }
            default -> m.send(sender, "unknown-subcommand");
        }
        return true;
    }

    private void list(CommandSender sender) {
        Messages m = plugin.messages();
        List<VillageTaxPoint> villages = plugin.manager().visibleTo(sender);
        if (villages.isEmpty()) {
            m.send(sender, "list-empty");
            return;
        }
        sender.sendMessage(m.raw("list-header", "count", String.valueOf(villages.size())));
        for (VillageTaxPoint village : villages) {
            sender.sendMessage(m.raw("list-entry", plugin.manager().placeholders(village)));
        }
    }

    private void rename(CommandSender sender, String[] args) {
        Messages m = plugin.messages();
        if (args.length < 3) {
            m.send(sender, "usage-rename");
            return;
        }
        withVillage(sender, args, 1, village -> {
            int max = plugin.settings().maxNameLength;
            Optional<String> name = NameValidator.sanitize(String.join(" ", Arrays.copyOfRange(args, 2, args.length)), max);
            if (name.isEmpty()) {
                m.send(sender, "rename-invalid", "max", String.valueOf(max));
                return;
            }
            plugin.manager().rename(village, name.get());
            m.send(sender, "renamed", "name", name.get());
        });
    }

    private void teleport(CommandSender sender, String[] args) {
        Messages m = plugin.messages();
        if (!sender.hasPermission("villagetax.admin")) {
            m.send(sender, "no-permission");
            return;
        }
        if (!(sender instanceof Player player)) {
            m.send(sender, "player-only");
            return;
        }
        withVillage(sender, args, 1, village -> {
            Location target = plugin.manager().teleportTarget(village);
            if (target == null) {
                m.send(sender, "teleport-unavailable", "name", village.name());
                return;
            }
            player.teleport(target);
            m.send(sender, "teleported", "name", village.name());
        });
    }

    /** Löst die Dorf-ID auf und prüft Berechtigung; ruft die Aktion nur bei Erfolg auf. */
    private void withVillage(CommandSender sender, String[] args, int idIndex, java.util.function.Consumer<VillageTaxPoint> action) {
        Messages m = plugin.messages();
        if (args.length <= idIndex) {
            m.send(sender, "usage");
            return;
        }
        VillageManager manager = plugin.manager();
        VillageTaxPoint village = manager.get(args[idIndex]);
        if (village == null) {
            m.send(sender, "not-found", "id", args[idIndex]);
            return;
        }
        if (!manager.canManage(sender, village)) {
            m.send(sender, "not-owner");
            return;
        }
        action.accept(village);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> result = new ArrayList<>();
        if (!sender.hasPermission("villagetax.use")) {
            return result;
        }
        if (args.length == 1) {
            addMatching(result, PLAYER_SUBS, args[0]);
            if (sender.hasPermission("villagetax.admin")) {
                addMatching(result, ADMIN_SUBS, args[0]);
            }
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            boolean takesId = List.of("info", "rename", "collect", "remove").contains(sub)
                    || (sub.equals("tp") && sender.hasPermission("villagetax.admin"));
            if (takesId) {
                List<String> ids = new ArrayList<>();
                for (VillageTaxPoint village : plugin.manager().visibleTo(sender)) {
                    ids.add(village.id());
                }
                addMatching(result, ids, args[1]);
            }
        }
        return result;
    }

    private static void addMatching(List<String> target, List<String> candidates, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        for (String candidate : candidates) {
            if (candidate.toLowerCase(Locale.ROOT).startsWith(lower)) {
                target.add(candidate);
            }
        }
    }
}
