package dev.kittenaddons;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LividSprayRulesTest {
    private static void advance(LividSprayRules clock, int ticks) {
        for (int i = 0; i < ticks; i++) clock.serverTick();
    }

    @Test void requiresObservedOpeningAndImmunity() {
        var clock = new LividSprayRules();
        advance(clock, 1000);
        assertFalse(clock.ready(340));
        clock.opening();
        advance(clock, 339);
        assertFalse(clock.ready(340));
        clock.serverTick();
        assertTrue(clock.ready(340));
    }

    @Test void waitsForServerCooldown() {
        var clock = new LividSprayRules();
        clock.opening(); advance(clock, 340);
        assertTrue(clock.ready(340));
        clock.used();
        advance(clock, 99);
        assertFalse(clock.ready(340));
        clock.serverTick();
        assertTrue(clock.ready(340));
    }

    @Test void resetInvalidatesFight() {
        var clock = new LividSprayRules();
        clock.opening(); advance(clock, 340);
        assertTrue(clock.ready(340));
        clock.reset();
        assertFalse(clock.ready(340));
    }

    @Test void duplicateOpeningDoesNotRestartClock() {
        var clock = new LividSprayRules();
        clock.opening(); advance(clock, 20); clock.opening(); advance(clock, 320);
        assertTrue(clock.ready(340));
        assertFalse(clock.ready(390));
    }

    @Test void actualNpcNamesMatchCeilingAndRange() {
        assertEquals(AimLockRules.ceilingColor("minecraft:magenta_wool"), AimLockRules.lividCloneColor("Crossed Livid"));
        assertEquals(AimLockRules.ceilingColor("minecraft:red_wool"), AimLockRules.lividCloneColor("Hockey Livid"));
        assertEquals(-1, AimLockRules.lividCloneColor("Livid Dagger"));
        assertTrue(LividSprayRules.inRange(49));
        assertFalse(LividSprayRules.inRange(49.01));
        assertFalse(LividSprayRules.inRange(Double.NaN));
    }

    @Test void supportsNormalAndMasterModeFloorFive() {
        assertTrue(AimLockRules.lividFloor(AimLockRules.floor("§7The Catacombs (F5)")));
        assertTrue(AimLockRules.lividFloor(AimLockRules.floor("§7The Catacombs (M5)")));
        assertFalse(AimLockRules.lividFloor(AimLockRules.floor("The Catacombs (F6)")));
        assertFalse(AimLockRules.lividFloor(AimLockRules.floor("Dungeon Hub")));
    }

    @Test void configOffByDefaultAndBounds() {
        var s = new AimLockRules.Settings();
        assertFalse(s.autoIceSpray);
        assertEquals(1, s.mainWeaponSlot);
        assertEquals(340, s.immunityTicks);
        s.mainWeaponSlot = 100; s.immunityTicks = -1; s.sanitize();
        assertEquals(9, s.mainWeaponSlot);
        assertEquals(200, s.immunityTicks);
    }
}
