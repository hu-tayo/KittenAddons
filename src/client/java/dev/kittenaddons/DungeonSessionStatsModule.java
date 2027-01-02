package dev.kittenaddons;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class DungeonSessionStatsModule {
    private static final DungeonSessionStats STATS = new DungeonSessionStats();

    private DungeonSessionStatsModule() {}

    static void record(String floor, RngMeterParser.RunScore score) {
        if (KittenAddonsClient.config.dungeonSessionStats) STATS.record(SkyBlockProfile.current(), floor, score);
    }

    static void show() {
        if (!KittenAddonsClient.config.dungeonSessionStats) return;
        var summary = STATS.summary(SkyBlockProfile.current());
        if (summary.isEmpty()) {
            print(NotificationSettings.Notice.SESSION_EMPTY, "No scored runs recorded on this profile. Enable RNG Tracker and finish a run.");
        } else {
            for (var floor : summary) print(NotificationSettings.Notice.SESSION_RESULT, floor.describe());
        }
    }

    static void clearProfile() {
        if (!KittenAddonsClient.config.dungeonSessionStats) return;
        STATS.clear(SkyBlockProfile.current());
        print(NotificationSettings.Notice.SESSION_CLEARED, "Cleared session stats for this profile.");
    }

    static void clear() { STATS.clear(); }

    private static void print(NotificationSettings.Notice notice, String message) {
        LocalNotifications.show(notice, message);
    }
}
