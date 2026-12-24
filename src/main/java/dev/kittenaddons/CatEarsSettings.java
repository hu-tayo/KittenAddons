package dev.kittenaddons;

final class CatEarsSettings {
    static final int[] PRESETS = {0x000000, 0xFFFFFF, 0xFF9900, 0x808080, 0xFF9EC7};

    enum Mode {
        ONLY_ME("Only me"), PLAYERS("Me + players"), EVERYONE("Everyone");

        final String label;

        Mode(String label) { this.label = label; }

        Mode next() {
            return switch (this) {
                case ONLY_ME -> PLAYERS;
                case PLAYERS -> EVERYONE;
                case EVERYONE -> ONLY_ME;
            };
        }
    }

    enum Target { SELF, PLAYER, NPC, HUMANOID }

    boolean enabled = true;
    Mode mode = Mode.ONLY_ME;
    boolean humanoids;
    int colour;
    int innerColour = 0xFF9EC7;
    double scale = 1;
    double heightOffset;
    double distance = 32;
    boolean hideInvisible = true;

    boolean shows(Target target) {
        return switch (target) {
            case SELF -> true;
            case PLAYER -> mode != Mode.ONLY_ME;
            case NPC -> mode == Mode.EVERYONE;
            case HUMANOID -> mode == Mode.EVERYONE && humanoids;
        };
    }

    void sanitize() {
        if (mode == null) mode = Mode.ONLY_ME;
        colour &= 0xFFFFFF;
        innerColour &= 0xFFFFFF;
        scale = Double.isFinite(scale) ? Math.clamp(scale, 0.5, 2) : 1;
        heightOffset = Double.isFinite(heightOffset) ? Math.clamp(heightOffset, -0.3, 0.3) : 0;
        distance = Double.isFinite(distance) ? Math.clamp(distance, 8, 64) : 32;
    }
}
