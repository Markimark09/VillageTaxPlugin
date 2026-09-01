package de.markimark09.villagetax;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class ConfigManager {

    private final VillageTaxPlugin plugin;
    private File villagesFile;
    private FileConfiguration villagesConfig;

    // Config-Werte
    public double taxPerVillager;
    public long payoutIntervalMillis;
    public int checkIntervalTicks;
    public int defaultRadius;
    public int defaultBeamHeight;

    public ConfigManager(VillageTaxPlugin plugin) {
        this.plugin = plugin;
    }

    public void loadMainConfig() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();

        taxPerVillager = plugin.getConfig().getDouble("tax-per-villager", 1.0);
        payoutIntervalMillis = plugin.getConfig().getLong("payout-interval-hours", 12) * 3600000L;
        checkIntervalTicks = plugin.getConfig().getInt("check-interval-seconds", 60) * 20;
        defaultRadius = plugin.getConfig().getInt("default-radius", 32);
        defaultBeamHeight = plugin.getConfig().getInt("default-beam-height", 100);
    }

    public void createDefaultConfig() {
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }

        File configFile = new File(plugin.getDataFolder(), "config.yml");
        if (!configFile.exists()) {
            plugin.saveResource("config.yml", false);
        }
    }

    public void setupVillagesFile() {
        villagesFile = new File(plugin.getDataFolder(), "villages.yml");
        if (!villagesFile.exists()) {
            try {
                villagesFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("Konnte villages.yml nicht erstellen!");
                e.printStackTrace();
            }
        }
        villagesConfig = YamlConfiguration.loadConfiguration(villagesFile);
    }

    public Map<String, VillageTaxPoint> loadVillages() {
        Map<String, VillageTaxPoint> map = new HashMap<>();

        ConfigurationSection section = villagesConfig.getConfigurationSection("villages");
        if (section == null) return map;

        for (String key : section.getKeys(false)) {
            ConfigurationSection v = section.getConfigurationSection(key);
            if (v == null) continue;

            String name = v.getString("name", key);
            String worldName = v.getString("world");
            World world = plugin.getServer().getWorld(worldName);
            if (world == null) {
                plugin.getLogger().warning("Welt '" + worldName + "' nicht gefunden für Dorf " + key);
                continue;
            }

            Location bellLoc = new Location(world,
                    v.getDouble("bell.x"), v.getDouble("bell.y"), v.getDouble("bell.z"));
            Location chestLoc = new Location(world,
                    v.getDouble("chest.x"), v.getDouble("chest.y"), v.getDouble("chest.z"));

            int radius = v.getInt("radius", defaultRadius);
            double pendingTax = v.getDouble("pendingTax", 0);
            long lastPayout = v.getLong("lastPayout", System.currentTimeMillis());

            // Farbe laden (falls vorhanden), sonst Standard LIME
            int red = v.getInt("color.red", 0);
            int green = v.getInt("color.green", 255);
            int blue = v.getInt("color.blue", 0);
            float size = (float) v.getDouble("color.size", 1.0);
            Particle.DustOptions dustOptions = new Particle.DustOptions(Color.fromRGB(red, green, blue), size);

            VillageTaxPoint point = new VillageTaxPoint(key, name, bellLoc, chestLoc, radius, dustOptions);
            point.setPendingTax(pendingTax);
            point.setLastPayout(lastPayout);

            map.put(key, point);
        }

        return map;
    }

    public void saveVillages(Map<String, VillageTaxPoint> villages) {
        villagesConfig.set("villages", null); // Clear

        for (VillageTaxPoint v : villages.values()) {
            String path = "villages." + v.getId();

            villagesConfig.set(path + ".name", v.getName());
            villagesConfig.set(path + ".world", v.getBellLocation().getWorld().getName());
            villagesConfig.set(path + ".bell.x", v.getBellLocation().getX());
            villagesConfig.set(path + ".bell.y", v.getBellLocation().getY());
            villagesConfig.set(path + ".bell.z", v.getBellLocation().getZ());
            villagesConfig.set(path + ".chest.x", v.getChestLocation().getX());
            villagesConfig.set(path + ".chest.y", v.getChestLocation().getY());
            villagesConfig.set(path + ".chest.z", v.getChestLocation().getZ());
            villagesConfig.set(path + ".radius", v.getRadius());
            villagesConfig.set(path + ".pendingTax", v.getPendingTax());
            villagesConfig.set(path + ".lastPayout", v.getLastPayout());

            Particle.DustOptions dust = v.getDustOptions();
            if (dust != null && dust.getColor() != null) {
                villagesConfig.set(path + ".color.red", dust.getColor().getRed());
                villagesConfig.set(path + ".color.green", dust.getColor().getGreen());
                villagesConfig.set(path + ".color.blue", dust.getColor().getBlue());
                villagesConfig.set(path + ".color.size", dust.getSize());
            }
        }

        try {
            villagesConfig.save(villagesFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Konnte villages.yml nicht speichern!");
            e.printStackTrace();
        }
    }

    public int getNextVillageNumber(Map<String, VillageTaxPoint> villages) {
        int max = 0;
        for (VillageTaxPoint v : villages.values()) {
            String name = v.getName();
            if (name.startsWith("Dorf ")) {
                try {
                    int num = Integer.parseInt(name.substring(5).trim());
                    if (num > max) max = num;
                } catch (NumberFormatException ignored) {}
            }
        }
        return max + 1;
    }
}