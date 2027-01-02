package dev.kittenaddons;

import java.util.EnumMap;
import java.util.Map;

final class HudTextSettings {
    enum Element {
        COUNTER("Mob counter"), BREAKDOWN("Mob breakdown per entry"), CASTS("Casts"),
        RNG_TITLE("RNG title"), RNG_DETAILS("RNG details"), RAGNAROCK("Ragnarock"),
        MINIBOSS("Miniboss"), GYRO("Gyro"), COOLDOWNS("Cooldowns"), ORB("Power orb");
        final String label;
        Element(String label) { this.label = label; }
    }
    Map<Element,String> formats = new EnumMap<>(Element.class);
    boolean shadow = true;
    int counterColor = 0xFFFFFF, castsColor = 0x55FFFF, castsWarningColor = 0xFF5555,
            rngTitleColor = 0x55FFFF, rngDetailsColor = 0xFFFFFF, rngBarColor = 0x55FFFF,
            ragColor = 0xFFFFFF;
    String breakdownSeparator = " · ";
    boolean rngBar = true, orbUseTypeColor = true;
    String template(Element element) { return formats.getOrDefault(element, "{text}"); }
    String format(Element element, String text) {
        String format = template(element);
        return format.equals("{text}") ? text : format.replace("{text}", text);
    }
    void sanitize() {
        if (formats == null) formats = new EnumMap<>(Element.class);
        formats.entrySet().removeIf(e -> e.getKey() == null || e.getValue() == null);
        formats.replaceAll((k,v) -> NotificationSettings.bounded(v,"{text}"));
        breakdownSeparator = NotificationSettings.bounded(breakdownSeparator," · ");
        counterColor = rgb(counterColor); castsColor = rgb(castsColor); castsWarningColor = rgb(castsWarningColor);
        rngTitleColor = rgb(rngTitleColor); rngDetailsColor = rgb(rngDetailsColor); rngBarColor = rgb(rngBarColor); ragColor = rgb(ragColor);
    }
    private static int rgb(int v) { return Math.clamp(v,0,0xFFFFFF); }
}
