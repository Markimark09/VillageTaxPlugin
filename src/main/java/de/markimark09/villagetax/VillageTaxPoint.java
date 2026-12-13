package de.markimark09.villagetax;

import de.markimark09.villagetax.logic.PayoutSchedule;

import java.util.UUID;

/**
 * Datenmodell eines Dorfs. Hält nur Primitive und Namen (keine Location/World-Referenzen),
 * damit Dörfer in noch nicht geladenen Welten nicht verloren gehen.
 * Die Kiste liegt immer genau {@link #CHEST_OFFSET} Blöcke über dem Beacon.
 * Nur auf dem Main-Thread verwenden.
 */
public final class VillageTaxPoint {

    public static final int CHEST_OFFSET = 3;

    private final String id;
    private String name;
    private final String worldName;
    private final int x;
    private final int y;
    private final int z;
    private final BlockKey beaconKey;
    private final BlockKey chestKey;
    private int radius;
    private final UUID ownerUuid;
    private final String ownerName;

    private double pendingTax;
    private long lastPaidSlot = PayoutSchedule.UNSET;
    private long totalPaid;

    // nur zur Laufzeit, nicht gespeichert
    private int cachedVillagerCount;
    private BlockKey signKey;
    private String lastSignText;

    public VillageTaxPoint(String id, String name, String worldName, int x, int y, int z,
                           int radius, UUID ownerUuid, String ownerName) {
        this.id = id;
        this.name = name;
        this.worldName = worldName;
        this.x = x;
        this.y = y;
        this.z = z;
        this.beaconKey = new BlockKey(worldName, x, y, z);
        this.chestKey = new BlockKey(worldName, x, y + CHEST_OFFSET, z);
        this.radius = radius;
        this.ownerUuid = ownerUuid;
        this.ownerName = ownerName;
    }

    public String id() { return id; }
    public String name() { return name; }
    public void setName(String name) { this.name = name; }
    public String worldName() { return worldName; }
    public int x() { return x; }
    public int y() { return y; }
    public int z() { return z; }
    public int chestY() { return y + CHEST_OFFSET; }
    public BlockKey beaconKey() { return beaconKey; }
    public BlockKey chestKey() { return chestKey; }
    public int radius() { return radius; }
    public void setRadius(int radius) { this.radius = radius; }
    public UUID ownerUuid() { return ownerUuid; }
    public String ownerName() { return ownerName; }

    public double pendingTax() { return pendingTax; }
    public void setPendingTax(double pendingTax) { this.pendingTax = Math.max(0, pendingTax); }
    public void addPendingTax(double amount) { setPendingTax(this.pendingTax + amount); }

    public long lastPaidSlot() { return lastPaidSlot; }
    public void setLastPaidSlot(long slot) { this.lastPaidSlot = slot; }
    public long totalPaid() { return totalPaid; }
    public void setTotalPaid(long totalPaid) { this.totalPaid = Math.max(0, totalPaid); }
    public void addTotalPaid(long amount) { this.totalPaid += amount; }

    public int cachedVillagerCount() { return cachedVillagerCount; }
    public void setCachedVillagerCount(int count) { this.cachedVillagerCount = count; }
    public BlockKey signKey() { return signKey; }
    public void setSignKey(BlockKey signKey) { this.signKey = signKey; }
    public String lastSignText() { return lastSignText; }
    public void setLastSignText(String text) { this.lastSignText = text; }
}
