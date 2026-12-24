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
        assertFalse(limit.trySend(2, 14_999));
        assertFalse(limit.trySend(1, 15_000));
        assertTrue(limit.trySend(2, 15_000));
        assertFalse(limit.trySend(3, 29_999));
        assertTrue(limit.trySend(3, 30_000));
    }

    @Test
    void ignoresTheBerserkUltimateAndRecognizesServerRejections() {
        String ultimate = "§aRagnarok is ready to use! Press DROP to activate it!";
        assertFalse(Ragnarock.rejected(ultimate));
        assertFalse(Ragnarock.inPartyAfter(ultimate, false));
        assertFalse(Ragnarock.rejected("Ragnarok is on cooldown!"));
        assertTrue(Ragnarock.rejected("§cYou don't have enough mana to use this ability!"));
        assertTrue(Ragnarock.rejected("§cThis ability is on cooldown for 4s."));
        assertTrue(Ragnarock.rejected("§cThis item is on cooldown."));
        assertTrue(Ragnarock.rejected("§a150/150❤   §cNOT ENOUGH MANA   §b100/100✎", true));
    }

    @Test
    void usesPartyMembershipMessagesRatherThanInvitations() {
        assertTrue(Ragnarock.inPartyAfter("You have joined [MVP+] Player's party!", false));
        assertTrue(Ragnarock.inPartyAfter("Party Members (2)\nParty Leader: [VIP] Player ●", false));
        assertTrue(Ragnarock.inPartyAfter("Party Finder > Player joined the dungeon group!", false));
        assertFalse(Ragnarock.inPartyAfter("You left the party.", true));
        assertFalse(Ragnarock.inPartyAfter("You are not currently in a party.", true));
        assertFalse(Ragnarock.inPartyAfter("You have been kicked from the party by [VIP] Player.", true));
        assertFalse(Ragnarock.inPartyAfter("Player has invited you to join their party!", false));
        assertFalse(Ragnarock.inPartyAfter("Party > Player: You have joined my party!", false));
    }
}
