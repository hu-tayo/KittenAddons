package dev.kittenaddons;

import org.junit.jupiter.api.Test;
import static dev.kittenaddons.BloodRushCounter.DoorType.BLOOD;
import static dev.kittenaddons.BloodRushCounter.DoorType.WITHER;
import static org.junit.jupiter.api.Assertions.*;

class BloodRushCounterTest {
    private static final int FULL_SCAN = BloodRushCounter.CELLS;

    @Test
    void appliesOffsetOnceAndClampsChatAndBlood() {
        var counter = new BloodRushCounter(-1);
        for (int i = 0; i < 3; i++) counter.discover(i, WITHER);
        counter.discover(4, BLOOD);
        assertEquals(2, counter.counts(FULL_SCAN).wither());
        counter.receive(WITHER, 1);
        assertEquals(1, counter.counts(FULL_SCAN).wither());
        counter.receive(WITHER, 2);
        counter.receive(WITHER, 3);
        assertFalse(counter.scanIncomplete());
        counter.receive(WITHER, 4);
        assertTrue(counter.scanIncomplete());
        counter.receive(BLOOD, 5);
        assertEquals(0, counter.counts(FULL_SCAN).left());
        assertEquals(0, new BloodRushCounter(-1).counts(FULL_SCAN).wither());
    }

    @Test
    void parsesExactDoorMessagesWithAnyRankAndName() {
        assertEquals(WITHER, BloodRushCounter.parse("Some_Name27 opened a WITHER door!"));
        assertEquals(WITHER, BloodRushCounter.parse(" §6[MVP§c++§6] §bOther_42 §aopened a WITHER door! "));
        assertEquals(WITHER, BloodRushCounter.parse("[A Custom Rank] [TAG] Name opened a WITHER door!"));
        assertEquals(BLOOD, BloodRushCounter.parse("§cThe BLOOD DOOR has been opened!"));
        assertNull(BloodRushCounter.parse("Party > Name: Name opened a WITHER door!"));
        assertNull(BloodRushCounter.parse("Name opened a WITHER door! Extra"));
        assertNull(BloodRushCounter.parse("The blood door has been opened!"));
    }

    @Test
    void countsDownAndPinsAtZeroWhenBloodOpens() {
        var counter = new BloodRushCounter();
        for (int i = 1; i <= 3; i++) counter.discover(i, WITHER);
        counter.discover(4, BLOOD);
        assertEquals(4, counter.counts(FULL_SCAN).left());
        var opened = BloodRushCounter.parse("[VIP] SamePlayer opened a WITHER door!");
        for (int left = 3; left >= 1; left--) {
            counter.receive(opened, 1000);
            assertEquals(left, counter.counts(FULL_SCAN).left());
        }
        counter.receive(opened, 1000);
        assertEquals(0, counter.counts(FULL_SCAN).wither());
        assertEquals(1, counter.counts(FULL_SCAN).left());
        assertTrue(counter.scanIncomplete());
        counter.receive(BloodRushCounter.parse("The BLOOD DOOR has been opened!"), 1000);
        counter.markOpened(4);
        counter.discover(5, WITHER);
        assertEquals(new BloodRushCounter.Counts(0, 0, 28), counter.counts(28));
        assertFalse(counter.hidden(3999));
        assertTrue(counter.hidden(4000));
    }

    @Test
    void tracksDoorPositionsWithoutChangingTheChatCountdown() {
        for (boolean chatFirst : new boolean[]{false, true}) {
            var counter = new BloodRushCounter();
            counter.discover(1, WITHER);
            counter.discover(2, WITHER);
            if (chatFirst) counter.receive(WITHER, 1000);
            assertTrue(counter.markOpened(1));
            assertFalse(counter.markOpened(1));
            assertEquals(chatFirst ? 1 : 2, counter.counts(FULL_SCAN).wither());
            if (!chatFirst) counter.receive(WITHER, 1100);
            assertFalse(counter.discover(1, WITHER));
            assertEquals(1, counter.counts(FULL_SCAN).wither());
            counter.receive(WITHER, 2000);
            assertEquals(0, counter.counts(FULL_SCAN).wither());
            assertTrue(counter.markOpened(2));
            assertEquals(0, counter.counts(FULL_SCAN).wither());
        }
    }

    @Test
    void requiresEvidenceBeforeCountingBlood() {
        var settings = new BloodRushSettings();
        var counter = new BloodRushCounter();
        assertFalse(counter.foundDoors());
        assertEquals(0, counter.counts(FULL_SCAN).blood());
        counter.discover(1, BLOOD);
        assertTrue(counter.foundDoors());
        assertEquals(new BloodRushCounter.Display("Rooms left: 1", "0 wither · 1 blood"),
                BloodRushCounter.display(settings, counter.counts(FULL_SCAN)));
        assertTrue(counter.markOpened(1));
        counter.receive(BLOOD, 1000);
        assertEquals(new BloodRushCounter.Display("Rooms left: 0", "0 wither · 0 blood"),
                BloodRushCounter.display(settings, counter.counts(28)));
    }

    @Test
    void usesMapDiscoveriesOnlyWhenTheWorldHasNoWitherDoors() {
        var counter = new BloodRushCounter();
        counter.observeMap(2, false);
        assertEquals(new BloodRushCounter.Counts(2, 0, 12), counter.counts(12));
        counter.receive(WITHER, 1000);
        counter.observeMap(2, true);
        assertEquals(new BloodRushCounter.Counts(1, 1, 20), counter.counts(20));
        counter.discover(1, WITHER);
        counter.discover(2, WITHER);
        counter.discover(3, WITHER);
        assertEquals(new BloodRushCounter.Counts(2, 1, FULL_SCAN), counter.counts(FULL_SCAN));
    }

    @Test
    void substitutesAllPlaceholdersAndTranslatesColourCodes() {
        var settings = new BloodRushSettings();
        settings.mainFormat = "&c%LEFT% &lrooms&r (%WITHER%/%BLOOD%) &z";
        settings.breakdownFormat = "&7%WITHER% wither & %BLOOD% blood (&A%LEFT%)";
        assertEquals(new BloodRushCounter.Display("§c4 §lrooms§r (3/1) &z", "§73 wither & 1 blood (§A4)"),
                BloodRushCounter.display(settings, new BloodRushCounter.Counts(3, 1, FULL_SCAN)));
    }
}
