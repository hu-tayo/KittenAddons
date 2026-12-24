package dev.kittenaddons;

import java.util.LinkedHashMap;
import java.util.Map;

final class BloodRushMap {
    static final int SIZE = 128;
    private static final int ENTRANCE_GREEN = 30;
    private static final int LOCKED_WITHER_BLACK = 119;
    private static final int BLOOD_RED = 18;

    record Pixel(int x, int z) {}
    record Layout(int x, int z, int roomSize) {
        int stride() { return roomSize + 4; }
    }
    record Scan(Layout layout, Map<Pixel, Integer> doors) {}

    private BloodRushMap() {}

    static Scan scan(byte[] colors) {
        if (colors.length != SIZE * SIZE) return null;
        Layout layout = findEntrance(colors);
        if (layout == null) return null;
        Map<Pixel, Integer> doors = new LinkedHashMap<>();
        int width = layout.roomSize();
        for (int z = layout.z(); z + width <= SIZE; z += layout.stride()) {
            for (int x = layout.x(); x + width <= SIZE; x += layout.stride()) {
                if (x + layout.stride() + width <= SIZE && color(colors, x + width + 1, z + 1) == 0) {
                    sample(colors, doors, x + width + 1, z + width / 2);
                }
                if (z + layout.stride() + width <= SIZE && color(colors, x + 1, z + width + 1) == 0) {
                    sample(colors, doors, x + width / 2, z + width + 1);
                }
            }
        }
        return new Scan(layout, doors);
    }

    static boolean wither(int color) { return color >>> 2 == LOCKED_WITHER_BLACK >>> 2; }

    static boolean blood(int color) { return color >>> 2 == BLOOD_RED >>> 2; }

    private static void sample(byte[] colors, Map<Pixel, Integer> doors, int x, int z) {
        int color = color(colors, x, z);
        if (color != 0) doors.put(new Pixel(x, z), color);
    }

    // The green entrance tile gives both the tile stride and the pixel grid alignment.
    private static Layout findEntrance(byte[] colors) {
        for (int z = 0; z + 1 < SIZE; z++) {
            int start = 0;
            for (int x = 0; x <= SIZE; x++) {
                if (x < SIZE && color(colors, x, z) == ENTRANCE_GREEN) continue;
                int width = x - start;
                if ((width == 16 || width == 18) && color(colors, start, z + 1) == ENTRANCE_GREEN
                        && color(colors, x - 1, z + 1) == ENTRANCE_GREEN) {
                    return new Layout(start % (width + 4), z % (width + 4), width);
                }
                start = x + 1;
            }
        }
        return null;
    }

    private static int color(byte[] colors, int x, int z) { return Byte.toUnsignedInt(colors[z * SIZE + x]); }
}
