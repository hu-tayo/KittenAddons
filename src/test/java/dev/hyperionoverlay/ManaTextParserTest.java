package dev.hyperionoverlay;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ManaTextParserTest {
    @Test void parsesCostAndFormatting() {
        assertEquals(150, ManaTextParser.manaCost("\u00a7bMana Cost: \u00a7a150").orElseThrow());
        assertEquals(1234, ManaTextParser.manaCost("Mana Cost: 1,234").orElseThrow());
        assertTrue(ManaTextParser.manaCost("No cost here").isEmpty());
        assertTrue(ManaTextParser.manaCost("Mana Cost: 0").isEmpty());
        assertTrue(ManaTextParser.manaCost("Mana Cost: 999999999999999").isEmpty());
    }

    @Test void parsesCompleteHypixelActionBarAndIgnoresOverflow() {
        String raw = "\u00a7c2,000/2,000\u2764     \u00a7a500\u2748 Defense     "
                + "\u00a7b1,234 \u00a7f/\u00a7b 2,000\u00a0 \u270e Mana \u00a7d500\u02ac";
        var mana = ManaTextParser.mana(raw);
        assertTrue(mana.matched());
        assertTrue(mana.valid());
        assertEquals(1234, mana.current());
        assertEquals(2000, mana.maximum());
        assertEquals(0, ManaTextParser.mana("0/200\u270e Mana").current());
        assertFalse(ManaTextParser.mana("500\u02ac Overflow Mana").matched());
        assertFalse(ManaTextParser.mana("1/2 Health").matched());
    }

    @Test void parsesAquaManaBeforeSymbolFallback() {
        var mana = ManaTextParser.mana("\u00a764,222/3,847     \u00a7a872     \u00a7b4,990/4,990 \u00a735     \u00a74132/132");
        assertTrue(mana.valid());
        assertEquals(4990, mana.current());
        assertEquals(4990, mana.maximum());
        assertEquals(1234, ManaTextParser.mana("\u00a7b1,234/2,000 500/500\u270e").current());
    }

    @Test void reportsMatchedButInvalidNumbers() {
        var mana = ManaTextParser.mana("99999999999/200\u270e Mana");
        assertTrue(mana.matched());
        assertFalse(mana.valid());
    }
}
