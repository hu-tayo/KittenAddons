package dev.kittenaddons;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class Modules {
    private final List<Module> modules = new ArrayList<>();
    private Module building;
    private String section;

    static List<Module> create() {
        var catalog = new Modules();
        catalog.registerModules();
        return List.copyOf(catalog.modules);
    }

    static List<Module.Setting> appearance() {
        var catalog = new Modules();
        catalog.section("Appearance");
        return List.of(catalog.colour("Accent colour", "Choose the KittenAddons interface accent.",
                        () -> KittenAddonsClient.config.accentColor, v -> KittenAddonsClient.config.accentColor = v),
                catalog.keybind("Settings key", () -> KittenAddonsClient.settingsKey));
    }

    private void module(String name, String description, String category, BooleanSupplier enabled, Consumer<Boolean> setEnabled) {
        building = new Module(name, description, category, enabled, setEnabled);
        modules.add(building);
    }

    private void section(String name) { section = name; }
    private void add(Module.Setting setting) { building.settings.add(setting); }
    private void pair(Module.Setting first, Module.Setting second) { add(first); add(second); }

    private Module.Info info(String name, String description) { return new Module.Info(section, name, description); }

    private void registerModules() {
        var c = KittenAddonsClient.config;
        module("Visual QoL", "Container interface improvements", "General", () -> c.visualQolModuleEnabled, v -> c.visualQolModuleEnabled = v);
        section("Click outside to close");
        add(toggle("Click Outside to Close", "Close containers by clicking outside their background.", () -> c.clickOutsideToClose, v -> c.clickOutsideToClose = v));
        add(action("Mouse button", "Choose which mouse buttons close the container.",
                () -> "Mouse button: " + c.clickOutsideButton, screen -> {
                    var values = OverlayConfig.ClickOutsideButton.values();
                    c.clickOutsideButton = values[(c.clickOutsideButton.ordinal() + 1) % values.length];
                }));
        add(toggle("Only in Hypixel menus and chests", "Limit closing to chests and Hypixel container menus.",
                () -> c.clickOutsideHypixelAndChestsOnly, v -> c.clickOutsideHypixelAndChestsOnly = v));
        add(text("Exclude list", "Comma-separated title fragments; matching titles stay open.",
                () -> String.join(", ", c.clickOutsideExclusions),
                v -> c.clickOutsideExclusions = new ArrayList<>(java.util.Arrays.asList(v.split(",", -1))), 1024));
        add(toggle("Click outside debug logging", "Log container titles and exclusion status to latest.log.",
                () -> c.clickOutsideDebug, v -> c.clickOutsideDebug = v));
        module("FOV Changer", "Customize the world field of view", "General", () -> c.fovModuleEnabled, v -> c.fovModuleEnabled = v);
        section("Field of view");
        add(slider("Custom FOV", "Set the world field of view from 30 to 170 degrees.", 30, 170, 0, "", () -> c.customFov, v -> c.customFov = OverlayConfig.clampFov((int) v)));
        add(toggle("Ignore dynamic FOV", "Keep the field of view fixed during speed and bow changes.", () -> c.ignoreDynamicFov, v -> c.ignoreDynamicFov = v));
        add(slider("Dynamic FOV strength", "Set the strength of speed and bow FOV changes when dynamic FOV is enabled.", 0, 100, 0, "%", () -> c.dynamicFovStrength, v -> c.dynamicFovStrength = (int) v));
        add(keybind("Toggle custom FOV key", () -> KittenAddonsClient.fovKey));
        floorNotesOptions(c.dungeonFloorNotes);
        module("Hyperion Overlay", "Wither Impact range and mob hit preview", "Dungeons", () -> c.hyperionModuleEnabled, v -> {
            c.hyperionModuleEnabled = v;
            if (!v) { HitPreview.clear(); CastsHud.clear(); }
        });
        section("Ring"); ringOptions();
        section("Hit preview"); hitOptions();
        section("Casts"); castsOptions();
        section("Colours"); colourOptions();
        section("HUD"); hudOptions();
        module("Dungeon Loadout Check", "Compare equipped items with your saved dungeon loadout", "Dungeons",
                () -> c.dungeonLoadout.enabled, v -> c.dungeonLoadout.enabled = v);
        section("Reference");
        add(action("Save current loadout", "Replace the reference for this profile with your occupied hotbar and armor slots.",
                screen -> { if (DungeonLoadoutModule.save() > 0) screen.onClose(); }));
        add(action("Check current loadout", "Compare the current items in your saved slots and report differences in local chat.",
                screen -> { if (c.dungeonLoadout.enabled) { DungeonLoadoutModule.check(); screen.onClose(); } }));
        module("RNG Tracker", "Dungeon RNG meter progress and alerts", "Dungeons", () -> c.rng.enabled, v -> {
            c.rng.enabled = v;
            if (!v) RngMeterTracker.disable();
            else RngMeterTracker.syncProfile();
        });
        section("Tracker"); rngOptions();
        section("HUD");
        add(action("Edit RNG HUD", "Drag and resize the mob counter, breakdown, casts display and RNG meter.",
                screen -> Minecraft.getInstance().gui.setScreen(new HitCounterEditor(screen))));
        section("Patterns");
        c.rng.patterns.forEach((name, value) -> add(text(name, "Regular expression matching stripped Hypixel text.",
                () -> c.rng.patterns.get(name), v -> { c.rng.patterns.put(name, v); RngMeterTracker.invalidatePatterns(); }, 8192)));
        var blood = c.bloodRush;
        module("Blood Rush Counter", "Rooms left before the blood door opens", "Dungeons", () -> blood.enabled, v -> {
            blood.enabled = v;
            if (!v) BloodRushTracker.clear();
        });
        section("HUD");
        add(number("Wither door offset", "Adjust the initial wither door count for each run.", -3, 3,
                () -> blood.witherOffset, v -> blood.witherOffset = v, true));
        String templateTip = "Use %LEFT%, %WITHER%, %BLOOD% and & colour codes.";
        add(text("Main text format", templateTip, () -> blood.mainFormat, v -> blood.mainFormat = v, 1024));
        add(text("Breakdown line format", templateTip, () -> blood.breakdownFormat, v -> blood.breakdownFormat = v, 1024));
        add(toggle("Show breakdown line", "Display the wither and blood door counts.", () -> blood.showBreakdown, v -> blood.showBreakdown = v));
        add(toggle("Hide after blood opens", "Hide the counter three seconds after the blood door opens.",
                () -> blood.hideAfterBlood, v -> blood.hideAfterBlood = v));
        add(toggle("Verbose debug", "Log block histograms around dungeon gaps.",
                () -> blood.verboseDebug, v -> blood.verboseDebug = v));
        pair(colour("Text colour", "Default colour of the main line.", () -> blood.textColor, v -> blood.textColor = v),
                colour("Accent colour", "Default colour of the breakdown and scan progress.", () -> blood.accentColor, v -> blood.accentColor = v));
        add(action("Edit Blood Rush HUD", "Move and resize the Blood Rush Counter.",
                screen -> Minecraft.getInstance().gui.setScreen(new HitCounterEditor(screen))));
        module("Dungeon Session Stats", "Compare scores and S+ rates by floor for this client session", "Dungeons",
                () -> c.dungeonSessionStats, v -> {
                    c.dungeonSessionStats = v;
                    if (!v) DungeonSessionStatsModule.clear();
                });
        section("Session");
        add(action("Show session stats", "Print scored run totals and score ranges in chat. Requires RNG Tracker.",
                screen -> { if (c.dungeonSessionStats) { DungeonSessionStatsModule.show(); screen.onClose(); } }));
        add(action("Clear session stats", "Clear the current profile's session totals.",
                screen -> { if (c.dungeonSessionStats) { DungeonSessionStatsModule.clearProfile(); screen.onClose(); } }));
        var rag = c.ragnarock;
        module("Ragnarock", "Track the Ragnarock weapon’s Strength buff", "Dungeons", () -> rag.enabled, v -> {
            rag.enabled = v;
            if (!v) RagnarockTracker.clear();
        });
        section("Messages");
        add(text("Local chat format", "Use %STRENGTH% and & colour codes.", () -> rag.chatFormat, v -> rag.chatFormat = v, 1024));
        add(toggle("Party chat", "Announce the Strength gain with /pc, at most once every 20 seconds.", () -> rag.partyChat, v -> rag.partyChat = v));
        add(text("Party chat format", "Use %STRENGTH%. Enter the message without /pc.", () -> rag.partyFormat, v -> rag.partyFormat = v, 256));
        section("Window damage");
        add(toggle("Show Rag window damage", "Report nearby damage during the ten-second buff in local chat.",
                () -> rag.windowDamage, v -> rag.windowDamage = v));
        add(toggle("Announce Rag window to party", "Also announce the window result in party chat.",
                () -> rag.windowParty, v -> rag.windowParty = v));
        add(slider("Detection radius", "Maximum distance to nearby damage numbers.", 10, 60, 0, " blocks",
                () -> rag.windowRadius, v -> rag.windowRadius = v));
        section("HUD");
        add(toggle("Buff timer", "Show the remaining duration of the Strength buff.", () -> rag.hud, v -> rag.hud = v));
        add(action("Edit HUD", "Move and resize the Ragnarock timer.",
                screen -> Minecraft.getInstance().gui.setScreen(new HitCounterEditor(screen))));
        section("Detection");
        add(toggle("Debug logging", "Log incoming chat and action bars for six seconds after each Ragnarock right-click.",
                () -> rag.debug, v -> rag.debug = v));
        catEarsOptions(c.catEars);
        var streaks = c.dungeonDropStreaks;
        module("Dungeon Drop Streaks", "Count tracked runs between selected RNG drops by floor", "Dungeons",
                () -> streaks.enabled, v -> streaks.enabled = v);
        section("Tracking");
        add(toggle("Show after each run", "Report the streak in local chat. Requires the RNG Meter module.",
                () -> streaks.afterRun, v -> streaks.afterRun = v));
        add(action("Show tracked streaks", "Print streaks for selected rewards on this profile in local chat.",
                screen -> { DungeonDropStreakModule.show(); if (streaks.enabled) screen.onClose(); }));
    }

    private void catEarsOptions(CatEarsSettings ears) {
        module("Cat Ears", "Display client-side cat ears on player models", "Cosmetics", () -> ears.enabled, v -> ears.enabled = v);
        section("Visibility");
        add(action("Show ears on", "Cycle through yourself, listed players, and everyone including NPCs.",
                () -> "Show ears on: " + ears.mode.label, screen -> ears.mode = ears.mode.next()));
        add(toggle("Also humanoid mobs", "Include compatible humanoids when Show ears on is set to Everyone.",
                () -> ears.humanoids, v -> ears.humanoids = v));
        add(toggle("Hide on invisible entities", "Hide ears when the entity is invisible.", () -> ears.hideInvisible, v -> ears.hideInvisible = v));
        add(slider("Max render distance", "Hide ears on entities farther away.", 8, 64, 0, " blocks", () -> ears.distance, v -> ears.distance = v));
        section("Appearance");
        add(new Module.Colour(info("Ear colour", "Select an outer ear colour or enter a hex value."),
                () -> ears.colour, v -> ears.colour = v, CatEarsSettings.PRESETS));
        add(new Module.Colour(info("Inner ear colour", "Select an inner ear colour or enter a hex value."),
                () -> ears.innerColour, v -> ears.innerColour = v, CatEarsSettings.PRESETS));
        add(slider("Size scale", "Scale the ears.", 0.5, 2, 2, "×", () -> ears.scale, v -> ears.scale = v));
        add(slider("Height offset", "Raise or lower the ears relative to the top of the head.", -0.3, 0.3, 2, " blocks",
                () -> ears.heightOffset, v -> ears.heightOffset = v));
    }

    private void floorNotesOptions(DungeonFloorNotes notes) {
        module("Dungeon Floor Notes", "Print your own reminder when entering a Catacombs floor", "Dungeons", () -> notes.enabled, v -> {
            notes.enabled = v;
            if (!v) DungeonFloorNotesModule.clear();
        });
        for (String prefix : List.of("F", "M")) {
            section(prefix.equals("F") ? "Normal floors" : "Master Mode floors");
            for (int i = 1; i <= 7; i++) {
                String floor = prefix + i;
                add(text(floor + " reminder", "Print this note in local chat when entering " + floor + ".",
                        () -> notes.notes.getOrDefault(floor, ""), value -> notes.notes.put(floor, value), DungeonFloorNotes.MAX_LENGTH));
            }
        }
    }

    private void ringOptions() {
        var c = KittenAddonsClient.config;
        pair(toggle("Ring", "Display the approximate Wither Impact range ring.", () -> c.enabled, v -> c.enabled = v),
                toggle("Hypixel only", "Restrict the overlay to Hypixel servers.", () -> c.hypixelOnly, v -> c.hypixelOnly = v));
        add(slider("Radius offset", "Add 0–1 blocks to the base 6-block radius.", 0, 1, 2, "", () -> c.extraRadius, v -> c.extraRadius = v));
        add(slider("Opacity", "Set the ring opacity from transparent to fully opaque.", 0, 100, 0, "%", () -> c.opacity * 100, v -> c.opacity = v / 100));
        add(slider("Line width", "Set the thickness of the range ring in blocks.", 0.02, 0.20, 2, "", () -> c.ringWidth, v -> c.ringWidth = v));
        add(toggle("Ground to blocks", "Scan downward for the first solid block surface.", () -> c.groundToBlocks, v -> c.groundToBlocks = v));
        add(toggle("Preview with any held item", "Preview the overlay without the weapon or server restrictions.", () -> KittenAddonsClient.preview, v -> KittenAddonsClient.preview = v));
        add(keybind("Toggle ring key", () -> KittenAddonsClient.toggleKey));
    }

    private void hitOptions() {
        var c = KittenAddonsClient.config;
        pair(toggle("Mob outlines", "Outline mobs within the approximate hit range.", () -> c.hitOutlines, v -> c.hitOutlines = v),
                toggle("Mob counter", "Show the number of mobs within hit range.", () -> c.hitCounter, v -> c.hitCounter = v));
        pair(toggle("Mob filter", "Only count and outline the configured mob types.", () -> c.mobFilter, v -> c.mobFilter = v),
                toggle("Mob breakdown", "Show hit counts by mob type.", () -> c.mobBreakdown, v -> c.mobBreakdown = v));
        add(toggle("Ignore invisible mobs", "Exclude invisible mobs such as dungeon door bats.", () -> c.ignoreInvisibleMobs, v -> c.ignoreInvisibleMobs = v));
        add(action("Outline style", "Choose edges, filled faces, or both.",
                () -> "Outline style: " + styleLabel(c.outlineStyle), screen -> {
                    var styles = OverlayConfig.OutlineStyle.values();
                    c.outlineStyle = styles[(c.outlineStyle.ordinal() + 1) % styles.length];
                }));
        add(slider("Outline thickness", "Set the box edge thickness in blocks.", 0.01, 0.20, 2, "", () -> c.outlineThickness, v -> c.outlineThickness = v));
        add(slider("Fill opacity", "Set the opacity of the box faces.", 0, 100, 0, "%", () -> c.fillOpacity * 100, v -> c.fillOpacity = v / 100));
        add(colour("Outline colour", "Colour of the hit preview mob outlines.", () -> c.hitOutlineColor, v -> c.hitOutlineColor = v));
    }

    private static String styleLabel(OverlayConfig.OutlineStyle style) {
        return switch (style) {
            case OUTLINE -> "Outline";
            case FILLED -> "Filled";
            case FILLED_OUTLINE -> "Filled outline";
        };
    }

    private void castsOptions() {
        var c = KittenAddonsClient.config;
        add(toggle("Casts display", "Show the estimated remaining casts using mana and item lore.", () -> c.castsDisplay, v -> c.castsDisplay = v));
        add(threshold("Red warning threshold", "Display the casts counter in red at or below this count.", () -> c.castsWarningThreshold, v -> c.castsWarningThreshold = v));
    }

    private void colourOptions() {
        var c = KittenAddonsClient.config;
        pair(colour("Ring ready", "Ring colour when the mob count reaches the ready threshold.", () -> c.readyColor, v -> c.readyColor = v),
                colour("Ring not ready", "Default ring colour when the ready threshold is not met.", () -> c.ringColor, v -> c.ringColor = v));
        add(toggle("Count-based colour", "Switch the ring colour based on the mob counter.", () -> c.readyRingColor, v -> c.readyRingColor = v));
        add(threshold("Ready at mob count", "Minimum number of mobs required for the ready ring colour.", () -> c.readyThreshold, v -> c.readyThreshold = v));
        pair(breakdown("Cow", () -> c.breakdownCowColor, v -> c.breakdownCowColor = v),
                breakdown("Sheep", () -> c.breakdownSheepColor, v -> c.breakdownSheepColor = v));
        pair(breakdown("Chicken", () -> c.breakdownChickenColor, v -> c.breakdownChickenColor = v),
                breakdown("Bat", () -> c.breakdownBatColor, v -> c.breakdownBatColor = v));
        pair(breakdown("Wolf", () -> c.breakdownWolfColor, v -> c.breakdownWolfColor = v),
                breakdown("Rabbit", () -> c.breakdownRabbitColor, v -> c.breakdownRabbitColor = v));
        pair(breakdown("Other", () -> c.breakdownOtherColor, v -> c.breakdownOtherColor = v),
                breakdown("Separator", () -> c.breakdownSeparatorColor, v -> c.breakdownSeparatorColor = v));
    }

    private void hudOptions() {
        add(action("Edit HUD", "Drag and resize the mob counter, breakdown, casts display and RNG meter.",
                screen -> Minecraft.getInstance().gui.setScreen(new HitCounterEditor(screen))));
        add(action("Reset positions & scale", "Restore all HUD elements to their default positions and scales.",
                screen -> HitCounterEditor.resetPositions()));
    }

    private void rngOptions() {
        var rng = KittenAddonsClient.config.rng;
        add(toggle("RNG HUD", "Show the selected RNG drop, progress bar and estimated runs.", () -> rng.hud, v -> rng.hud = v));
        pair(toggle("Only in dungeons", "When off, show the last dungeon floor played.", () -> rng.dungeonOnly, v -> rng.dungeonOnly = v),
                toggle("Run chat message", "Display a local RNG summary when the dungeon ends.", () -> rng.chat, v -> rng.chat = v));
        pair(toggle("Full-meter sound", "Play a sound when a run ends with a full RNG meter.", () -> rng.fullSound, v -> rng.fullSound = v),
                toggle("RNG debug logging", "Log RNG menu tooltips and Hypixel system chat to latest.log.", () -> rng.debug, v -> rng.debug = v));
        add(number("Default score per run", "Score to use until you have completed runs on this floor.",
                1, Integer.MAX_VALUE, () -> rng.defaultScore, v -> rng.defaultScore = v, false));
        section("Messages");
        rngTemplate("Normal message", () -> rng.normalMessage, v -> rng.normalMessage = v, RngSettings.NORMAL_MESSAGE, false);
        rngTemplate("Full message", () -> rng.fullMessage, v -> rng.fullMessage = v, RngSettings.FULL_MESSAGE, true);
        rngTemplate("Claim message", () -> rng.claimMessage, v -> rng.claimMessage = v, RngSettings.CLAIM_MESSAGE, false);
        section("Drop alerts");
        pair(toggle("Drop title", "Show a title when the selected drop appears.", () -> rng.dropTitle, v -> rng.dropTitle = v),
                toggle("Drop sound", "Play a level-up sound when the selected drop appears.", () -> rng.dropSound, v -> rng.dropSound = v));
        add(number("Title duration (seconds)", "Set the title duration from 1 to 60 seconds.", 1, 60,
                () -> rng.dropTitleSeconds, v -> rng.dropTitleSeconds = v, false));
        titleTemplate("Title format", () -> rng.dropTitleText, value -> rng.dropTitleText = value);
        titleTemplate("Subtitle format", () -> rng.dropSubtitleText, value -> rng.dropSubtitleText = value);
        add(action("Test title", "Preview using the current floor's selected item.", screen -> RngMeterTracker.previewDropTitle()));
        add(action("Reset RNG data for this profile",
                "Delete saved RNG progress and score history for the active SkyBlock profile.", Modules::confirmRngReset));
    }

    private Module.Toggle toggle(String label, String tip, BooleanSupplier get, Consumer<Boolean> set) {
        return new Module.Toggle(info(label, tip), get, set);
    }

    private Module.Slider slider(String label, String tip, double min, double max, int decimals, String suffix,
                                 DoubleSupplier get, DoubleConsumer set) {
        return new Module.Slider(info(label, tip), min, max, decimals, suffix, get, set);
    }

    private Module.Number number(String label, String tip, int min, int max, IntSupplier get, IntConsumer set, boolean steps) {
        return new Module.Number(info(label, tip), min, max, get, set, steps);
    }

    private Module.Number threshold(String label, String tip, IntSupplier get, IntConsumer set) {
        return number(label, tip, 0, Integer.MAX_VALUE, get, set, true);
    }

    private Module.Colour colour(String label, String tip, IntSupplier get, IntConsumer set) {
        return new Module.Colour(info(label, tip), get, set);
    }

    private Module.Colour breakdown(String label, IntSupplier get, IntConsumer set) {
        return colour(label, "Colour of the " + label.toLowerCase(Locale.ROOT) + " text in the mob breakdown.", get, set);
    }

    private Module.Text text(String label, String tip, Supplier<String> get, Consumer<String> set, int limit) {
        return new Module.Text(info(label, tip), get, set, limit);
    }

    private void titleTemplate(String label, Supplier<String> get, Consumer<String> set) {
        add(text(label, "Use %ITEM% and %FLOOR% placeholders and & colour codes.", get, set, 1024));
    }

    private void rngTemplate(String label, Supplier<String> get, Consumer<String> set, String defaultValue, boolean full) {
        add(new Module.Template(info(label, "Placeholders: {floor}, {item}, {current}, {required}, {percent}, {gained}, {runs}. Use & colour codes. Empty disables this message."),
                get, set, defaultValue, () -> RngMeterTracker.preview(get.get(), full)));
    }

    private Module.Keybind keybind(String label, Supplier<KeyMapping> get) {
        return new Module.Keybind(info(label, "Click and press a key. Escape cancels; Backspace unbinds."), get);
    }

    private Module.Action action(String label, String tip, Consumer<Screen> run) {
        return action(label, tip, () -> label, run);
    }

    private Module.Action action(String label, String tip, Supplier<String> buttonLabel, Consumer<Screen> run) {
        return new Module.Action(info(label, tip), buttonLabel, run);
    }

    private static void confirmRngReset(Screen parent) {
        String profile = RngMeterTracker.profileId();
        var mc = Minecraft.getInstance();
        mc.gui.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) RngMeterTracker.resetProfile(profile);
            mc.gui.setScreen(parent);
        }, Component.literal("Reset RNG data for this profile?"), Component.literal("Delete all saved RNG meter data for " + profile + "?")));
    }
}
