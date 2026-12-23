package dev.kittenaddons;

import java.util.Locale;

/** Shared profile identity for selecting the correct profile's persistent data. */
final class SkyBlockProfile {
    private static String current = "default";

    private SkyBlockProfile() {}

    static String current() { return current; }

    static void clear() { current = "default"; }

    static void receive(String text, RngMeterParser parser) {
        String id = parser.first("profile", text);
        if (id == null) return;
        id = id.replace("-", "").toLowerCase(Locale.ROOT);
        if (!id.matches("[a-f0-9]{32}")) return;
        current = id.substring(0, 8) + "-" + id.substring(8, 12) + "-" + id.substring(12, 16)
                + "-" + id.substring(16, 20) + "-" + id.substring(20);
    }
}
