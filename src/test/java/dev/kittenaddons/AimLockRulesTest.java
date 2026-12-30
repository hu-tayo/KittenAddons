package dev.kittenaddons;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AimLockRulesTest {
    @Test void dungeonFloor() {
        assertEquals("M5", AimLockRules.floor("§7The Catacombs (M5)"));
        assertEquals("F7", AimLockRules.floor("The Catacombs (F7)"));
        assertNull(AimLockRules.floor("Hub"));
    }

    @Test void minibossNames() {
        assertTrue(AimLockRules.minibossName("Shadow Assassin"));
        assertTrue(AimLockRules.minibossName("§cLost Adventurer 30M❤"));
        assertFalse(AimLockRules.minibossName("Zombie"));
        assertFalse(AimLockRules.minibossName("Shadow Assassin Armour"));
    }

    @Test void ceilingColors() {
        assertEquals(0xFF55FF, AimLockRules.ceilingColor("minecraft:pink_wool"));
        assertEquals(0xFFFFFF, AimLockRules.ceilingColor("minecraft:white_wool"));
        assertEquals(0x55FF55, AimLockRules.ceilingColor("minecraft:lime_terracotta"));
        assertEquals(0xAA00AA, AimLockRules.ceilingColor("minecraft:purple_wool"));
        assertEquals(-1, AimLockRules.ceilingColor("minecraft:redstone_block"));
        assertEquals(-1, AimLockRules.ceilingColor("minecraft:red"));
    }

    @Test void angularDistanceAndRotation() {
        assertEquals(2, AimLockRules.angle(179, 0, -179, 0), .00001);
        assertEquals(90, AimLockRules.angle(0, 0, 90, 0), .00001);
        assertArrayEquals(new double[]{0, 0}, AimLockRules.rotation(0, 0, 1), .00001);
        assertArrayEquals(new double[]{-90, 0}, AimLockRules.rotation(1, 0, 0), .00001);
        assertEquals(-45, AimLockRules.rotation(1, 1, 0)[1], .00001);
    }

    @Test void configDefaultsAndBounds() {
        var s = new AimLockRules.Settings();
        assertFalse(s.enabled);
        assertTrue(s.miniboss && s.livid && s.avoidMobs);
        s.range = 100; s.acquireAngle = -1; s.sanitize();
        assertEquals(40, s.range);
        assertEquals(10, s.acquireAngle);
    }
}
