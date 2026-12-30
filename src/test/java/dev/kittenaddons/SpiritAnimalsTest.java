package dev.kittenaddons;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SpiritAnimalsTest {
    @Test void recognizesBothFloorFourModes() {
        assertTrue(SpiritAnimals.floorFour("§7The Catacombs §a(M4)"));
        assertTrue(SpiritAnimals.floorFour("The Catacombs (F4)"));
        assertFalse(SpiritAnimals.floorFour("The Catacombs (M5)"));
        assertFalse(SpiritAnimals.floorFour("Dungeon Hub"));
    }

    @Test void recognizesThornWithoutMatchingOtherBosses() {
        assertTrue(SpiritAnimals.thornChat("§c[BOSS] Thorn: Welcome!"));
        assertFalse(SpiritAnimals.thornChat("[BOSS] Sadan: Welcome!"));
        assertFalse(SpiritAnimals.thornChat("Thorn: Welcome!"));
    }

    @Test void matchesSixSpiritTypesAndRejectsOrdinaryNames() {
        for (var k : SpiritAnimals.Kind.values()) {
            assertSame(k, SpiritAnimals.type(k.entityId));
            assertSame(k, SpiritAnimals.named("§cSpirit " + k.label + " §a25M❤"));
        }
        assertNull(SpiritAnimals.named("Sheep"));
        assertNull(SpiritAnimals.type("minecraft:armor_stand"));
        assertNull(SpiritAnimals.named("Spirit Bear"));
    }

    @Test void restoresMissingSettingsAndClampsInvalidValues() {
        var cfg = new OverlayConfig();
        cfg.spiritEsp.animals = null;
        cfg.spiritEsp.colors = null;
        cfg.spiritEsp.width = Double.NaN;
        cfg.spiritEsp.opacity = 7;
        cfg.gyro.highlightWidth = 5;
        cfg.sanitize();
        assertEquals(6, cfg.spiritEsp.animals.size());
        assertEquals(6, cfg.spiritEsp.colors.size());
        assertEquals(.055, cfg.spiritEsp.width);
        assertEquals(1, cfg.spiritEsp.opacity);
        assertEquals(.2, cfg.gyro.highlightWidth);
        assertTrue(cfg.spiritEsp.throughBlocks);
    }
}
