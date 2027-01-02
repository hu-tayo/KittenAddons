package dev.kittenaddons;

import java.util.Locale;
import java.util.regex.Pattern;

final class AimLockRules {
    private static final Pattern FLOOR = Pattern.compile("(?i)\\(([FM][1-7])\\)");
    private static final Pattern MINI = Pattern.compile("(?i)^(Shadow Assassin|Lost Adventurer|Angry Archaeologist|Frozen Adventurer|King Midas|Superior Adventurer)$");
    private static final Pattern LIVID = Pattern.compile("(?i)\\b(?:Vendetta |Crossed |Hockey |Doctor |Frog |Smile |Scream |Purple |Arcade )?Livid\\b");

    static final class Settings {
        boolean enabled, miniboss = true, livid = true, avoidMobs = true;
        boolean autoIceSpray, sprayRequiresKey;
        int range = 18, acquireAngle = 45, mainWeaponSlot = 1, immunityTicks = LividSprayRules.DEFAULT_IMMUNITY;
        void sanitize() {
            range = Math.clamp(range, 4, 40); acquireAngle = Math.clamp(acquireAngle, 10, 180);
            mainWeaponSlot = Math.clamp(mainWeaponSlot, 1, 9); immunityTicks = Math.clamp(immunityTicks, 200, 600);
        }
    }

    static String floor(String text) {
        var m = FLOOR.matcher(CombatText.strip(text));
        return m.find() ? m.group(1).toUpperCase(Locale.ROOT) : null;
    }

    static boolean lividFloor(String floor) {
        return "F5".equals(floor) || "M5".equals(floor);
    }

    static boolean minibossName(String text) {
        return MINI.matcher(CombatText.strip(text)).matches() || CombatText.mini(text) != null;
    }

    static boolean lividName(String text) {
        return LIVID.matcher(CombatText.strip(text)).find();
    }

    // Player-NPC names are a stronger identity signal than floating nametags.
    static int lividCloneColor(String name) {
        return switch (CombatText.strip(name).toLowerCase(Locale.ROOT)) {
            case "vendetta livid" -> 0xFFFFFF;
            case "crossed livid" -> 0xFF55FF;
            case "arcade livid" -> 0xFFFF55;
            case "smile livid" -> 0x55FF55;
            case "doctor livid" -> 0xAAAAAA;
            case "purple livid" -> 0xAA00AA;
            case "scream livid" -> 0x5555FF;
            case "frog livid" -> 0x00AA00;
            case "hockey livid" -> 0xFF5555;
            default -> -1;
        };
    }

    static int ceilingColor(String blockId) {
        if (!blockId.matches("minecraft:[a-z_]+_(wool|terracotta|stained_glass)")) return -1;
        String color = blockId.substring("minecraft:".length()).replaceFirst("_(wool|terracotta|stained_glass)$", "");
        return switch (color) {
            case "white" -> 0xFFFFFF;
            case "pink", "magenta" -> 0xFF55FF;
            case "red" -> 0xFF5555;
            case "gray", "light_gray" -> 0xAAAAAA;
            case "green" -> 0x00AA00;
            case "lime" -> 0x55FF55;
            case "blue" -> 0x5555FF;
            case "purple" -> 0xAA00AA;
            case "yellow" -> 0xFFFF55;
            default -> -1;
        };
    }

    static double angle(double yaw, double pitch, double targetYaw, double targetPitch) {
        double y1 = Math.toRadians(yaw), y2 = Math.toRadians(targetYaw);
        double p1 = Math.toRadians(pitch), p2 = Math.toRadians(targetPitch);
        return Math.toDegrees(Math.acos(Math.clamp(Math.sin(p1)*Math.sin(p2)
                + Math.cos(p1)*Math.cos(p2)*Math.cos(y1-y2), -1, 1)));
    }

    static double[] rotation(double dx, double dy, double dz) {
        return new double[]{Math.toDegrees(Math.atan2(dz, dx)) - 90,
                -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))};
    }
}
