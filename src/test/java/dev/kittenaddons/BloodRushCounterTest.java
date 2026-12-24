package dev.kittenaddons;

import org.junit.jupiter.api.Test;
import static dev.kittenaddons.BloodRushCounter.DoorType.BLOOD;
import static dev.kittenaddons.BloodRushCounter.DoorType.WITHER;
import static org.junit.jupiter.api.Assertions.*;

class BloodRushCounterTest {
    private static final int FULL_SCAN = BloodRushCounter.CELLS;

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
        counter.receive(BloodRushCounter.parse("The BLOOD DOOR has been opened!"), 1000);
        counter.opened(4, 1100);
        counter.discover(5, WITHER);
        assertEquals(new BloodRushCounter.Counts(0, 0, 28), counter.counts(28));
        assertFalse(counter.hidden(3999));
        assertTrue(counter.hidden(4000));
    }

    @Test
    void deduplicatesWorldAndChatInEitherOrder() {
        for (boolean chatFirst : new boolean[]{false, true}) {
            var counter = new BloodRushCounter();
            counter.discover(1, WITHER);
            counter.discover(2, WITHER);
            if (chatFirst) counter.receive(WITHER, 1000);
            counter.opened(1, 1050);
            counter.opened(1, 1050);
            if (!chatFirst) counter.receive(WITHER, 1100);
            assertFalse(counter.discover(1, WITHER));
            assertEquals(1, counter.counts(FULL_SCAN).wither());
            // A hidden second message can still be observed through the second door's blocks.
            counter.opened(2, 2000);
            assertEquals(0, counter.counts(FULL_SCAN).wither());
        }
    }

    @Test
    void showsScanProgressThenZeroWitherAndOneBlood() {
        var settings = new BloodRushSettings();
        settings.showBreakdown = false;
        var counter = new BloodRushCounter();
        assertEquals(new BloodRushCounter.Display("Rooms left: ?", "scanned 28/36"),
                BloodRushCounter.display(settings, counter.counts(28)));
        assertEquals(new BloodRushCounter.Display("Rooms left: 1", null),
                BloodRushCounter.display(settings, counter.counts(FULL_SCAN)));
        settings.showBreakdown = true;
        assertEquals(new BloodRushCounter.Display("Rooms left: 1", "0 wither · 1 blood"),
                BloodRushCounter.display(settings, counter.counts(FULL_SCAN)));
        counter.discover(1, BLOOD);
        counter.opened(1, 1000);
        assertEquals(new BloodRushCounter.Display("Rooms left: 0", "0 wither · 0 blood"),
                BloodRushCounter.display(settings, counter.counts(28)));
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
