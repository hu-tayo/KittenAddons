package dev.kittenaddons;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

final class RagWindowDamage {
    private static final long DURATION = 10_000;
    private static final String DECORATION = "[\\p{S}\\p{P}&&[^,.+\\-]]*";
    private static final Pattern VALUE = Pattern.compile(DECORATION + "([0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)"
            + "(\\.[0-9]+)?([kKmMbB])?" + DECORATION);

    record Result(double damage, int hits) {
        String message() {
            return "Rag window: " + (hits == 0 ? "no damage recorded" : format(damage) + " damage (" + hits + " hits)");
        }
    }

    private final Set<Integer> seen = new HashSet<>();
    private long end;
    private double damage;
    private int hits;

    Result start(long now) {
        Result previous = end == 0 ? null : finish();
        end = now + DURATION;
        return previous;
    }

    boolean active() { return end != 0; }

    Result expire(long now) { return active() && now >= end ? finish() : null; }

    void exclude(int id) { seen.add(id); }

    double observe(int id, String name) {
        if (!active() || !seen.add(id)) return 0;
        double value = parse(name);
        if (value > 0) {
            damage += value;
            hits++;
        }
        return value;
    }

    private Result finish() {
        Result result = new Result(damage, hits);
        clear();
        return result;
    }

    void clear() {
        end = 0;
        damage = 0;
        hits = 0;
        seen.clear();
    }

    static double parse(String raw) {
        var match = VALUE.matcher(RngMeterParser.strip(raw));
        if (!match.matches() || match.group(2) != null && match.group(3) == null) return 0;
        double number = Double.parseDouble(match.group(1).replace(",", "") + (match.group(2) == null ? "" : match.group(2)));
        if (match.group(3) != null) {
            number *= switch (Character.toLowerCase(match.group(3).charAt(0))) {
                case 'k' -> 1_000;
                case 'm' -> 1_000_000;
                default -> 1_000_000_000;
            };
        }
        return Double.isFinite(number) && number < Long.MAX_VALUE ? number : 0;
    }

    static String format(double damage) {
        if (damage >= 999_950_000) return String.format(Locale.ROOT, "%.1fB", damage / 1_000_000_000);
        if (damage >= 999_950) return String.format(Locale.ROOT, "%.1fM", damage / 1_000_000);
        if (damage >= 1_000) return String.format(Locale.ROOT, "%.1fk", damage / 1_000);
        return Long.toString(Math.round(damage));
    }
}
