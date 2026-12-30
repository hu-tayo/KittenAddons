package dev.kittenaddons;

import java.util.Locale;
import java.util.regex.Pattern;

/** Parses server-visible labels; never substitutes vanilla HP for SkyBlock health. */
final class CombatText {
    private static final Pattern MINI = Pattern.compile("(?i)\\b(Shadow Assassin|Lost Adventurer|Angry Archaeologist|Frozen Adventurer|King Midas|Superior Adventurer)\\b");
    private static final String NUMBER = "([0-9][0-9,]*(?:\\.[0-9]+)?[kmbt]?)";
    private static final Pattern HP = Pattern.compile("(?i)" + NUMBER + "(?:\\s*/\\s*" + NUMBER + ")?\\s*❤");
    private static final Pattern ORB = Pattern.compile("(?i)\\b(Plasmaflux|Overflux|Mana\\s*Flux|Radiant)\\b");
    private static final Pattern TIMER = Pattern.compile("(?i)(?:(\\d+)\\s*m(?:in)?\\s*)?(\\d+(?:\\.\\d+)?)\\s*s(?:ec)?\\b");
    private static final Pattern MINUTES = Pattern.compile("(?i)\\b(\\d+)\\s*m(?:in)?\\b");
    private static final Pattern COOLDOWN = Pattern.compile("(?i)Cooldown:\\s*(\\d+(?:\\.\\d+)?)\\s*(s|m)\\b");
    record Mini(String name, String hp, double current, double maximum) {}
    record Orb(String name, int strength, double seconds, int color) {}
    static String strip(String text) { return text.replaceAll("§.", "").trim(); }
    static Mini mini(String text) {
        text = strip(text);
        var name = MINI.matcher(text);
        if (!name.find()) return null;
        var hp = HP.matcher(text.substring(name.end()));
        if (!hp.find()) return null;
        double current = amount(hp.group(1)), max = hp.group(2) == null ? -1 : amount(hp.group(2));
        if (!(current > 0) || !Double.isFinite(current)) return null;
        return new Mini(name.group(1), hp.group(1) + (hp.group(2) == null ? "" : "/" + hp.group(2)) + " HP", current, max);
    }
    static double amount(String text) {
        String s = text.replace(",", "").toLowerCase(Locale.ROOT);
        double mult = switch (s.charAt(s.length() - 1)) {
            case 'k' -> 1e3; case 'm' -> 1e6; case 'b' -> 1e9; case 't' -> 1e12; default -> 1;
        };
        return Double.parseDouble(mult == 1 ? s : s.substring(0, s.length() - 1)) * mult;
    }
    static Orb orb(String text) {
        text = strip(text);
        var name = ORB.matcher(text);
        if (!name.find()) return null;
        String tail = text.substring(name.end());
        var timer = TIMER.matcher(tail);
        double seconds;
        // A timer must be present: a named held item or static label is not an active orb.
        if (timer.find()) seconds = (timer.group(1) == null ? 0 : 60 * Double.parseDouble(timer.group(1))) + Double.parseDouble(timer.group(2));
        else {
            var minutes = MINUTES.matcher(tail);
            if (!minutes.find()) return null;
            seconds = 60 * Double.parseDouble(minutes.group(1));
        }
        if (!(seconds > 0) || seconds > 180) return null;
        return switch (name.group(1).toLowerCase(Locale.ROOT).replace(" ", "")) {
            case "plasmaflux" -> new Orb("Plasmaflux", 4, seconds, 0xC084FC);
            case "overflux" -> new Orb("Overflux", 3, seconds, 0xFF5555);
            case "manaflux" -> new Orb("Mana Flux", 2, seconds, 0x55FFFF);
            default -> new Orb("Radiant", 1, seconds, 0x55FF55);
        };
    }
    static double cooldown(String line) {
        var m = COOLDOWN.matcher(strip(line));
        return m.find() ? Double.parseDouble(m.group(1)) * (m.group(2).equalsIgnoreCase("m") ? 60 : 1) : 0;
    }
}
