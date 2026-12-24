package dev.kittenaddons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RagWindowDamageTest {
    @Test
    void parsesDamageAndRejectsNametags() {
        assertEquals(1_234_567, RagWindowDamage.parse("§c✧1,234,567✧§r"));
        assertEquals(1_200_000, RagWindowDamage.parse("1.2M"));
        assertEquals(850_000, RagWindowDamage.parse("850k"));
        assertEquals(1_100_000_000, RagWindowDamage.parse("1.1B"));
        assertEquals(234, RagWindowDamage.parse("234"));
        assertEquals(0, RagWindowDamage.parse("§aLv100 Zombie"));
        assertEquals(0, RagWindowDamage.parse("100 HP"));
        assertEquals(0, RagWindowDamage.parse("1,2"));
        assertEquals(0, RagWindowDamage.parse("1/2"));
    }

    @Test
    void formatsDamage() {
        assertEquals("900", RagWindowDamage.format(900));
        assertEquals("850.0k", RagWindowDamage.format(850_000));
        assertEquals("48.2M", RagWindowDamage.format(48_200_000));
        assertEquals("1.1B", RagWindowDamage.format(1_100_000_000));
    }

    @Test
    void restartsAndExpiresTenSecondsFromTheCast() {
        var window = new RagWindowDamage();
        assertNull(window.start(25));
        window.exclude(1);
        assertEquals(0, window.observe(1, "1M"));
        assertEquals(2000, window.observe(2, "2k"));
        assertEquals(0, window.observe(2, "2k"));
        assertNull(window.expire(10_024));
        assertEquals("Rag window: 2.0k damage (1 hits)", window.start(9_000).message());
        assertEquals(3000, window.observe(3, "3k"));
        assertNull(window.expire(18_999));
        assertEquals(new RagWindowDamage.Result(3000, 1), window.expire(19_000));
        assertEquals(0, window.observe(4, "3k"));
        assertNull(window.start(20_000));
        assertEquals("Rag window: no damage recorded", window.expire(30_000).message());
    }
}
