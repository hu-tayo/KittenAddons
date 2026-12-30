package dev.kittenaddons;

/** Counts observed server ticks independently of client FPS and wall time. */
final class LividSprayRules {
    static final int DEFAULT_IMMUNITY = 340;
    static final int COOLDOWN = 100;
    static final double RANGE = 7;

    private long ticks, opening = -1, lastUse = -1;

    void reset() { ticks = 0; opening = lastUse = -1; }

    void opening() { if (opening < 0) opening = ticks; }

    void used() { lastUse = ticks; }

    void serverTick() { ticks++; }

    boolean ready(int immunity) {
        return opening >= 0 && ticks - opening >= immunity
                && (lastUse < 0 || ticks - lastUse >= COOLDOWN);
    }

    static boolean inRange(double distanceSquared) {
        return Double.isFinite(distanceSquared) && distanceSquared >= 0 && distanceSquared <= RANGE * RANGE;
    }
}
