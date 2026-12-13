package de.markimark09.villagetax.logic;

/**
 * Reine Zeitlogik für Auszahlungen (keine Bukkit-Abhängigkeit, daher testbar).
 * Die Welt-Zeit wird in "Slots" eingeteilt. Ein Dorf wird ausgezahlt, sobald der aktuelle Slot
 * größer ist als der zuletzt ausgezahlte. Das ist robust gegen Lag, Schlafen, große Task-Intervalle
 * und Neustarts (der Slot wird persistiert).
 */
public final class PayoutSchedule {

    /** Marker für "noch nie initialisiert". */
    public static final long UNSET = Long.MIN_VALUE;

    private final long intervalTicks;
    private final long offsetTicks;

    public PayoutSchedule(long intervalTicks, long offsetTicks) {
        if (intervalTicks <= 0) {
            throw new IllegalArgumentException("intervalTicks muss > 0 sein");
        }
        this.intervalTicks = intervalTicks;
        this.offsetTicks = offsetTicks;
    }

    public long slotAt(long fullTime) {
        return Math.floorDiv(fullTime - offsetTicks, intervalTicks);
    }

    /** Anzahl auszuzahlender Slots (0 .. maxCatchup). */
    public long dueSlots(long lastPaidSlot, long currentSlot, int maxCatchup) {
        if (lastPaidSlot == UNSET || currentSlot <= lastPaidSlot || maxCatchup <= 0) {
            return 0;
        }
        return Math.min(currentSlot - lastPaidSlot, maxCatchup);
    }

    /** Wurde die Weltzeit zurückgesetzt, darf der gespeicherte Slot nicht in der Zukunft liegen. */
    public long normalize(long lastPaidSlot, long currentSlot) {
        if (lastPaidSlot == UNSET) {
            return currentSlot;
        }
        return Math.min(lastPaidSlot, currentSlot);
    }

    /** Ticks bis zum Beginn des nächsten Slots (1 .. intervalTicks). */
    public long ticksUntilNext(long fullTime) {
        return intervalTicks - Math.floorMod(fullTime - offsetTicks, intervalTicks);
    }
}
