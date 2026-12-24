package dev.kittenaddons;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DungeonDropStreaksTest {
    @Test
    void separatesProfilesFloorsAndSelectedRewards() {
        var streaks = new DungeonDropStreaks();
        assertFalse(streaks.enabled);
        streaks.record("one", "F7", "Necron's Handle", false);
        streaks.record("one", "M7", "Necron's Handle", false);
        streaks.record("two", "F7", "Necron's Handle", false);
        assertEquals(0, streaks.get("one", "F7", "Wither Scroll").runs());
        streaks.drop("one", "F7", "Necron's Handle");
        assertNull(streaks.record("one", "F7", "Necron's Handle", true));
        assertEquals(0, streaks.get("one", "F7", "Necron's Handle").runs());
        assertEquals(1, streaks.record("one", "F7", "necron's handle", false).runs());
        assertEquals(1, streaks.get("one", "M7", "Necron's Handle").runs());
        assertFalse(streaks.get("two", "F7", "Necron's Handle").observedDrop());
        assertTrue(streaks.get("one", "F7", "Necron's Handle").observedDrop());
        assertEquals(1, streaks.record("one", "F7", "Wither Scroll", false).runs());
        assertEquals(0, streaks.get("one", "F7", "Necron's Handle").runs());
    }

    @Test
    void persistsTrackedCountsAndReportsUnknownStartingHistory(@TempDir Path directory) throws IOException {
        var config = new OverlayConfig();
        config.dungeonDropStreaks.enabled = true;
        config.dungeonDropStreaks.record("one", "F6", "Giant's Sword", false);
        Path path = directory.resolve("hyperion.json");
        config.save(path);
        var restored = OverlayConfig.load(path).dungeonDropStreaks;
        assertTrue(restored.enabled);
        assertEquals("1 tracked run toward Giant's Sword (no drop observed)",
                restored.get("one", "F6", "Giant's Sword").description());
    }
}
