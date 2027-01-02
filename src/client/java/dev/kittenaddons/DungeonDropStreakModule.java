package dev.kittenaddons;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class DungeonDropStreakModule {
    private DungeonDropStreakModule() {}

    static void record(String floor, RngMeterData.Meter meter) {
        var settings = KittenAddonsClient.config.dungeonDropStreaks;
        if (!settings.enabled || !meter.selected()) return;
        var streak = settings.record(SkyBlockProfile.current(), floor, meter.item, meter.dropSeen);
        if (streak == null) return;
        KittenAddonsClient.saveConfig();
        if (settings.afterRun) print(NotificationSettings.Notice.STREAK_RESULT, floor + " · " + streak.description());
    }

    static void drops(List<String> floors) {
        var settings = KittenAddonsClient.config.dungeonDropStreaks;
        if (!settings.enabled) return;
        var profile = RngMeterTracker.profile();
        for (String floor : floors) {
            settings.drop(SkyBlockProfile.current(), floor, profile.floors.get(floor).item);
        }
        KittenAddonsClient.saveConfig();
    }

    static void show() {
        var settings = KittenAddonsClient.config.dungeonDropStreaks;
        if (!settings.enabled) return;
        if (!RngMeterTracker.settings().enabled) {
            print(NotificationSettings.Notice.STREAK_DISABLED, "Enable the RNG Meter module to track runs and drops.");
            return;
        }
        var selected = RngMeterTracker.profile().floors.entrySet().stream()
                .filter(entry -> entry.getValue().selected()).sorted(java.util.Map.Entry.comparingByKey()).toList();
        if (selected.isEmpty()) {
            print(NotificationSettings.Notice.STREAK_EMPTY, "Open a Catacombs RNG Meter menu with a selected reward to start tracking.");
            return;
        }
        for (var entry : selected) {
            var streak = settings.get(SkyBlockProfile.current(), entry.getKey(), entry.getValue().item);
            print(NotificationSettings.Notice.STREAK_RESULT, entry.getKey() + " · " + streak.description());
        }
    }

    private static void print(NotificationSettings.Notice notice, String message) {
        LocalNotifications.show(notice, message);
    }
}
