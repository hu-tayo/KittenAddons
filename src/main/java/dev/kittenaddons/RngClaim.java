package dev.kittenaddons;

import java.util.ArrayList;
import java.util.List;

final class RngClaim {
    static boolean matches(String selected, String name) {
        return !selected.isBlank() && rewardName(selected).equalsIgnoreCase(rewardName(name));
    }

    private static String rewardName(String name) {
        return RngMeterParser.strip(name).replaceAll("[✪✦★☆➊➋➌➍➎]", "").replaceAll("\\h+", " ").strip();
    }

    List<String> fromChat(RngMeterData.Profile profile, String floor, String username, String text, RngMeterParser parser) {
        var match = parser.match("dropAnnouncement", RngMeterParser.strip(text));
        if (match == null || match.groupCount() < 2 || !username.equalsIgnoreCase(match.group(1)) || match.group(2) == null)
            return List.of();
        return claim(profile, floor, List.of(match.group(2)));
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
