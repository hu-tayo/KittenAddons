package dev.kittenaddons;

import java.util.Locale;
import java.util.regex.Pattern;

final class SpiritAnimals {
    enum Kind {
        BULL("Bull", "minecraft:cow", 0xEF5350),
        WOLF("Wolf", "minecraft:wolf", 0xFFAB40),
        SHEEP("Sheep", "minecraft:sheep", 0xAB7AFF),
        RABBIT("Rabbit", "minecraft:rabbit", 0x66DD88),
        CHICKEN("Chicken", "minecraft:chicken", 0xFFD54F),
        BAT("Bat", "minecraft:bat", 0x55DDEE);

        final String label, entityId;
        final int defaultColor;
        Kind(String label, String entityId, int defaultColor) {
            this.label = label; this.entityId = entityId; this.defaultColor = defaultColor;
        }
    }

    private static final Pattern FLOOR = Pattern.compile("(?i)\\b(?:Catacombs[^\\n]*?)?\\(([FM]4)\\)");
    private static final Pattern SPIRIT = Pattern.compile("(?i)\\bSpirit\\s+(Bull|Cow|Wolf|Sheep|Rabbit|Chicken|Bat)\\b");

    static boolean floorFour(String line) { return FLOOR.matcher(CombatText.strip(line)).find(); }

    static Kind type(String id) {
        for (Kind k : Kind.values()) if (k.entityId.equals(id)) return k;
        return null;
    }

    static Kind named(String text) {
        var m = SPIRIT.matcher(CombatText.strip(text));
        if (!m.find()) return null;
        String name = m.group(1).toUpperCase(Locale.ROOT);
        return name.equals("COW") ? Kind.BULL : Kind.valueOf(name);
    }

    static boolean thornChat(String line) {
        return CombatText.strip(line).matches("(?i)^\\[BOSS\\]\\s+Thorn:.*");
    }

    static final class Settings {
        boolean enabled;
        boolean throughBlocks = true;
        double width = .055, opacity = .15;
        int distance = 56;
        java.util.EnumMap<Kind, Boolean> animals = new java.util.EnumMap<>(Kind.class);
        java.util.EnumMap<Kind, Integer> colors = new java.util.EnumMap<>(Kind.class);
        Settings() { for (Kind k : Kind.values()) { animals.put(k, true); colors.put(k, k.defaultColor); } }
        void sanitize() {
            if (animals == null) animals = new java.util.EnumMap<>(Kind.class);
            if (colors == null) colors = new java.util.EnumMap<>(Kind.class);
            for (Kind k : Kind.values()) {
                if (animals.get(k) == null) animals.put(k, true);
                if (colors.get(k) == null) colors.put(k, k.defaultColor);
                colors.put(k, Math.clamp(colors.get(k), 0, 0xFFFFFF));
            }
            width = Double.isFinite(width) ? Math.clamp(width, .015, .2) : .055;
            opacity = Double.isFinite(opacity) ? Math.clamp(opacity, 0, 1) : .15;
            distance = Math.clamp(distance, 16, 96);
        }
    }
}
