package dev.hyperionoverlay;

import java.util.OptionalInt;
import java.util.regex.Pattern;

final class ManaTextParser {
    private static final Pattern FORMATTING = Pattern.compile("\u00a7.");
    private static final Pattern COST = Pattern.compile("Mana Cost[^0-9]*([0-9][0-9,]*)");
    private static final Pattern AQUA_MANA = Pattern.compile("\u00a7[bB]\\s*([0-9][0-9,]*)\\s*/\\s*([0-9][0-9,]*)", Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern MANA = Pattern.compile(
            "(?<![0-9,])([0-9][0-9,]*)\\s*/\\s*([0-9][0-9,]*)\\s*\u270e",
            Pattern.UNICODE_CHARACTER_CLASS);

    record ManaMatch(boolean matched, int current, int maximum) {
        boolean valid() { return current >= 0 && maximum >= 0; }
    }

    private ManaTextParser() {}

    static String stripFormatting(String text) {
        return FORMATTING.matcher(text).replaceAll("");
    }

    static OptionalInt manaCost(String line) {
        var match = COST.matcher(stripFormatting(line));
        if (!match.find()) return OptionalInt.empty();
        try {
            int cost = Integer.parseInt(match.group(1).replace(",", ""));
            return cost > 0 ? OptionalInt.of(cost) : OptionalInt.empty();
        } catch (NumberFormatException ex) {
            return OptionalInt.empty();
        }
    }

    static ManaMatch mana(String rawText) {
        var match = AQUA_MANA.matcher(rawText);
        if (!match.find()) {
            match = MANA.matcher(stripFormatting(rawText));
            if (!match.find()) return new ManaMatch(false, -1, -1);
        }
        try {
            int current = Integer.parseInt(match.group(1).replace(",", ""));
            int maximum = Integer.parseInt(match.group(2).replace(",", ""));
            return new ManaMatch(true, current, maximum);
        } catch (NumberFormatException ex) {
            return new ManaMatch(true, -1, -1);
        }
    }
}
