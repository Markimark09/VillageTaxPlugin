package de.markimark09.villagetax;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Unveränderlicher, validierter Snapshot der config.yml. */
public final class Settings {

    public final double taxPerVillager;
    public final long payoutIntervalTicks;
    public final long payoutOffsetTicks;
    public final int maxCatchupSlots;
    public final double maxPendingTax;
    public final int processIntervalTicks;
    public final int activationRange;
    public final int defaultRadius;
    public final int minRadius;
    public final int maxRadius;
    public final int radiusStep;
    public final int maxVillagesPerPlayer;
    public final int maxNameLength;
    public final int autosaveSeconds;
    public final Set<String> disabledWorlds;

    private Settings(FileConfiguration c) {
        taxPerVillager = Math.max(0.0, c.getDouble("tax-per-villager", 1.0));
        payoutIntervalTicks = Math.max(1200L, c.getLong("payout-interval-ticks", 12000L));
        payoutOffsetTicks = Math.floorMod(c.getLong("payout-offset-ticks", 6000L), payoutIntervalTicks);
        maxCatchupSlots = clamp(c.getInt("max-catchup-slots", 1), 1, 10);
        maxPendingTax = Math.max(0.0, c.getDouble("max-pending-tax", 3456.0));
        processIntervalTicks = clamp(c.getInt("process-interval-ticks", 100), 20, 1200);
        activationRange = clamp(c.getInt("activation-range", 96), 16, 512);
        minRadius = clamp(c.getInt("min-radius", 8), 1, 256);
        maxRadius = clamp(c.getInt("max-radius", 96), minRadius, 256);
        defaultRadius = clamp(c.getInt("default-radius", 32), minRadius, maxRadius);
        radiusStep = clamp(c.getInt("radius-step", 4), 1, 64);
        maxVillagesPerPlayer = Math.max(0, c.getInt("max-villages-per-player", 3));
        maxNameLength = clamp(c.getInt("max-name-length", 16), 4, 32);
        autosaveSeconds = clamp(c.getInt("autosave-seconds", 60), 10, 3600);
        Set<String> worlds = new HashSet<>();
        for (String w : c.getStringList("disabled-worlds")) {
            worlds.add(w.toLowerCase(Locale.ROOT));
        }
        disabledWorlds = Set.copyOf(worlds);
    }

    public static Settings load(FileConfiguration config) {
        return new Settings(config);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
