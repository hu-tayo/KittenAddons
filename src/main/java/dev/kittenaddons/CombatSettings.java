package dev.kittenaddons;

final class CombatSettings {
    static class Hud {
        boolean enabled = false;
        double x, y, scale = 1;
        int color = 0xFFFFFF;
        Hud(double x, double y) { this.x = x; this.y = y; }
        void sanitize(Hud defaults) {
            x = finite(x, 0, 1, defaults.x);
            y = finite(y, 0, 1, defaults.y);
            scale = finite(scale, .5, 3, 1);
            color = Math.clamp(color, 0, 0xFFFFFF);
        }
    }
    static final class Mini extends Hud {
        int distance = 24, limit = 4;
        boolean bars = true, showDistance = true;
        Mini() { super(.03, .23); }
        void sanitize() { super.sanitize(new Mini()); distance = Math.clamp(distance, 4, 48); limit = Math.clamp(limit, 1, 8); }
    }
    static final class Gyro extends Hud {
        double radius = 8, reach = 25;
        boolean ring = true, counter = true, highlight = true;
        int highlightColor = 0xC084FC;
        double highlightWidth = .055;
        Gyro() { super(.54, .60); color = 0xC084FC; }
        void sanitize() { super.sanitize(new Gyro()); radius = finite(radius, 1, 16, 8); reach = finite(reach, 4, 40, 25); highlightColor = Math.clamp(highlightColor, 0, 0xFFFFFF); highlightWidth = finite(highlightWidth, .015, .2, .055); }
    }
    static final class Cooldowns extends Hud {
        boolean bars = true, ready = false;
        int limit = 8;
        Cooldowns() { super(.72, .30); }
        void sanitize() { super.sanitize(new Cooldowns()); limit = Math.clamp(limit, 1, 20); }
    }
    static final class Orb extends Hud {
        boolean ring = true, terrain = false, timer = true;
        double radius = 18, opacity = .85, width = .12;
        Orb() { super(.03, .70); }
        void sanitize() { super.sanitize(new Orb()); radius = finite(radius, 1, 30, 18); opacity = finite(opacity, 0, 1, .85); width = finite(width, .02, .3, .12); }
    }
    private static double finite(double value, double lo, double hi, double fallback) {
        return Double.isFinite(value) ? Math.clamp(value, lo, hi) : fallback;
    }
}
