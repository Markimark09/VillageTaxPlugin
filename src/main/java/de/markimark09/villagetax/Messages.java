package de.markimark09.villagetax;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

/** Lädt messages.yml (mit Fallback auf die Defaults im JAR) und ersetzt {platzhalter}. */
public final class Messages {

    private final JavaPlugin plugin;
    private YamlConfiguration config = new YamlConfiguration();

    public Messages(JavaPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        if (!file.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        YamlConfiguration loaded = YamlConfiguration.loadConfiguration(file);
        try (InputStream in = plugin.getResource("messages.yml")) {
            if (in != null) {
                loaded.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
            }
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Standard-Nachrichten konnten nicht gelesen werden", e);
        }
        config = loaded;
    }

    /** Text ohne Präfix. Platzhalter als Schlüssel/Wert-Paare. */
    public String raw(String key, String... placeholders) {
        String text = config.getString(key);
        if (text == null) {
            return key;
        }
        return color(replace(text, placeholders));
    }

    public List<String> list(String key, String... placeholders) {
        List<String> result = new ArrayList<>();
        for (String line : config.getStringList(key)) {
            result.add(color(replace(line, placeholders)));
        }
        return result;
    }

    public String prefixed(String key, String... placeholders) {
        return raw("prefix") + raw(key, placeholders);
    }

    public void send(CommandSender target, String key, String... placeholders) {
        target.sendMessage(prefixed(key, placeholders));
    }

    private static String replace(String text, String... placeholders) {
        String result = text;
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            String value = placeholders[i + 1] == null ? "" : placeholders[i + 1];
            result = result.replace("{" + placeholders[i] + "}", value);
        }
        return result;
    }

    private static String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}
