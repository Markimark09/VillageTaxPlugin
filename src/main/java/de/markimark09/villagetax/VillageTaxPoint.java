package de.markimark09.villagetax;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;

public class VillageTaxPoint {

    private final String id;
    private String name;
    private final Location bellLocation;
    private final Location chestLocation;
    private int radius;
    private double pendingTax;
    private long lastPayout;
    private int cachedVillagerCount;
    private Particle.DustOptions dustOptions;

    // Voller Konstruktor (mit Farbe)
    public VillageTaxPoint(String id, String name, Location bellLocation, Location chestLocation,
                           int radius, Particle.DustOptions dustOptions) {
        this.id = id;
        this.name = name;
        this.bellLocation = bellLocation;
        this.chestLocation = chestLocation;
        this.radius = radius;
        this.pendingTax = 0;
        this.lastPayout = System.currentTimeMillis();
        this.cachedVillagerCount = 0;
        this.dustOptions = (dustOptions != null)
                ? dustOptions
                : new Particle.DustOptions(Color.LIME, 1.0F);
    }

    // Bequemer Konstruktor OHNE Farbe -> nutzt automatisch Standardfarbe
    public VillageTaxPoint(String id, String name, Location bellLocation, Location chestLocation,
                           int radius) {
        this(id, name, bellLocation, chestLocation, radius,
                new Particle.DustOptions(Color.LIME, 1.0F));
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Location getBellLocation() { return bellLocation; }
    public Location getChestLocation() { return chestLocation; }
    public int getRadius() { return radius; }
    public void setRadius(int radius) { this.radius = radius; }

    public double getPendingTax() { return pendingTax; }
    public void setPendingTax(double pendingTax) { this.pendingTax = pendingTax; }
    public void addPendingTax(double amount) { this.pendingTax += amount; }
    public void clearPendingTax() { this.pendingTax = 0; }

    public long getLastPayout() { return lastPayout; }
    public void setLastPayout(long time) { this.lastPayout = time; }
    public int getCachedVillagerCount() { return cachedVillagerCount; }
    public void setCachedVillagerCount(int count) { this.cachedVillagerCount = count; }

    public Particle.DustOptions getDustOptions() { return dustOptions; }

    public void setDustOptions(Particle.DustOptions dustOptions) {
        this.dustOptions = (dustOptions != null)
                ? dustOptions
                : new Particle.DustOptions(Color.LIME, 1.0F);
    }
}