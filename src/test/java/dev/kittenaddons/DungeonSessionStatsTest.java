package dev.kittenaddons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DungeonSessionStatsTest {
    private final RngMeterParser parser = new RngMeterParser(new RngSettings());

    @Test
    void summarizesActualScoresAndSPlusRateByFloorAndProfile() {
        var stats = new DungeonSessionStats();
        stats.record("one", "F7", parser.runScore("Team Score: 310 (S+)"));
        stats.record("one", "F7", parser.runScore("Final Score: 290 (S)"));
        stats.record("one", "M7", parser.runScore("Dungeon Score: 303 (S+)"));
        stats.record("two", "F7", parser.runScore("Score: 240 (A)"));
        var floors = stats.summary("one");
        assertEquals(2, floors.size());
        assertEquals(new DungeonSessionStats.Summary("F7", 2, 1, 290, 310, 300), floors.getFirst());
        assertEquals("F7 · 2 runs · 1 S+ (50%) · score 300.0 avg (290–310)", floors.getFirst().describe());
        assertEquals("M7", floors.getLast().floor());
        assertEquals(0, stats.summary("two").getFirst().sPlus());
        assertNull(parser.runScore("Dungeon Score: 1,000/9,450"));
    }

    @Test
    void startsDisabledAndCanClearOneProfileOrTheSession() {
        assertFalse(new OverlayConfig().dungeonSessionStats);
        var stats = new DungeonSessionStats();
        stats.record("one", "F7", parser.runScore("Score: 310 (S+)"));
        stats.record("two", "F7", parser.runScore("Score: 300 (S+)"));
        stats.clear("one");
        assertTrue(stats.summary("one").isEmpty());
        assertEquals(1, stats.summary("two").size());
        stats.clear();
        assertTrue(stats.summary("two").isEmpty());
    }
}
