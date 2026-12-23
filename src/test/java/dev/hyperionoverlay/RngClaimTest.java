package dev.hyperionoverlay;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RngClaimTest {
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
