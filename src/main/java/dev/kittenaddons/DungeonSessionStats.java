package dev.kittenaddons;

import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

final class DungeonSessionStats {
    record Summary(String floor, long runs, long sPlus, int low, int high, double average) {
        String describe() {
            return String.format(Locale.ROOT, "%s · %,d %s · %,d S+ (%.0f%%) · score %.1f avg (%d–%d)",
                    floor, runs, runs == 1 ? "run" : "runs", sPlus, 100.0 * sPlus / runs, average, low, high);
        }
    }

    private static final class Floor {
        final IntSummaryStatistics scores = new IntSummaryStatistics();
        long sPlus;

        Summary summary(String floor) {
            return new Summary(floor, scores.getCount(), sPlus, scores.getMin(), scores.getMax(), scores.getAverage());
        }
    }

    private final Map<String, Map<String, Floor>> profiles = new TreeMap<>();

    void record(String profile, String floor, RngMeterParser.RunScore score) {
        var totals = profiles.computeIfAbsent(profile, key -> new TreeMap<>()).computeIfAbsent(floor, key -> new Floor());
        totals.scores.accept(score.score());
        if (score.rank().equals("S+")) totals.sPlus++;
    }

    List<Summary> summary(String profile) {
        var floors = profiles.get(profile);
        if (floors == null) return List.of();
        return floors.entrySet().stream().map(entry -> entry.getValue().summary(entry.getKey())).toList();
    }

    void clear(String profile) { profiles.remove(profile); }

    void clear() { profiles.clear(); }
}
