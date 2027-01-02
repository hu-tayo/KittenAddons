package dev.kittenaddons;

final class RagnarockSettings {
    static final String CHAT_FORMAT = "Strength gained: %STRENGTH%";
    static final String PARTY_FORMAT = "Strength gained: %STRENGTH%";
    static final double DEFAULT_X = 0.02;
    static final double DEFAULT_Y = 0.35;

    boolean enabled = true;
    boolean partyChat = true;
    boolean hud;
    boolean debug;
    boolean windowDamage = true;
    boolean windowParty;
    double windowRadius = 30;
    String chatFormat = CHAT_FORMAT;
    String partyFormat = PARTY_FORMAT;
    double x = DEFAULT_X;
    double y = DEFAULT_Y;
    double scale = 1;

    void sanitize() {
        if (chatFormat == null || chatFormat.equals("[Ragnarock] Strength gained: %STRENGTH%")) chatFormat = CHAT_FORMAT;
        if (partyFormat == null) partyFormat = PARTY_FORMAT;
        windowRadius = Double.isFinite(windowRadius) ? Math.clamp(windowRadius, 10, 60) : 30;
        x = Double.isFinite(x) ? Math.clamp(x, 0, 1) : DEFAULT_X;
        y = Double.isFinite(y) ? Math.clamp(y, 0, 1) : DEFAULT_Y;
        scale = Double.isFinite(scale) ? Math.clamp(scale, 0.5, 3) : 1;
    }
}
