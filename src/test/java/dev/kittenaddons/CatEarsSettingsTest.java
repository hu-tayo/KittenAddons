package dev.kittenaddons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CatEarsSettingsTest {
    @Test
    void filtersEveryTargetByMode() {
        var ears = new CatEarsSettings();
        for (var mode : CatEarsSettings.Mode.values()) {
            ears.mode = mode;
            ears.humanoids = false;
            assertTrue(ears.shows(CatEarsSettings.Target.SELF));
            assertEquals(mode != CatEarsSettings.Mode.ONLY_ME, ears.shows(CatEarsSettings.Target.PLAYER));
            assertEquals(mode == CatEarsSettings.Mode.EVERYONE, ears.shows(CatEarsSettings.Target.NPC));
            assertFalse(ears.shows(CatEarsSettings.Target.HUMANOID));
            ears.humanoids = true;
            assertEquals(mode == CatEarsSettings.Mode.EVERYONE, ears.shows(CatEarsSettings.Target.HUMANOID));
        }
    }

    @Test
    void colourPickerAcceptsSixDigitRgb() {
        assertEquals(0, OverlayConfig.parseHexColor("#000000"));
        assertEquals(0xFF9EC7, OverlayConfig.parseHexColor("ff9ec7"));
        assertThrows(IllegalArgumentException.class, () -> OverlayConfig.parseHexColor("#555"));
        assertThrows(IllegalArgumentException.class, () -> OverlayConfig.parseHexColor("orange"));
    }

    @Test
    void clampsDimensionsAndRecoversNonFiniteSettings() {
        var ears = new CatEarsSettings();
        ears.scale = 3;
        ears.heightOffset = -0.4;
        ears.distance = 100;
        ears.sanitize();
        assertEquals(2, ears.scale);
        assertEquals(-0.3, ears.heightOffset);
        assertEquals(64, ears.distance);
        ears.scale = Double.NaN;
        ears.heightOffset = Double.POSITIVE_INFINITY;
        ears.distance = 2;
        ears.sanitize();
        assertEquals(1, ears.scale);
        assertEquals(0, ears.heightOffset);
        assertEquals(8, ears.distance);
    }
}
