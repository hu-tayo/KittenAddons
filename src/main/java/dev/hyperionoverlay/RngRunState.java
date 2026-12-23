package dev.hyperionoverlay;

/** Tracks a dungeon through temporary sidebar gaps and deduplicates the three chat delivery paths. */
final class RngRunState {
    private static final long GRACE_MS = 10_000;
    private Object world;
    private String floor, recentFloor;
    private int elapsed = -1;
    private boolean recorded;
    private long lastSeen, lastScore = Long.MIN_VALUE;

    String floor() { return floor; }

    void world(Object next, long now) {
        if (world != next) {
            // A location event can arrive before the replacement client level is created.
            if (world != null || next == null) leave(now);
            world = next;
        }
    }

    void leave(long now) {
        if (floor != null) lastSeen = now;
        floor = null;
        elapsed = -1;
    }

    boolean observe(String next, int observedElapsed, boolean entry, long now) {
        boolean newRun = !next.equals(floor)
                || (observedElapsed >= 0 && elapsed >= 0 && observedElapsed + 10 < elapsed)
                || (entry && recorded && !duplicate(now));
        if (newRun) {
            recorded = false;
            elapsed = -1;
        }
        floor = recentFloor = next;
        lastSeen = now;
        if (observedElapsed >= 0) elapsed = observedElapsed;
        return newRun;
    }

    void summary(String next, long now) {
        // A replayed summary can arrive after changing worlds. Retain the run floor for its score.
        if (!next.equals(recentFloor) || (floor == null && now - lastSeen > GRACE_MS && !duplicate(now))) {
            recentFloor = next;
            recorded = false;
        }
        lastSeen = now;
    }

    String scoreFloor(long now) {
        if (recorded || duplicate(now) || recentFloor == null || (floor == null && now - lastSeen > GRACE_MS)) return null;
        recorded = true;
        lastScore = now;
        return recentFloor;
    }

    private boolean duplicate(long now) {
        return lastScore != Long.MIN_VALUE && now - lastScore < GRACE_MS;
    }
}
