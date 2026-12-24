package dev.kittenaddons;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BloodRushMapTest {
    @Test
    void findsConnectorsInBothDirectionsWithoutCountingRoomPixels() {
        var colors = new byte[128 * 128];
        assertNull(BloodRushMap.scan(colors));
        for (int z = 5; z < 23; z++) {
            for (int x = 27; x < 45; x++) set(colors, x, z, 30);
        }
        set(colors, 24, 14, 119);
        set(colors, 36, 24, 18);
        set(colors, 14, 14, 18); // A red room center is not a door.
        set(colors, 46, 14, 119);
        set(colors, 46, 6, 63); // An adjoining tile in a larger room has no clear gap.
        var scan = BloodRushMap.scan(colors);
        assertEquals(new BloodRushMap.Layout(5, 5, 18), scan.layout());
        assertEquals(2, scan.doors().size());
        assertTrue(BloodRushMap.wither(scan.doors().get(new BloodRushMap.Pixel(24, 14))));
        assertTrue(BloodRushMap.blood(scan.doors().get(new BloodRushMap.Pixel(36, 24))));
    }

    private static void set(byte[] colors, int x, int z, int value) { colors[z * 128 + x] = (byte) value; }
}
