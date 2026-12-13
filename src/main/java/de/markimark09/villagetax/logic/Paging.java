package de.markimark09.villagetax.logic;

/** Seitenberechnung für Menüs. */
public final class Paging {

    private Paging() {
    }

    public static int pageCount(int totalItems, int perPage) {
        if (perPage <= 0) {
            throw new IllegalArgumentException("perPage muss > 0 sein");
        }
        return Math.max(1, (totalItems + perPage - 1) / perPage);
    }

    public static int clampPage(int page, int pageCount) {
        return Math.max(0, Math.min(page, pageCount - 1));
    }
}
