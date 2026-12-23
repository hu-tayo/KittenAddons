package dev.hyperionoverlay;

import java.util.ArrayList;
import java.util.List;

final class RngClaim {
    static boolean matches(String selected, String name) {
        return !selected.isBlank() && RngMeterParser.strip(selected).equalsIgnoreCase(RngMeterParser.strip(name));
    }

    List<String> claim(RngMeterData.Profile profile, String floor, List<String> names) {
        var matched = new ArrayList<String>();
        for (var entry : profile.floors.entrySet()) {
            if (floor != null && !floor.equals(entry.getKey())) continue;
            var meter = entry.getValue();
            if (!meter.dropSeen && meter.selected() && names.stream().anyMatch(name -> matches(meter.item, name))) {
                meter.current = 0;
                meter.dropSeen = true;
                matched.add(entry.getKey());
            }
        }
        return matched;
    }

    static String titleText(String template, String item, String floor) {
        return template.replace("%ITEM%", item).replace("%FLOOR%", floor);
    }
}
