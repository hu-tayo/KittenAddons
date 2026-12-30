package dev.kittenaddons;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CombatTextTest {
    @Test void readsMinibossHealthWithoutGuessingMaximum() {
        var single = CombatText.mini("§c✯ Shadow Assassin §a36M❤");
        assertEquals(36_000_000, single.current());
        assertEquals(-1, single.maximum());
        var both = CombatText.mini("[Lv200] Lost Adventurer 1.5M/2M❤");
        assertEquals(1_500_000, both.current());
        assertEquals(2_000_000, both.maximum());
        assertNull(CombatText.mini("Shadow Assassin 0❤"));
        assertNull(CombatText.mini("Zombie 20M❤"));
    }

    @Test void readsOrbTimersAndRejectsStaticNames() {
        var orb = CombatText.orb("§5Plasmaflux §e59s");
        assertEquals("Plasmaflux", orb.name());
        assertEquals(59, orb.seconds());
        assertEquals(4, orb.strength());
        assertEquals(65, CombatText.orb("Overflux 1m 5s").seconds());
        assertEquals(30, CombatText.orb("Mana Flux 30s").seconds());
        assertEquals(30, CombatText.orb("Radiant 30s").seconds());
        assertNull(CombatText.orb("Radiant Power Orb"));
        assertNull(CombatText.orb("Overflux 0s"));
    }

    @Test void parsesCooldownUnits() {
        assertEquals(5, CombatText.cooldown("§8Cooldown: §a5s"));
        assertEquals(90, CombatText.cooldown("Cooldown: 1.5m"));
        assertEquals(0, CombatText.cooldown("Mana Cost: 50"));
    }

    @Test void sanitizesBadSettings() {
        var cfg = new OverlayConfig();
        cfg.gyro.radius = Double.NaN;
        cfg.miniboss.limit = 100;
        cfg.powerOrb.radius = -5;
        cfg.sanitize();
        assertEquals(8, cfg.gyro.radius);
        assertEquals(8, cfg.miniboss.limit);
        assertEquals(1, cfg.powerOrb.radius);
    }
}
