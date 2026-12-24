package dev.kittenaddons;

final class BloodRushSettings {
    static final String MAIN_FORMAT = "Rooms left: %LEFT%";
    static final String BREAKDOWN_FORMAT = "%WITHER% wither · %BLOOD% blood";

    boolean enabled = true;
    boolean showBreakdown = true;
    boolean hideAfterBlood = true;
    boolean verboseDebug;
    int witherOffset = -1;
    String mainFormat = MAIN_FORMAT;
    String breakdownFormat = BREAKDOWN_FORMAT;
    int textColor = 0xFFFFFF;
    int accentColor = 0xFF5555;
    double x = 0.02;
    double y = 0.25;
    double scale = 1;

    void sanitize() {
        if (mainFormat == null) mainFormat = MAIN_FORMAT;
        if (breakdownFormat == null) breakdownFormat = BREAKDOWN_FORMAT;
        witherOffset = Math.clamp(witherOffset, -3, 3);
        textColor = Math.clamp(textColor, 0, 0xFFFFFF);
        accentColor = Math.clamp(accentColor, 0, 0xFFFFFF);
        x = Double.isFinite(x) ? Math.clamp(x, 0, 1) : 0.02;
        y = Double.isFinite(y) ? Math.clamp(y, 0, 1) : 0.25;
        scale = Double.isFinite(scale) ? Math.clamp(scale, 0.5, 3) : 1;
    }
}
