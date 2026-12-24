package dev.kittenaddons;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

final class RngMeterParser {
    private static final Pattern COLORS = Pattern.compile("(?i)§[0-9a-fk-orx]");

    record MenuValue(String floor, String item, long current, long required, boolean exact) {
        MenuValue(String floor, String item, long current, long required) {
            this(floor, item, current, required, true);
        }

        static MenuValue preferred(MenuValue first, MenuValue second) {
            if (first.item().isEmpty() != second.item().isEmpty()) return first.item().isEmpty() ? second : first;
            return second.exact() ? second : first;
        }
    }
    record RunScore(int score, String rank, int gained) {}

    private final Map<String, Pattern> patterns;

    RngMeterParser(RngSettings settings) { patterns = settings.compiledPatterns(); }

    static String strip(String text) { return COLORS.matcher(text).replaceAll("").trim(); }

    MatchResult match(String key, String text) {
        var matcher = patterns.get(key).matcher(text);
        return matcher.find() ? matcher.toMatchResult() : null;
    }

    String first(String key, String text) {
        var match = match(key, text);
        return match != null && match.groupCount() >= 1 ? match.group(1) : null;
    }

    String floor(String text, String title) {
        String code = first("floorCode", text);
        if (code != null) return validFloor(code);
        var match = match("floorName", text);
        if (match == null || match.groupCount() < 2 || match.group(2) == null) return null;
        boolean master = match.group(1) != null || match("masterMode", title) != null || match("masterMode", text) != null;
        return numberedFloor(match.group(2), master);
    }

    private static String numberedFloor(String roman, boolean master) {
        String number = switch (roman.toUpperCase(Locale.ROOT)) {
            case "I" -> "1"; case "II" -> "2"; case "III" -> "3"; case "IV" -> "4";
            case "V" -> "5"; case "VI" -> "6"; case "VII" -> "7";
            default -> roman;
        };
        return validFloor((master ? "M" : "F") + number);
    }

    String enteredFloor(String text) {
        var match = match("enteredDungeon", text);
        if (match == null || match.groupCount() < 2 || match.group(2) == null) return null;
        return numberedFloor(match.group(2), match.group(1) != null);
    }

    String apiFloor(String mode, String map) {
        String text = mode + " " + map;
        String code = validFloor(first("apiFloor", text));
        return code != null ? code : floor(text, text);
    }

    RunScore runScore(String text) {
        var match = match("runScore", text);
        if (match == null || match.groupCount() < 1 || match.group(1) == null) return null;
        try {
            int score = Math.toIntExact(number(match.group(1)));
            if (score < 0) return null;
            // A custom legacy pattern with only a score capture implies full credit.
            String rank = match.groupCount() >= 2 && match.group(2) != null ? match.group(2).toUpperCase(Locale.ROOT) : "S+";
            int gained = switch (rank) {
                case "S+" -> score;
                case "S" -> (int) (score * 7L / 10);
                default -> 0;
            };
            return new RunScore(score, rank, gained);
        } catch (NumberFormatException | ArithmeticException ex) {
            return null;
        }
    }

    static String validFloor(String value) {
        if (value == null) return null;
        value = value.toUpperCase(Locale.ROOT);
        return value.matches("[FM][1-7]") ? value : null;
    }

    MenuValue menuValue(String title, String tooltip) {
        // Prefer the floor item name to floor references elsewhere in the tooltip.
        String name = tooltip.lines().findFirst().orElse("").trim();
        String titleFloor = floor(title, title);
        String floor = floor(name, title);
        if (floor == null) floor = titleFloor;
        if (floor == null) floor = floor(tooltip, title);
        if (floor == null) return null;
        boolean noSelection = match("noSelection", tooltip) != null;
        String item = first("selectedItem", tooltip);
        var progress = match("exactProgress", tooltip);
        boolean marker = match("selectedMarker", tooltip) != null;
        boolean perFloorItem = titleFloor != null && (progress != null || marker);
        if (perFloorItem) {
            // Every reward displays its own threshold. Only the selected reward supplies the goal.
            floor = titleFloor;
            item = marker ? name : "";
            noSelection = item.isEmpty();
        }
        if (progress == null) progress = match("progress", tooltip);
        if (noSelection && progress == null) {
            String stored = first("storedProgress", tooltip);
            try {
                return new MenuValue(floor, "", stored == null ? 0 : number(stored), 0);
            } catch (NumberFormatException | ArithmeticException ex) {
                return null;
            }
        }
        if ((!noSelection && (item == null || item.isBlank())) || progress == null || progress.groupCount() < 2
                || progress.group(1) == null || progress.group(2) == null) return null;
        try {
            long current = number(progress.group(1)), required = number(progress.group(2));
            if (perFloorItem && noSelection) required = 0;
            return current >= 0 && (required > 0 || noSelection)
                    ? new MenuValue(floor, noSelection ? "" : item.trim(), current, required,
                            !abbreviated(progress.group(2))) : null;
        } catch (NumberFormatException | ArithmeticException ex) {
            return null;
        }
    }

    private static boolean abbreviated(String value) {
        return value.toLowerCase(Locale.ROOT).endsWith("k") || value.toLowerCase(Locale.ROOT).endsWith("m");
    }

    static long number(String value) {
        value = value.replace(",", "").toLowerCase(Locale.ROOT);
        if (!abbreviated(value)) return Long.parseLong(value);
        long multiplier = value.endsWith("k") ? 1000 : 1_000_000;
        return new BigDecimal(value.substring(0, value.length() - 1)).multiply(BigDecimal.valueOf(multiplier)).longValueExact();
    }
}
