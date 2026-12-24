package dev.kittenaddons;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BloodRushRouteTest {
    @Test
    void deduplicatesBothDirectionsOfAGap() {
        var gaps = new HashSet<BloodRushRoute.Gap>();
        gaps.add(new BloodRushRoute.Gap(0, 1));
        gaps.add(new BloodRushRoute.Gap(1, 0));
        assertEquals(1, gaps.size());
    }

    @Test
    void twoWitherDoorsAndOneBloodDoorRemainWhenTheBranchIsExcluded() {
        var first = new BloodRushRoute.Gap(0, 1);
        var passage = new BloodRushRoute.Gap(1, 7);
        var second = new BloodRushRoute.Gap(7, 8);
        var blood = new BloodRushRoute.Gap(8, 9);
        var branch = new BloodRushRoute.Gap(7, 13);
        var path = BloodRushRoute.shortest(0, 9, Set.of(first, passage, second, blood, branch));
        assertEquals(Set.of(first, passage, second, blood), path);
        var counter = new BloodRushCounter();
        for (var gap : path) {
            if (gap.equals(passage)) continue;
            counter.discover(gap.first(), gap.equals(blood) ? BloodRushCounter.DoorType.BLOOD : BloodRushCounter.DoorType.WITHER);
        }
        assertEquals(new BloodRushCounter.Counts(2, 1, 5), counter.counts(5));
        assertEquals("Rooms left: 3", BloodRushCounter.display(new BloodRushSettings(), counter.counts(5)).main());
    }

    @Test
    void emptyGridCellsDoNotBlockCompletion() {
        assertTrue(BloodRushRoute.complete(Set.of(0, 1, 7), Set.of(0, 1, 7)));
        assertFalse(BloodRushRoute.complete(Set.of(0, 1, 7), Set.of(0, 1)));
    }
}
