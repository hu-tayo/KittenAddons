package dev.kittenaddons;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClickOutsideTest {
    @Test void outsideDecisionUsesScreenBoundsResult() {
        assertFalse(ClickOutside.outsideBounds(10, 20, 10, 20, 100, 80));
        assertFalse(ClickOutside.outsideBounds(109.9, 99.9, 10, 20, 100, 80));
        assertTrue(ClickOutside.outsideBounds(9.9, 20, 10, 20, 100, 80));
        assertTrue(ClickOutside.outsideBounds(110, 20, 10, 20, 100, 80));
        assertTrue(ClickOutside.outsideBounds(10, 19.9, 10, 20, 100, 80));
        assertTrue(ClickOutside.outsideBounds(10, 100, 10, 20, 100, 80));
        assertTrue(ClickOutside.shouldClose(true, false));
        assertFalse(ClickOutside.shouldClose(false, false));
    }

    @Test void heldItemNeverCloses() {
        assertFalse(ClickOutside.shouldClose(true, true));
        assertFalse(ClickOutside.shouldClose(false, true));
    }

    @Test void excludesNormalizedTitleFragments() {
        var exclusions = List.of("Leap");
        assertTrue(ClickOutside.excluded("Spirit Leap", exclusions));
        assertTrue(ClickOutside.excluded("InfiniLeap™", exclusions));
        assertTrue(ClickOutside.excluded("§aSpirit §bLEAP", exclusions));
        assertFalse(ClickOutside.excluded("Storage", exclusions));
        assertFalse(ClickOutside.excluded("Storage", List.of(" ", "™")));
    }
}
