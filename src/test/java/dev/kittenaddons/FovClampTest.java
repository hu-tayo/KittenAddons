package dev.kittenaddons;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class FovClampTest {
    @Test
    void clampsCustomFovToSafeRange() {
        assertEquals(30, OverlayConfig.clampFov(Integer.MIN_VALUE));
        assertEquals(30, OverlayConfig.clampFov(30));
        assertEquals(130, OverlayConfig.clampFov(130));
        assertEquals(170, OverlayConfig.clampFov(170));
        assertEquals(170, OverlayConfig.clampFov(180));
        assertEquals(170, OverlayConfig.clampFov(Integer.MAX_VALUE));
    }
}
