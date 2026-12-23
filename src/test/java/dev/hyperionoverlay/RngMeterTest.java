package dev.hyperionoverlay;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class RngMeterTest {
    @Test
    void parsesMenuFloorSelectionAndProgress() {
        var parser = new RngMeterParser(new RngSettings());
        String lines = String.join("\n", List.of("§aMaster Mode Catacombs - Floor IV", "§7Selected Drop: §6Giant's Sword",
                "§eProgress: 72.3% (45,200/62,500)"));
        var tooltip = String.join("\n", lines.lines().map(RngMeterParser::strip).toList());
        assertEquals(new RngMeterParser.MenuValue("M4", "Giant's Sword", 45200, 62500),
                parser.menuValue("Dungeon RNG Meter", tooltip));
        assertEquals(new RngMeterParser.MenuValue("F7", "Necron's Handle", 100, 200),
                parser.menuValue("F7 RNG Meter", "Selected Item:\nNecron's Handle\nProgress:\n100 / 200"));
        assertEquals(new RngMeterParser.MenuValue("F1", "", 0, 0),
                parser.menuValue("RNG Meter", "Floor I\nNo drop selected"));
        assertEquals(new RngMeterParser.MenuValue("M2", "Item", 10, 100),
                parser.menuValue("Master Mode RNG Meter", "Floor II\nSelected Drop: Item\nProgress: 10/100"));
        assertNull(parser.menuValue("RNG Meter", "Floor VI\nProgress: 10/100"));
        assertEquals("F6", parser.first("dungeonFloor", "The Catacombs (F6)"));
        assertEquals("300", parser.first("runScore", "Team Score: 300 (S+)"));
        assertEquals("c6f0ae90-0473-4a5b-bf20-b97221e6d8dc",
                parser.first("profile", "Profile ID: c6f0ae90-0473-4a5b-bf20-b97221e6d8dc"));
    }

    @Test
    void configurablePatternsAndFallback() {
        var settings = new RngSettings();
        settings.patterns.put("runScore", "Points = (\\d+)");
        settings.patterns.put("progress", "[");
        var parser = new RngMeterParser(settings);
        assertEquals("298", parser.first("runScore", "Points = 298"));
        assertEquals(new RngMeterParser.MenuValue("F3", "Item", 10, 100),
                parser.menuValue("RNG Meter", "Floor III\nSelected Item: Item\nProgress: 10/100"));
    }

    @Test
    void parsesRealOverviewTooltipsAndAbbreviatedGoals() {
        var parser = new RngMeterParser(new RngSettings());
        String tooltip = """
                Catacombs (F2) RNG Meter
                selected drop will be guaranteed to
                drop in a chest in your next eligible run!

                Selected Drop
                Recombobulator 3000

                Progress: 8.1%
                                          762/9.4k
                """;
        var overview = parser.menuValue("Catacombs RNG Meters", tooltip);
        assertEquals(new RngMeterParser.MenuValue("F2", "Recombobulator 3000", 762, 9400, false), overview);
        assertEquals(new RngMeterParser.MenuValue("M4", "Second Master Star", 12345, 281100, false),
                parser.menuValue("Catacombs RNG Meters", "Catacombs (M4) RNG Meter\nSelected Drop\nSecond Master Star\nProgress: 4.4%\n  12,345/281.1k"));
        assertEquals(160_000, RngMeterParser.number("160k"));
        assertEquals(2_500_000, RngMeterParser.number("2.5M"));
        assertEquals(new RngMeterParser.MenuValue("M7", "", 3456, 0),
                parser.menuValue("Catacombs RNG Meters", "Catacombs (M7) RNG Meter\nYou don't have an RNG drop selected.\nStored Dungeon Score: 3,456"));
        assertEquals(new RngMeterParser.MenuValue("F1", "", 762, 1000, false),
                parser.menuValue("Catacombs RNG Meters", "Catacombs (F1) RNG Meter\nYou don't have an RNG drop\nselected. Choose one to start\nProgress: 76.2%\n  762/1k"));
    }

    @Test
    void selectsActualRewardAndKeepsExactGoal() {
        var parser = new RngMeterParser(new RngSettings());
        String title = "Catacombs (F2) RNG Meter";
        var other = parser.menuValue(title, "Red Scarf\nDungeon Score: 762/1,260\nClick to select!");
        var exact = parser.menuValue(title, "Recombobulator 3000\nDungeon Score: 762/9,450\nSELECTED");
        var realSelected = parser.menuValue(title, "Recombobulator 3000\nProgress: 8.1%\n  762/9.4k\nSELECTED");
        assertEquals(new RngMeterParser.MenuValue("F2", "", 762, 0), other);
        assertEquals(new RngMeterParser.MenuValue("F2", "Recombobulator 3000", 762, 9450), exact);
        assertEquals(new RngMeterParser.MenuValue("F2", "Recombobulator 3000", 762, 9400, false), realSelected);
        assertEquals(exact, RngMeterParser.MenuValue.preferred(other, exact));
        assertEquals(realSelected, RngMeterParser.MenuValue.preferred(realSelected, other));
        assertEquals(exact, RngMeterParser.MenuValue.preferred(exact, realSelected));
        var meter = new RngMeterData.Meter();
        meter.update(exact);
        meter.update(new RngMeterParser.MenuValue("F2", "Recombobulator 3000", 1095, 9400, false));
        assertEquals(1095, meter.current);
        assertEquals(9450, meter.required);
        meter.update(new RngMeterParser.MenuValue("F2", "Scarf's Studies", 1095, 1260, false));
        assertEquals(1260, meter.required);
    }

    @Test
    void parsesFloorAndRankFromRealChatAndSidebar() {
        var parser = new RngMeterParser(new RngSettings());
        assertEquals("F2", parser.enteredFloor("[VIP] whotayo entered The Catacombs, Floor II!"));
        assertEquals("M4", parser.enteredFloor("[MVP+] Someone entered MM The Catacombs, Floor IV!"));
        assertEquals("F7", parser.enteredFloor("Player entered The Catacombs, Floor VII!"));
        assertEquals("M4", parser.first("dungeonFloor", RngMeterParser.strip("§eThe Catacombs §7(" + "§cM" + "4)")));
        assertEquals("M4", parser.apiFloor("dungeon", "Catacombs (M4)"));
        assertEquals("F2", parser.apiFloor("dungeon_f2", ""));
        assertEquals("F2", parser.first("summaryFloor", "The Catacombs - F2"));
        assertEquals(new RngMeterParser.RunScore(303, "S+", 303), parser.runScore("Score: 303 (S+)"));
        assertEquals(new RngMeterParser.RunScore(280, "S", 196), parser.runScore("Score: 280 (S)"));
        assertEquals(new RngMeterParser.RunScore(260, "A", 0), parser.runScore("Score: 260 (A)"));
        assertNull(parser.runScore("Dungeon Score: 762/1,260"));
    }

    @Test
    void deduplicatesReplayedScoreAndClearsFloorOnWorldChange() {
        var run = new RngRunState();
        Object dungeon = new Object();
        run.world(dungeon, 1000);
        assertTrue(run.observe("F2", -1, true, 1000));
        assertFalse(run.observe("F2", 42, false, 43_000));
        assertEquals("F2", run.floor());
        run.summary("F2", 100_000);
        assertEquals("F2", run.scoreFloor(100_000));
        run.summary("F2", 100_001);
        assertNull(run.scoreFloor(100_001));
        run.world(new Object(), 101_000);
        assertNull(run.floor());
        run.summary("F2", 101_001);
        assertNull(run.scoreFloor(101_001));
        assertTrue(run.observe("F2", 0, true, 120_000));
        assertEquals("F2", run.scoreFloor(200_000));
    }

    @Test
    void upgradesOldDefaultPatternsButPreservesCustomPatterns() {
        var settings = new RngSettings();
        settings.patterns.put("dungeonFloor", "(?i)Catacombs[^\\n]*?\\b([FM][1-7])\\b");
        settings.patterns.put("progress", "(?i)\\bProgress\\b[^\\r\\n]*?(?:\\R\\s*)?([\\d,]+)\\s*/\\s*([\\d,]+)");
        settings.patterns.put("runScore", "Points = (\\d+)");
        settings.sanitize();
        var parser = new RngMeterParser(settings);
        assertEquals("F2", parser.first("dungeonFloor", "(F2)"));
        assertEquals("9.4k", parser.match("progress", "Progress: 8.1%\n 762/9.4k").group(2));
        assertEquals("299", parser.first("runScore", "Points = 299"));
    }

    @Test
    void estimatesAndSourceOfTruth() {
        var meter = new RngMeterData.Meter();
        assertEquals("no item selected", meter.itemName());
        assertEquals("-", meter.runs(300));
        assertTrue(meter.update(new RngMeterParser.MenuValue("M4", "Giant's Sword", 45200, 62500)));
        assertEquals("58", meter.runs(300));
        meter.record(200);
        assertEquals("86", meter.runs(300));
        for (int i = 0; i < 10; i++) meter.record(300);
        assertEquals(10, meter.scores.size());
        assertEquals("47", meter.runs(300));
        meter.update(new RngMeterParser.MenuValue("M4", "Giant's Sword", 1000, 62500));
        assertEquals(1000, meter.current);
        assertEquals(10, meter.scores.size());
        meter.record(300);
        meter.update(new RngMeterParser.MenuValue("M4", "Giant's Sword", 62500, 62500));
        assertTrue(meter.full());
        assertEquals("0", meter.runs(300));
        assertEquals("&6Giant's Sword 62,500/62,500 100.0% 300 0 M4 {unknown}",
                RngMeterData.message("&6{item} {current}/{required} {percent}% {gained} {runs} {floor} {unknown}", "M4", meter, 300, 300));
    }

    @Test
    void dataAndSettingsPersistPerProfile(@TempDir Path dir) throws Exception {
        var path = dir.resolve("rng.json");
        var data = new RngMeterData();
        data.profile("one").lastFloor = "M4";
        var meter = data.profile("one").meter("M4");
        meter.update(new RngMeterParser.MenuValue("M4", "Giant's Sword", 45200, 62500));
        meter.record(300);
        data.profile("two").meter("M4").record(200);
        data.profile("one").meter("F4").record(150);
        data.save(path);
        var loaded = RngMeterData.load(path);
        assertEquals("M4", loaded.profile("one").lastFloor);
        assertEquals(45500, loaded.profile("one").meter("M4").current);
        assertEquals(List.of(300), loaded.profile("one").meter("M4").scores);
        assertEquals(List.of(200), loaded.profile("two").meter("M4").scores);
        assertEquals(List.of(150), loaded.profile("one").meter("F4").scores);
        loaded.profiles.remove("one");
        loaded.save(path);
        assertFalse(RngMeterData.load(path).profiles.containsKey("one"));

        var config = new OverlayConfig();
        config.rng.normalMessage = "";
        config.rng.defaultScore = 280;
        config.rng.patterns.put("runScore", "Points = (\\d+)");
        var configPath = dir.resolve("config.json");
        config.save(configPath);
        var reloaded = OverlayConfig.load(configPath);
        assertEquals("", reloaded.rng.normalMessage);
        assertEquals(280, reloaded.rng.defaultScore);
        assertEquals("Points = (\\d+)", reloaded.rng.patterns.get("runScore"));
    }
}
