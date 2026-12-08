package com.retroconsolemedia.client;

import java.util.Arrays;
import java.util.Map;

record PhoneHomeLayout(String[] pins, Map<String, WidgetSize> widgetSizes) {
    static final int COLUMNS = 4;
    static final int ROWS = 6;
    static final int GRID_SLOTS = COLUMNS * ROWS;
    static final int DOCK_SLOTS = 3;
    static final int TOTAL_SLOTS = GRID_SLOTS + DOCK_SLOTS;

    static boolean isDockSlot(int slot) {
        return slot >= GRID_SLOTS;
    }

    static boolean isWidget(String key) {
        return key != null && key.startsWith("widget:");
    }

    WidgetSize sizeAt(int slot) {
        String key = pins[slot];
        return isWidget(key) ? widgetSizes.getOrDefault(key, WidgetSize.SMALL) : WidgetSize.SMALL;
    }

    /**
     * Returns the anchor of the item occupying each grid slot, or -1 for an empty slot.
     * A null result means that the proposed layout overlaps or crosses the grid boundary.
     */
    int[] occupiedGrid() {
        int[] occupied = new int[GRID_SLOTS];
        Arrays.fill(occupied, -1);
        for (int slot = 0; slot < pins.length; slot++) {
            if (pins[slot] == null) continue;
            if (isDockSlot(slot)) {
                if (isWidget(pins[slot])) return null;
                continue;
            }
            WidgetSize size = sizeAt(slot);
            int column = slot % COLUMNS;
            int row = slot / COLUMNS;
            if (column + size.columns > COLUMNS || row + size.rows > ROWS) return null;
            for (int dy = 0; dy < size.rows; dy++) {
                for (int dx = 0; dx < size.columns; dx++) {
                    int covered = slot + dy * COLUMNS + dx;
                    if (occupied[covered] >= 0) return null;
                    occupied[covered] = slot;
                }
            }
        }
        return occupied;
    }

    enum WidgetSize {
        SMALL(1, 1),
        WIDE(2, 1),
        LARGE(2, 2);

        final int columns;
        final int rows;

        WidgetSize(int columns, int rows) {
            this.columns = columns;
            this.rows = rows;
        }

        WidgetSize next() {
            return switch (this) {
                case SMALL -> WIDE;
                case WIDE -> LARGE;
                case LARGE -> SMALL;
            };
        }
    }
}
