package dev.kittenaddons;

import java.util.LinkedHashMap;
import java.util.Map;

final class DungeonDropStreaks {
    record Streak(String item, long runs, boolean observedDrop) {
        String description() {
            return RngMeterData.format(runs) + (runs == 1 ? " tracked run" : " tracked runs")
                    + (observedDrop ? " since " + item : " toward " + item + " (no drop observed)");
        }
    }

    boolean enabled;
    boolean afterRun = true;
    Map<String, Map<String, Streak>> profiles = new LinkedHashMap<>();

    Streak get(String profile, String floor, String item) {
        var floors = profiles.get(profile);
        var streak = floors == null ? null : floors.get(floor);
        return streak != null && streak.item().equalsIgnoreCase(item) ? streak : new Streak(item, 0, false);
    }

    Streak record(String profile, String floor, String item, boolean sameRunAsDrop) {
        if (sameRunAsDrop) return null;
        var previous = get(profile, floor, item);
        long runs = previous.runs() + (previous.runs() == Long.MAX_VALUE ? 0 : 1);
        return put(profile, floor, new Streak(item, runs, previous.observedDrop()));
    }

    void drop(String profile, String floor, String item) {
        put(profile, floor, new Streak(item, 0, true));
    }

    private Streak put(String profile, String floor, Streak streak) {
        profiles.computeIfAbsent(profile, ignored -> new LinkedHashMap<>()).put(floor, streak);
        return streak;
    }

    void sanitize() {
        if (profiles == null) profiles = new LinkedHashMap<>();
        profiles.values().removeIf(floors -> floors == null);
        for (var floors : profiles.values()) {
            floors.entrySet().removeIf(entry -> RngMeterParser.validFloor(entry.getKey()) == null
                    || entry.getValue() == null || entry.getValue().item() == null
                    || entry.getValue().item().isBlank() || entry.getValue().runs() < 0);
        }
    }
}
