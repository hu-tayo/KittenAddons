package dev.kittenaddons;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.LinkedHashSet;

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
    record Rooms(Set<Integer> cells, int entrance, int blood, Map<BloodRushRoute.Gap, Integer> links,
                 Set<BloodRushRoute.Gap> merged) {}

    static Rooms rooms(byte[] colors, Layout layout, String floor) {
        int originX = "F1".equals(floor) ? 22 : layout.x();
        int originZ = layout.z();
        int width = layout.roomSize();
        int stride = layout.stride();
        Set<Integer> cells = new LinkedHashSet<>();
        Map<BloodRushRoute.Gap, Integer> links = new LinkedHashMap<>();
        Set<BloodRushRoute.Gap> merged = new LinkedHashSet<>();
        int entrance = -1;
        int blood = -1;
        int size = BloodRushCounter.GRID_SIZE;
        for (int row = 0; row < size; row++) {
            for (int column = 0; column < size; column++) {
                int x = originX + column * stride + width / 2;
                int z = originZ + row * stride + width / 2;
                if (x >= SIZE || z >= SIZE) continue;
                int cell = row * size + column;
                int center = color(colors, x, z);
                // Room corners still identify occupied tiles when a checkmark covers the center.
                int corner = color(colors, x - width / 2, z - width / 2);
                if (center != 0 || corner != 0) cells.add(cell);
                if (corner == ENTRANCE_GREEN || center == ENTRANCE_GREEN) entrance = cell;
                if (blood(corner)) blood = cell;
                if (column + 1 < size && x + stride < SIZE) {
                    int gapX = x - width / 2 + width + 1;
                    addLink(links, merged, new BloodRushRoute.Gap(cell, cell + 1),
                            color(colors, gapX, z), color(colors, gapX, z - width / 2 + 1));
                }
                if (row + 1 < size && z + stride < SIZE) {
                    int gapZ = z - width / 2 + width + 1;
                    addLink(links, merged, new BloodRushRoute.Gap(cell, cell + size),
                            color(colors, x, gapZ), color(colors, x - width / 2 + 1, gapZ));
                }
            }
        }
        return new Rooms(cells, entrance, blood, links, merged);
    }

    private static void addLink(Map<BloodRushRoute.Gap, Integer> links, Set<BloodRushRoute.Gap> merged,
                                BloodRushRoute.Gap gap, int color, int shoulder) {
        if (color == 0) return;
        links.put(gap, color);
        if (shoulder != 0 && shoulder == color) merged.add(gap);
    }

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
