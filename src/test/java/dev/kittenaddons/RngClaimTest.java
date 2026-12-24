package dev.kittenaddons;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RngClaimTest {
    private static final String FOUND = "[VIP] whotayo just found a Second Master Star!";

    private static RngMeterData.Profile masterProfile() {
        var profile = new RngMeterData.Profile();
        profile.meter("M4").update(new RngMeterParser.MenuValue("M4", "Second Master Star", 10911, 11000));
        return profile;
    }

    @Test
    void ownDropResetsSelectedMeterAndKeepsSelection() {
        var profile = masterProfile();
        var parser = new RngMeterParser(new RngSettings());
        assertEquals(List.of("M4"), new RngClaim().fromChat(profile, null, "whotayo", "§a" + FOUND, parser));
        assertEquals(0, profile.meter("M4").current);
        assertEquals("Second Master Star", profile.meter("M4").item);
    }

    @Test
    void ignoresTeammatesAndUnselectedItems() {
        var profile = masterProfile();
        var parser = new RngMeterParser(new RngSettings());
        var claim = new RngClaim();
        assertTrue(claim.fromChat(profile, "M4", "whotayo", FOUND.replace("whotayo", "teammate"), parser).isEmpty());
        assertTrue(claim.fromChat(profile, "M4", "whotayo", "whotayo just found a First Master Star!", parser).isEmpty());
        assertEquals(10911, profile.meter("M4").current);
    }

    @Test
    void chatAndChestShareDeduplicationInEitherOrder() {
        var parser = new RngMeterParser(new RngSettings());
        assertEquals("M4", parser.floor("Catacombs - Floor 4 (Master Mode)", "Obsidian Chest"));
        for (boolean chatFirst : List.of(true, false)) {
            var profile = masterProfile();
            var claim = new RngClaim();
            var names = List.of("§5Second Master Star ✪");
            var first = chatFirst ? claim.fromChat(profile, "M4", "whotayo", FOUND, parser) : claim.claim(profile, "M4", names);
            assertEquals(List.of("M4"), first);
            profile.meter("M4").current = 30;
            var second = chatFirst ? claim.claim(profile, "M4", names) : claim.fromChat(profile, "M4", "whotayo", FOUND, parser);
            assertTrue(second.isEmpty());
            assertEquals(30, profile.meter("M4").current);
        }
    }

    @Test
    void claimsMatchingFloorOnceAndResyncs() {
        var profile = new RngMeterData.Profile();
        var meter = profile.meter("F2");
        meter.update(new RngMeterParser.MenuValue("F2", "Enchanted Book (Bank I)", 900, 1200));
        var claim = new RngClaim();
        assertFalse(RngClaim.matches(meter.item, "Enchanted Book (Bank II)"));
        assertEquals(List.of("F2"), claim.claim(profile, "F2", List.of("§aEnchanted Book (Bank I)")));
        assertEquals(0, meter.current);
        assertEquals("Enchanted Book (Bank I)", meter.item);
        meter.current = 50;
        assertTrue(claim.claim(profile, "F2", List.of(meter.item)).isEmpty());
        assertEquals(50, meter.current);
        assertTrue(new RngClaim().claim(profile, "F2", List.of(meter.item)).isEmpty());
        meter.dropSeen = false;
        assertEquals(List.of("F2"), new RngClaim().claim(profile, "F2", List.of(meter.item)));
        meter.current = 50;
        meter.update(new RngMeterParser.MenuValue("F2", meter.item, 10, 1200));
        assertEquals(10, meter.current);
    }

    @Test
    void titlePlaceholdersKeepColourCodes() {
        assertEquals("&6Giant's Sword", RngClaim.titleText("&6%ITEM%", "Giant's Sword", "M4"));
        assertEquals("&eRNG drop! M4 meter reset", RngClaim.titleText("&eRNG drop! %FLOOR% meter reset", "Giant's Sword", "M4"));
    }

    @Test
    void fallbackMatchesAllFloors() {
        var profile = new RngMeterData.Profile();
        profile.meter("F2").item = "Recombobulator 3000";
        profile.meter("F3").item = "Recombobulator 3000";
        profile.meter("F2").current = 100;
        profile.meter("F3").current = 200;
        assertEquals(2, new RngClaim().claim(profile, null, List.of("Recombobulator 3000")).size());
        assertEquals(0, profile.meter("F2").current);
        assertEquals(0, profile.meter("F3").current);
    }
}
