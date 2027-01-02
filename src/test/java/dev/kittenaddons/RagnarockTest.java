package dev.kittenaddons;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RagnarockTest {
    @Test
    void parsesMainStrengthFromLore() {
        assertEquals(new BigDecimal("250"), Ragnarock.strength("§7Strength: §c+250 §8(+20)"));
        assertEquals(new BigDecimal("1250.5"), Ragnarock.strength("Strength: +1,250.5 (+20) (+5)"));
        assertEquals(new BigDecimal("100"), Ragnarock.strength("Strength: +100"));
        assertEquals(new BigDecimal("100"), Ragnarock.strength("§c❁ Strength: +100"));
        assertNull(Ragnarock.strength("Gain Strength: +100 for 10s"));
        assertNull(Ragnarock.strength("Strength: +unknown"));
    }

    @Test
    void multipliesAndRoundsStrength() {
        assertEquals(375, Ragnarock.gained(new BigDecimal("250")));
        assertEquals(377, Ragnarock.gained(new BigDecimal("251")));
        assertEquals(376, Ragnarock.gained(new BigDecimal("250.5")));
    }

    @Test
    void throttlesPartyMessagesAndRejectsDuplicateCasts() {
        var limit = new Ragnarock.PartyRateLimit();
        assertTrue(limit.trySend(1, 0));
        assertFalse(limit.trySend(1, 10));
        assertFalse(limit.trySend(2, 19_999));
        assertFalse(limit.trySend(1, 20_000));
        assertTrue(limit.trySend(2, 20_000));
        assertFalse(limit.trySend(3, 39_999));
        assertTrue(limit.trySend(3, 40_000));
    }

    @Test
    void ignoresTheBerserkUltimateAndRecognizesServerRejections() {
        String ultimate = "§aRagnarok is ready to use! Press DROP to activate it!";
        assertFalse(Ragnarock.rejected(ultimate));
        assertFalse(Ragnarock.rejected("Ragnarok is on cooldown!"));
        assertTrue(Ragnarock.rejected("§cYou don't have enough mana to use this ability!"));
        assertTrue(Ragnarock.rejected("§cThis ability is on cooldown for 4s."));
        assertTrue(Ragnarock.rejected("§cThis item is on cooldown."));
        assertTrue(Ragnarock.rejected("§a150/150❤   §cNOT ENOUGH MANA   §b100/100✎", true));
    }

    @Test
    void actionBarCompletesOnlyOnceAfterTheCountdown() {
        var cast = new Ragnarock.CastState();
        cast.rightClick(1_000);
        assertFalse(cast.actionBar("§a150/150❤", 1_050));
        assertFalse(cast.actionBar("§eCASTING §6IN §e3s", 1_200));
        assertFalse(cast.actionBar("§eCASTING IN 2s", 2_300));
        assertFalse(cast.actionBar("§eCASTING IN 1s", 4_050));
        assertTrue(cast.actionBar("§a150/150❤   §6CASTING   §b500/500", 4_600));
        assertFalse(cast.actionBar("CASTING", 4_650));
    }

    @Test
    void ignoresActionBarWithoutARecentClickAndCountdown() {
        var cast = new Ragnarock.CastState();
        assertFalse(cast.actionBar("CASTING IN 1s", 100));
        assertFalse(cast.actionBar("CASTING", 1_200));
        cast.rightClick(2_000);
        assertFalse(cast.actionBar("CASTING", 2_100));
        assertFalse(cast.actionBar("CASTING IN 3s", 2_200));
        assertFalse(cast.actionBar("CASTING", 8_001));
    }

    @Test
    void sustainedGapInterruptsCountdown() {
        var cast = new Ragnarock.CastState();
        cast.rightClick(1_000);
        assertFalse(cast.actionBar("CASTING IN 3s", 1_200));
        assertFalse(cast.actionBar("§a150/150❤", 1_400));
        assertFalse(cast.actionBar("CASTING IN 1s", 3_200));
        assertFalse(cast.actionBar("CASTING", 4_200));
    }

    @Test
    void toleratesBriefOverlaysDuringCountdownAndBeforeConfirmation() {
        var cast = new Ragnarock.CastState();
        cast.rightClick(1_000);
        assertFalse(cast.actionBar("CASTING IN 3s", 1_300));
        assertFalse(cast.actionBar("§a150/150❤", 1_650));
        assertFalse(cast.actionBar("CASTING IN 2s", 2_300));
        assertFalse(cast.actionBar("CASTING IN 1s", 3_300));
        assertFalse(cast.actionBar("", 3_700));
        assertTrue(cast.actionBar("CASTING", 4_600));
        assertFalse(cast.actionBar("CASTING", 4_700));
    }

    @Test
    void explicitCancellationCannotCompleteEvenWithinTheGracePeriod() {
        var cast = new Ragnarock.CastState();
        cast.rightClick(1_000);
        assertFalse(cast.actionBar("CASTING IN 1s", 3_300));
        assertFalse(cast.actionBar("§a150/150❤   §c§lCANCELLED", 3_700));
        assertFalse(cast.actionBar("CASTING", 4_100));
    }

    @Test
    void newClickRequiresItsOwnCountdown() {
        var cast = new Ragnarock.CastState();
        cast.rightClick(1_000);
        assertFalse(cast.actionBar("CASTING IN 1s", 3_000));
        cast.rightClick(3_100);
        assertFalse(cast.actionBar("CASTING", 4_000));
    }

    @Test
    void buildsPartyCommandWithoutALeadingSlash() {
        var settings = new RagnarockSettings();
        assertTrue(settings.partyChat);
        assertEquals("pc Strength gained: 375", Ragnarock.partyCommand(settings.partyFormat, 375));
        assertEquals("pc Buff +377 Strength", Ragnarock.partyCommand("Buff +%STRENGTH% Strength", 377));
        assertEquals("", Ragnarock.partyCommand("   ", 377));
    }
}
