package dev.kittenaddons;

import java.util.LinkedHashMap;
import java.util.Map;

/** Local chat only. Templates never affect server/party commands. */
final class NotificationSettings {
    static final String DEFAULT_PREFIX = "&d&lka &7» ";
    static final int MAX_LENGTH = 1024;
    private static final java.util.regex.Pattern TOKENS = java.util.regex.Pattern.compile("\\{([a-z]+)\\}");
    enum Notice {
        FOV("FOV toggle"), RING("Ring toggle"), PREVIEW("Preview toggle"),
        RADIUS("Radius changed"), THRESHOLD("Ready threshold"), STATUS("Status"),
        COLOUR("Ring colour changed"), INVALID_COLOUR("Invalid colour"), SAVE_ERROR("Save failure"),
        STREAK_RESULT("Drop streak result"), STREAK_DISABLED("Drop streak tracking disabled"),
        STREAK_EMPTY("No tracked streaks"), FLOOR_NOTE("Floor reminder"),
        LOADOUT_EMPTY("Loadout empty"), LOADOUT_SAVED("Loadout saved"),
        LOADOUT_MISSING("No loadout reference"), LOADOUT_MATCH("Loadout matches"),
        LOADOUT_DIFFERENCE("Loadout difference"), SESSION_EMPTY("No session runs"),
        SESSION_RESULT("Session stats"), SESSION_CLEARED("Session cleared"),
        RNG_INVALID("Invalid RNG floor"), RNG_RESET("RNG reset"), RNG_NOT_FOUND("RNG not found"),
        RNG_NO_DROP("RNG no selected drop"),
        RAG_WINDOW("Rag window damage", "Rag window: {damage} damage ({hits} hits)"),
        RAG_NO_HITS("Rag window no hits", "Rag window: no damage recorded");
        final String label, fallback;
        Notice(String label) { this(label, "{message}"); }
        Notice(String label, String fallback) { this.label = label; this.fallback = fallback; }
    }
    String prefix = DEFAULT_PREFIX;
    int bodyColor = 0xFFFFFF;
    Map<Notice,String> templates = new LinkedHashMap<>();
    String template(Notice notice) { return templates.getOrDefault(notice, notice.fallback); }
    void sanitize() {
        prefix = bounded(prefix, DEFAULT_PREFIX);
        bodyColor = Math.clamp(bodyColor, 0, 0xFFFFFF);
        if (templates == null) templates = new LinkedHashMap<>();
        templates.entrySet().removeIf(e -> e.getKey() == null || e.getValue() == null);
        templates.replaceAll((k,v) -> bounded(v,k.fallback));
    }
    static String bounded(String value, String fallback) {
        if (value == null) return fallback;
        return value.length() <= MAX_LENGTH ? value : value.substring(0, MAX_LENGTH);
    }
    static String expand(String template, Map<String,String> values) {
        // Replace tokens once; embedded tokens in incoming player/item text are not expanded.
        var matcher = TOKENS.matcher(template);
        return matcher.replaceAll(m -> java.util.regex.Matcher.quoteReplacement(values.getOrDefault(m.group(1), m.group())));
    }
    String render(Notice notice, String message) {
        return expand(template(notice), Map.of("message", message));
    }
    String rag(double damage, int hits) {
        var result = new RagWindowDamage.Result(damage, hits);
        return expand(template(hits == 0 ? Notice.RAG_NO_HITS : Notice.RAG_WINDOW),
                Map.of("message",result.message(),"damage", RagWindowDamage.format(damage), "hits", Integer.toString(hits)));
    }
}
