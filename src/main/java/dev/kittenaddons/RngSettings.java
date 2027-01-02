package dev.kittenaddons;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class RngSettings {
    public static final String NORMAL_MESSAGE = "{floor} RNG meter: {current}/{required} ({percent}%) · +{gained} this run · ~{runs} runs to {item}";
    public static final String FULL_MESSAGE = "RNG meter full! {item} on {floor}";
    public static final String CLAIM_MESSAGE = "Got {item} on {floor}! Meter reset to 0.";
    public boolean enabled = true;
    public boolean hud = true;
    public boolean dungeonOnly = true;
    public boolean chat = true;
    public boolean fullSound = true;
    public boolean debug = true;
    public int defaultScore = 300;
    public double x = 0.02;
    public double y = 0.35;
    public double scale = 1;
    public String normalMessage = NORMAL_MESSAGE;
    public String fullMessage = FULL_MESSAGE;
    public String claimMessage = CLAIM_MESSAGE;
    public boolean dropTitle = true;
    public boolean dropSound = true;
    public String dropTitleText = "&6%ITEM%";
    public String dropSubtitleText = "&eRNG drop! %FLOOR% meter reset";
    public int dropTitleSeconds = 3;

    // Capture groups are used by RngMeterParser. All patterns match stripped text.
    public Map<String, String> patterns = defaultPatterns();

    static Map<String, String> defaultPatterns() {
        var result = new LinkedHashMap<String, String>();
        result.put("menuTitle", "(?i)RNG Meter");
        result.put("rewardChest", "(?i)\\b(?:wood|gold|diamond|emerald|obsidian|bedrock) chest\\b");
        result.put("claimButton", "(?i)\\b(?:open|claim|unlock)\\b.*\\b(?:chest|reward)\\b");
        result.put("dropAnnouncement", "(?im)^\\h*(?:\\[[^\\]\\r\\n]+\\]\\h+)?([a-z0-9_]{1,16})\\h+just found an?\\h+([^\\r\\n]+)!\\h*$");
        result.put("profile", "(?i)\\bProfile ID:\\s*([a-f0-9]{8}-?[a-f0-9]{4}-?[a-f0-9]{4}-?[a-f0-9]{4}-?[a-f0-9]{12})\\b");
        result.put("dungeonFloor", "(?i)\\(([FM][1-7])\\)");
        result.put("enteredDungeon", "(?i)\\bentered\\s+(?:(MM|Master Mode)\\s+)?The Catacombs,\\s*Floor\\s+(VII|VI|IV|V|III|II|I)\\b");
        result.put("summaryFloor", "(?i)\\bThe Catacombs\\s*-\\s*([FM][1-7])\\b");
        result.put("apiDungeon", "(?i)^(?:dungeon|catacombs|master(?:_mode)?_catacombs)(?:$|[_ -].*)");
        result.put("apiDungeonHub", "(?i)\\bdungeon[_ -]hub\\b");
        result.put("apiFloor", "(?i)(?:^|[^a-z0-9])([FM][1-7])(?:$|[^a-z0-9])");
        result.put("floorCode", "(?i)\\b([FM][1-7])\\b");
        result.put("floorName", "(?i)(Master(?: Mode)?\\b[^\\n]*?)?\\bFloor\\s+(VII|VI|IV|V|III|II|I|[1-7])\\b");
        result.put("masterMode", "(?i)\\bMaster(?: Mode)?\\b");
        result.put("selectedItem", "(?im)^\\h*(?:Selected(?: RNG)? (?:Item|Drop|Reward|Loot)|RNG Meter (?:Item|Drop|Reward)|Selected)(?:\\h*:\\h*(?:\\R\\h*)?|\\h*\\R\\h*)([^\\r\\n]+)$");
        result.put("selectedMarker", "(?m)^\\h*SELECTED\\h*$");
        result.put("noSelection", "(?im)\\b(?:you don['’]t have an RNG drop\\s+selected|no (?:RNG (?:Meter )?)?(?:item|drop|reward) selected|no selected (?:item|drop|reward)|(?:item|drop|reward) not selected|(?:Selected(?: RNG)? (?:Item|Drop|Reward|Loot)|Selected)\\s*:\\s*(?:None|Nothing|Not selected|No (?:item|drop|reward) selected)\\b)");
        result.put("progress", "(?i)\\bProgress\\b[^\\r\\n]*?(?:\\R\\h*)?([\\d,]+(?:\\.\\d+)?[km]?)\\h*/\\h*([\\d,]+(?:\\.\\d+)?[km]?)\\b");
        result.put("exactProgress", "(?im)^\\h*Dungeon Score:\\h*([\\d,]+)\\h*/\\h*([\\d,]+)\\b");
        result.put("storedProgress", "(?im)^\\h*(?:Stored\\h+)?Dungeon Score:\\h*([\\d,]+)\\h*$");
        result.put("runScore", "(?im)^\\h*(?:Team Score|Dungeon Score|Final Score|Score)\\h*:\\h*([\\d,]+)\\h*\\(([SABCDF][+-]?)\\)");
        result.put("elapsed", "(?i)Time Elapsed:\\s*(?:(\\d+)m\\s*)?(\\d+)s");
        return result;
    }

    void sanitize() {
        defaultScore = Math.max(1, defaultScore);
        x = Double.isFinite(x) ? Math.clamp(x, 0, 1) : 0.02;
        y = Double.isFinite(y) ? Math.clamp(y, 0, 1) : 0.35;
        scale = Double.isFinite(scale) ? Math.clamp(scale, 0.5, 3) : 1;
        if (normalMessage == null || normalMessage.equals("&b[RNG] &f{floor} RNG meter: {current}/{required} ({percent}%) · +{gained} this run · ~{runs} runs to {item}")) normalMessage = NORMAL_MESSAGE;
        if (fullMessage == null || fullMessage.equals("&6&lRNG meter full! &e{item} on {floor}")) fullMessage = FULL_MESSAGE;
        if (claimMessage == null || claimMessage.equals("[RNG] Got {item} on {floor}! Meter reset to 0.")) claimMessage = CLAIM_MESSAGE;
        if (dropTitleText == null) dropTitleText = "&6%ITEM%";
        if (dropSubtitleText == null) dropSubtitleText = "&eRNG drop! %FLOOR% meter reset";
        dropTitleSeconds = Math.clamp(dropTitleSeconds, 1, 60);
        if (patterns == null) patterns = defaultPatterns();
        // Upgrade only the shipped 1.3.0 patterns; keep user-edited expressions.
        var old = Map.of(
                "dungeonFloor", "(?i)Catacombs[^\\n]*?\\b([FM][1-7])\\b",
                "selectedItem", "(?im)^\\s*(?:Selected(?: RNG)? (?:Item|Drop|Reward|Loot)|RNG Meter (?:Item|Drop|Reward)|Selected)\\s*:\\s*(?:\\R\\s*)?([^\\r\\n]+)",
                "noSelection", "(?im)\\b(?:no (?:RNG (?:Meter )?)?(?:item|drop|reward) selected|no selected (?:item|drop|reward)|(?:item|drop|reward) not selected|(?:Selected(?: RNG)? (?:Item|Drop|Reward|Loot)|Selected)\\s*:\\s*(?:None|Nothing|Not selected|No (?:item|drop|reward) selected)\\b)",
                "progress", "(?i)\\bProgress\\b[^\\r\\n]*?(?:\\R\\s*)?([\\d,]+)\\s*/\\s*([\\d,]+)",
                "runScore", "(?im)^\\s*(?:Team Score|Dungeon Score|Final Score|Score)\\s*:\\s*([\\d,]+)\\b");
        defaultPatterns().forEach((key, value) -> {
            if (patterns.get(key) == null || patterns.get(key).equals(old.get(key))) patterns.put(key, value);
        });
    }

    Map<String, Pattern> compiledPatterns() {
        var compiled = new LinkedHashMap<String, Pattern>();
        defaultPatterns().forEach((key, fallback) -> {
            try {
                compiled.put(key, Pattern.compile(patterns.getOrDefault(key, fallback)));
            } catch (PatternSyntaxException ex) {
                compiled.put(key, Pattern.compile(fallback));
            }
        });
        return compiled;
    }
}
