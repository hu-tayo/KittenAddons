package dev.kittenaddons;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public final class OverlayConfig {
    NotificationSettings notifications = new NotificationSettings();
    HudTextSettings hudText = new HudTextSettings();
    DungeonFloorNotes dungeonFloorNotes = new DungeonFloorNotes();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public boolean hyperionModuleEnabled = true;
    public boolean fovModuleEnabled = false;
    public boolean visualQolModuleEnabled = true;
    public boolean clickOutsideToClose = false;
    public boolean autoCloseLoadout = false;
    public boolean autoCloseWardrobe = false;
    public boolean clickOutsideDebug = false;
    public enum ClickOutsideButton { LEFT, RIGHT, BOTH }
    public ClickOutsideButton clickOutsideButton = ClickOutsideButton.LEFT;
    public boolean clickOutsideHypixelAndChestsOnly = false;
    public List<String> clickOutsideExclusions = new ArrayList<>(List.of("Leap"));
    public int customFov = 130;
    public boolean ignoreDynamicFov = false;
    public int dynamicFovStrength = 100;
    public int accentColor = 0x55EEFF;
    public boolean enabled = true;
    public double extraRadius = 0.3;
    public double opacity = 0.8;
    public double ringWidth = 0.12;
    public boolean hypixelOnly = true;
    public boolean ignoreInvisibleMobs = true;
    public boolean groundToBlocks = true;
    boolean dungeonSessionStats;
    public boolean hitOutlines = true;
    public boolean hitCounter = true;
    public boolean readyRingColor = true;
    public int readyThreshold = 3;
    public int readyColor = 0x55FF55;
    public int ringColor = 0x55EEFF;
    public boolean mobBreakdown = true;
    public int breakdownCowColor = 0x55FFFF;
    public int breakdownSheepColor = 0xFFFF55;
    public int breakdownChickenColor = 0xFF5555;
    public int breakdownBatColor = 0x55FF55;
    public int breakdownWolfColor = 0xFFAA00;
    public int breakdownRabbitColor = 0xFF55FF;
    public int breakdownOtherColor = 0xFFFFFF;
    public int breakdownSeparatorColor = 0xAAAAAA;
    public double breakdownX = 0.54;
    public double breakdownY = 0.525;
    public double breakdownScale = 1.0;
    public boolean castsDisplay = true;
    public int castsWarningThreshold = 2;
    public double castsX = 0.54;
    public double castsY = 0.54;
    public double castsScale = 1.0;
    public boolean mobFilter = true;
    public List<String> allowedMobTypes = new ArrayList<>(List.of(
            "minecraft:bat", "minecraft:rabbit", "minecraft:cow",
            "minecraft:chicken", "minecraft:wolf", "minecraft:sheep"));
    public enum OutlineStyle { OUTLINE, FILLED, FILLED_OUTLINE }
    public OutlineStyle outlineStyle = OutlineStyle.FILLED_OUTLINE;
    public double outlineThickness = 0.04;
    public double fillOpacity = 0.30;
    public int hitOutlineColor = 0xFFAA00;
    public double counterX = 0.54;
    public double counterY = 0.5;
    public double counterScale = 1.0;
    DungeonLoadout dungeonLoadout = new DungeonLoadout();
    public RngSettings rng = new RngSettings();
    BloodRushSettings bloodRush = new BloodRushSettings();
    RagnarockSettings ragnarock = new RagnarockSettings();
    CatEarsSettings catEars = new CatEarsSettings();
    DungeonDropStreaks dungeonDropStreaks = new DungeonDropStreaks();

    AimLockRules.Settings aimLock = new AimLockRules.Settings();
    CombatSettings.Mini miniboss = new CombatSettings.Mini();
    CombatSettings.Gyro gyro = new CombatSettings.Gyro();
    CombatSettings.Cooldowns cooldowns = new CombatSettings.Cooldowns();
    CombatSettings.Orb powerOrb = new CombatSettings.Orb();
    SpiritAnimals.Settings spiritEsp = new SpiritAnimals.Settings();

    public int ringColorForCount(int count) {
        return readyRingColor && hitCounter && count >= 0 && count >= readyThreshold ? readyColor : ringColor;
    }

    public static int parseHexColor(String value) {
        if (!value.matches("#?[0-9a-fA-F]{6}")) throw new IllegalArgumentException("Expected six hexadecimal digits");
        return Integer.parseInt(value.startsWith("#") ? value.substring(1) : value, 16);
    }

    public static int clampFov(int value) { return Math.clamp(value, 30, 170); }

    public double radius() { return 6.0 + extraRadius; }

    public void sanitize() {
        var defaults = new OverlayConfig();
        if (notifications == null) notifications = defaults.notifications;
        if (hudText == null) hudText = defaults.hudText;
        notifications.sanitize(); hudText.sanitize();
        if (dungeonFloorNotes == null) dungeonFloorNotes = defaults.dungeonFloorNotes;
        dungeonFloorNotes.sanitize();
        if (clickOutsideButton == null) clickOutsideButton = ClickOutsideButton.LEFT;
        if (clickOutsideExclusions == null) clickOutsideExclusions = defaults.clickOutsideExclusions;
        clickOutsideExclusions.removeIf(value -> value == null);
        customFov = clampFov(customFov);
        if (dungeonLoadout == null) dungeonLoadout = defaults.dungeonLoadout;
        dungeonLoadout.sanitize();
        dynamicFovStrength = Math.clamp(dynamicFovStrength, 0, 100);
        if (rng == null) rng = defaults.rng;
        rng.sanitize();
        if (bloodRush == null) bloodRush = defaults.bloodRush;
        bloodRush.sanitize();
        if (ragnarock == null) ragnarock = defaults.ragnarock;
        ragnarock.sanitize();
        if (aimLock == null) aimLock = defaults.aimLock;
        aimLock.sanitize();
        if (miniboss == null) miniboss = defaults.miniboss;
        if (gyro == null) gyro = defaults.gyro;
        if (cooldowns == null) cooldowns = defaults.cooldowns;
        if (powerOrb == null) powerOrb = defaults.powerOrb;
        miniboss.sanitize(); gyro.sanitize(); cooldowns.sanitize(); powerOrb.sanitize();
        if (spiritEsp == null) spiritEsp = defaults.spiritEsp;
        spiritEsp.sanitize();
        if (catEars == null) catEars = defaults.catEars;
        catEars.sanitize();
        if (dungeonDropStreaks == null) dungeonDropStreaks = defaults.dungeonDropStreaks;
        dungeonDropStreaks.sanitize();
        accentColor = Math.clamp(accentColor, 0, 0xFFFFFF);
        if (allowedMobTypes == null) allowedMobTypes = defaults.allowedMobTypes;
        allowedMobTypes.removeIf(type -> type == null);
        extraRadius = clamp(extraRadius, 0, 1, 0.3);
        opacity = clamp(opacity, 0, 1, 0.8);
        ringWidth = clamp(ringWidth, 0.02, 0.2, 0.12);
        readyThreshold = Math.max(0, readyThreshold);
        readyColor = Math.clamp(readyColor, 0, 0xFFFFFF);
        ringColor = Math.clamp(ringColor, 0, 0xFFFFFF);
        if (outlineStyle == null) outlineStyle = OutlineStyle.FILLED_OUTLINE;
        outlineThickness = clamp(outlineThickness, 0.01, 0.20, 0.04);
        fillOpacity = clamp(fillOpacity, 0, 1, 0.30);
        hitOutlineColor = Math.clamp(hitOutlineColor, 0, 0xFFFFFF);
        breakdownCowColor = Math.clamp(breakdownCowColor, 0, 0xFFFFFF);
        breakdownSheepColor = Math.clamp(breakdownSheepColor, 0, 0xFFFFFF);
        breakdownChickenColor = Math.clamp(breakdownChickenColor, 0, 0xFFFFFF);
        breakdownBatColor = Math.clamp(breakdownBatColor, 0, 0xFFFFFF);
        breakdownWolfColor = Math.clamp(breakdownWolfColor, 0, 0xFFFFFF);
        breakdownRabbitColor = Math.clamp(breakdownRabbitColor, 0, 0xFFFFFF);
        breakdownOtherColor = Math.clamp(breakdownOtherColor, 0, 0xFFFFFF);
        breakdownSeparatorColor = Math.clamp(breakdownSeparatorColor, 0, 0xFFFFFF);
        castsWarningThreshold = Math.max(0, castsWarningThreshold);
        castsX = clamp(castsX, 0, 1, 0.54);
        castsY = clamp(castsY, 0, 1, 0.54);
        castsScale = clamp(castsScale, 0.5, 3, 1.0);
        breakdownX = clamp(breakdownX, 0, 1, 0.54);
        breakdownY = clamp(breakdownY, 0, 1, 0.525);
        breakdownScale = clamp(breakdownScale, 0.5, 3, 1.0);
        counterX = clamp(counterX, 0, 1, 0.54);
        counterY = clamp(counterY, 0, 1, 0.5);
        counterScale = clamp(counterScale, 0.5, 3, 1.0);
    }

    private static double clamp(double value, double min, double max, double fallback) {
        return Double.isFinite(value) ? Math.clamp(value, min, max) : fallback;
    }

    public static OverlayConfig load(Path path) throws IOException {
        if (!Files.exists(path)) return new OverlayConfig();
        try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            OverlayConfig config = GSON.fromJson(reader, OverlayConfig.class);
            if (config == null) throw new IOException("Configuration must be a JSON object");
            config.sanitize();
            return config;
        } catch (com.google.gson.JsonParseException | IllegalStateException ex) {
            throw new IOException("Invalid overlay configuration", ex);
        }
    }

    public void save(Path path) throws IOException {
        sanitize();
        Files.createDirectories(path.toAbsolutePath().getParent());
        Path temp = Files.createTempFile(path.toAbsolutePath().getParent(), "hyperion-overlay-", ".tmp");
        try {
            Files.writeString(temp, GSON.toJson(this) + System.lineSeparator(), StandardCharsets.UTF_8);
            try {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
