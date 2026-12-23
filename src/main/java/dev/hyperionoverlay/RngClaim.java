package dev.hyperionoverlay;

import java.util.ArrayList;
import java.util.List;

final class RngClaim {
    private boolean claimed;

    static boolean matches(String selected, String name) {
        return !selected.isBlank() && RngMeterParser.strip(selected).equalsIgnoreCase(RngMeterParser.strip(name));
    }

    List<String> claim(RngMeterData.Profile profile, String floor, List<String> names) {
        var matched = new ArrayList<String>();
        if (claimed) return matched;
        for (var entry : profile.floors.entrySet()) {
            if (floor != null && !floor.equals(entry.getKey())) continue;
            var meter = entry.getValue();
            if (meter.selected() && names.stream().anyMatch(name -> matches(meter.item, name))) {
                meter.current = 0;
                matched.add(entry.getKey());
            }
        }
        claimed = true;
        return matched;
    }
}
