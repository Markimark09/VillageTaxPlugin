package de.markimark09.villagetax.storage;

import de.markimark09.villagetax.VillageTaxPoint;
import de.markimark09.villagetax.logic.AtomicFileWriter;
import de.markimark09.villagetax.logic.PayoutSchedule;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Persistenz für villages.yml.
 * Serialisiert wird auf dem Main-Thread (Datenkonsistenz), geschrieben wird asynchron und atomar
 * in einem einzelnen Writer-Thread. Beim Laden wird ein Backup (.bak) angelegt, eine defekte Datei
 * wird gesichert statt überschrieben.
 */
public final class VillageStorage {

    private final Logger log;
    private final Path file;
    private final ExecutorService writer;

    public VillageStorage(JavaPlugin plugin) {
        this.log = plugin.getLogger();
        this.file = plugin.getDataFolder().toPath().resolve("villages.yml");
        this.writer = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "VillageTax-Writer");
            thread.setDaemon(true);
            return thread;
        });
    }

    public Map<String, VillageTaxPoint> load(int defaultRadius) {
        Map<String, VillageTaxPoint> result = new LinkedHashMap<>();
        try {
            Files.createDirectories(file.getParent());
        } catch (IOException e) {
            log.log(Level.SEVERE, "Datenordner konnte nicht erstellt werden", e);
            return result;
        }
        if (!Files.exists(file)) {
            return result;
        }

        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file.toFile());
        } catch (IOException | InvalidConfigurationException e) {
            Path corrupt = file.resolveSibling("villages.yml.corrupt-" + System.currentTimeMillis());
            try {
                Files.copy(file, corrupt, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException copyError) {
                log.log(Level.SEVERE, "Defekte villages.yml konnte nicht gesichert werden", copyError);
            }
            log.log(Level.SEVERE, "villages.yml ist defekt und wurde nach " + corrupt.getFileName()
                    + " gesichert. Es werden keine Dörfer geladen.", e);
            return result;
        }

        try {
            Files.copy(file, file.resolveSibling("villages.yml.bak"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log.log(Level.WARNING, "Backup villages.yml.bak konnte nicht erstellt werden", e);
        }

        ConfigurationSection root = yaml.getConfigurationSection("villages");
        if (root == null) {
            return result;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(id);
            VillageTaxPoint village = section == null ? null : parse(id, section, defaultRadius);
            if (village == null) {
                log.warning("Dorf '" + id + "' ist unvollständig und wird übersprungen (siehe villages.yml.bak).");
                continue;
            }
            result.put(id, village);
        }
        return result;
    }

    private VillageTaxPoint parse(String id, ConfigurationSection s, int defaultRadius) {
        String world = s.getString("world");
        if (world == null || world.isBlank()) {
            return null;
        }
        // "bell" ist das Legacy-Format früherer Versionen
        ConfigurationSection pos = s.getConfigurationSection("beacon");
        if (pos == null) {
            pos = s.getConfigurationSection("bell");
        }
        if (pos == null || !pos.isSet("x") || !pos.isSet("y") || !pos.isSet("z")) {
            return null;
        }
        UUID owner = null;
        String ownerRaw = s.getString("owner");
        if (ownerRaw != null) {
            try {
                owner = UUID.fromString(ownerRaw);
            } catch (IllegalArgumentException ignored) {
                owner = null;
            }
        }
        VillageTaxPoint village = new VillageTaxPoint(id, s.getString("name", id), world,
                pos.getInt("x"), pos.getInt("y"), pos.getInt("z"),
                Math.max(1, s.getInt("radius", defaultRadius)), owner, s.getString("ownerName"));
        village.setPendingTax(s.getDouble("pendingTax", 0));
        village.setTotalPaid(s.getLong("totalPaid", 0));
        village.setLastPaidSlot(s.isSet("lastPaidSlot") ? s.getLong("lastPaidSlot") : PayoutSchedule.UNSET);
        return village;
    }

    /** Serialisiert auf dem aufrufenden Thread, schreibt asynchron. */
    public void saveAsync(Collection<VillageTaxPoint> villages) {
        String data = serialize(villages);
        try {
            writer.execute(() -> write(data));
        } catch (RejectedExecutionException e) {
            write(data);
        }
    }

    /** Wartet auf ausstehende Schreibvorgänge. Nur in onDisable aufrufen. */
    public void close() {
        writer.shutdown();
        try {
            if (!writer.awaitTermination(15, TimeUnit.SECONDS)) {
                log.warning("Speichern von villages.yml dauert zu lange, Abbruch.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void write(String data) {
        try {
            AtomicFileWriter.write(file, data);
        } catch (IOException e) {
            log.log(Level.SEVERE, "villages.yml konnte nicht gespeichert werden", e);
        }
    }

    private String serialize(Collection<VillageTaxPoint> villages) {
        YamlConfiguration yaml = new YamlConfiguration();
        ConfigurationSection root = yaml.createSection("villages");
        for (VillageTaxPoint v : villages) {
            ConfigurationSection s = root.createSection(v.id());
            s.set("name", v.name());
            s.set("world", v.worldName());
            ConfigurationSection beacon = s.createSection("beacon");
            beacon.set("x", v.x());
            beacon.set("y", v.y());
            beacon.set("z", v.z());
            s.set("radius", v.radius());
            if (v.ownerUuid() != null) {
                s.set("owner", v.ownerUuid().toString());
            }
            if (v.ownerName() != null) {
                s.set("ownerName", v.ownerName());
            }
            s.set("pendingTax", v.pendingTax());
            s.set("totalPaid", v.totalPaid());
            if (v.lastPaidSlot() != PayoutSchedule.UNSET) {
                s.set("lastPaidSlot", v.lastPaidSlot());
            }
        }
        return yaml.saveToString();
    }
}
