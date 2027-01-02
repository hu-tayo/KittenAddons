package dev.kittenaddons;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.*;

public final class KittenAddonsClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("kittenaddons");
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("kittenaddons/hyperion.json");
    public static OverlayConfig config = new OverlayConfig();
    public static boolean preview;
    private static boolean openSettings;
    private static boolean openHudEditor;
    static KeyMapping toggleKey, settingsKey, fovKey, aimLockKey;

    @Override
    public void onInitializeClient() {
        try {
            ConfigMigration.migrate(FabricLoader.getInstance().getConfigDir(), LOGGER::info);
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot migrate KittenAddons configuration", ex);
        }
        try {
            config = OverlayConfig.load(CONFIG_PATH);
        } catch (IOException ex) {
            LOGGER.warn("Cannot read KittenAddons settings; using defaults. Original file preserved.", ex);
        }
        RngMeterTracker.load();
        BloodRushTracker.initialize();
        RagnarockTracker.register();
        ClientReceiveMessageEvents.GAME.register(CombatTracker::receive);
        ClientReceiveMessageEvents.GAME.register(MenuAutoCloseTracker::receive);
        ClientReceiveMessageEvents.GAME_CANCELED.register(MenuAutoCloseTracker::receive);
        ClientReceiveMessageEvents.GAME.register(LividSprayTracker::receive);
        ClientReceiveMessageEvents.GAME_CANCELED.register(LividSprayTracker::receive);
        ClientReceiveMessageEvents.GAME.register(SpiritEspTracker::receive);
        ClientReceiveMessageEvents.GAME_CANCELED.register(SpiritEspTracker::receive);
        ClientReceiveMessageEvents.GAME_CANCELED.register(CombatTracker::receive);
        CatEarsLayer.register();
        ClientReceiveMessageEvents.GAME.register(RngMeterTracker::receive);
        ClientReceiveMessageEvents.GAME_CANCELED.register(RngMeterTracker::receiveCanceled);
        ClientReceiveMessageEvents.GAME.register(BloodRushTracker::receive);
        ClientReceiveMessageEvents.GAME_CANCELED.register(BloodRushTracker::receive);
        HypixelLocationListener.register();
        DungeonFloorNotesModule.register();
        var category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("kittenaddons", "controls"));
        settingsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.kittenaddons.settings",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, category));
        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.kittenaddons.toggle",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, category));
        fovKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.kittenaddons.toggle_fov",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, category));
        aimLockKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.kittenaddons.aim_lock",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, category));
        restoreLegacyKeyBindings();
        ClientTickEvents.START_CLIENT_TICK.register(AimLock::tick);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (fovKey.consumeClick()) {
                config.fovModuleEnabled = !config.fovModuleEnabled;
                saveConfig();
                tell(NotificationSettings.Notice.FOV, "Custom FOV " + (config.fovModuleEnabled ? "enabled" : "disabled"));
            }
            while (settingsKey.consumeClick()) if (mc.player != null) openSettings = true;
            while (toggleKey.consumeClick()) {
                config.enabled = !config.enabled;
                saveConfig();
                tell(NotificationSettings.Notice.RING, "Ring " + (config.enabled ? "enabled" : "disabled"));
            }
            if (openSettings && mc.player != null) {
                openSettings = false;
                mc.gui.setScreen(new KittenAddonsScreen());
            }
            if (openHudEditor && mc.player != null) {
                openHudEditor = false;
                mc.gui.setScreen(new HitCounterEditor(null));
            }
            HitPreview.tick(mc);
            CastsHud.tick(mc);
            RngMeterTracker.tick(mc);
            BloodRushTracker.tick(mc);
            RagnarockTracker.tick(mc);
            CombatTracker.tick(mc);
            SpiritEspTracker.tick(mc);
            MenuAutoCloseTracker.tick(mc);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> {
            preview = false;
            openSettings = false;
            openHudEditor = false;
            HitPreview.clear();
            CastsHud.clear();
            RngMeterTracker.clear();
            BloodRushTracker.clear();
            RagnarockTracker.clear();
            CombatTracker.clear();
            SpiritEspTracker.clear();
            MenuAutoCloseTracker.clear();
            AimLock.clear();
            LividSprayTracker.clear();
        });
        LevelExtractionEvents.END_EXTRACTION.register(OverlayRenderer::extract);
        LevelRenderEvents.COLLECT_SUBMITS.register(OverlayRenderer::render);
        LevelExtractionEvents.END_EXTRACTION.register(CombatRings::extract);
        LevelRenderEvents.COLLECT_SUBMITS.register(CombatRings::render);
        LevelExtractionEvents.END_EXTRACTION.register(CombatBoxes::extract);
        LevelRenderEvents.COLLECT_SUBMITS.register(CombatBoxes::render);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
                Identifier.fromNamespaceAndPath("kittenaddons", "combat"), CombatHud::extract);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
                Identifier.fromNamespaceAndPath("kittenaddons", "hit_counter"), HitCounterHud::extract);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
                Identifier.fromNamespaceAndPath("kittenaddons", "mob_breakdown"), MobBreakdownHud::extract);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
                Identifier.fromNamespaceAndPath("kittenaddons", "casts"), CastsHud::extract);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
                Identifier.fromNamespaceAndPath("kittenaddons", "rng_meter"), RngMeterHud::extract);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
                Identifier.fromNamespaceAndPath("kittenaddons", "blood_rush"), BloodRushHud::extract);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
                Identifier.fromNamespaceAndPath("kittenaddons", "ragnarock"), RagnarockHud::extract);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) -> {
            for (String name : new String[]{"kittenaddons", "ka", "hypeoverlay"}) dispatcher.register(
                literal(name).requires(FabricClientCommandSource::attended)
                    .executes(ctx -> { openSettings = true; return 1; })
                    .then(literal("hud").executes(ctx -> { openHudEditor = true; return 1; }))
                    .then(literal("loadout").requires(source -> config.dungeonLoadout.enabled)
                        .executes(ctx -> DungeonLoadoutModule.check())
                        .then(literal("save").executes(ctx -> DungeonLoadoutModule.save())))
                    .then(literal("rng").executes(ctx -> RngMeterTracker.printAll(""))
                        .then(literal("reset").then(argument("floor", StringArgumentType.word())
                            .executes(ctx -> RngMeterTracker.resetFloor(StringArgumentType.getString(ctx, "floor")))))
                        .then(literal("item").then(argument("name", StringArgumentType.greedyString())
                            .executes(ctx -> RngMeterTracker.printAll(StringArgumentType.getString(ctx, "name"))))))
                    .then(literal("toggle").executes(ctx -> {
                        config.enabled = !config.enabled;
                        saveConfig();
                        tell(NotificationSettings.Notice.RING, "Ring " + (config.enabled ? "enabled" : "disabled"));
                        return 1;
                    }))
                    .then(literal("preview").executes(ctx -> {
                        preview = !preview;
                        tell(NotificationSettings.Notice.PREVIEW, "Preview " + (preview ? "ON (ignores weapon/server filters)" : "OFF"));
                        return 1;
                    }))
                    .then(literal("radius").then(argument("blocks", DoubleArgumentType.doubleArg(6, 7))
                        .executes(ctx -> {
                            config.extraRadius = DoubleArgumentType.getDouble(ctx, "blocks") - 6;
                            saveConfig();
                            tell(NotificationSettings.Notice.RADIUS, String.format(Locale.ROOT, "Approximate radius: %.2f blocks", config.radius()));
                            return 1;
                        })))
                    .then(literal("readycolor").then(argument("hex", StringArgumentType.greedyString())
                        .executes(ctx -> setRingColor(StringArgumentType.getString(ctx, "hex"), true))))
                    .then(literal("notreadycolor").then(argument("hex", StringArgumentType.greedyString())
                        .executes(ctx -> setRingColor(StringArgumentType.getString(ctx, "hex"), false))))
                    .then(literal("readythreshold").then(argument("number", IntegerArgumentType.integer(0))
                        .executes(ctx -> {
                            config.readyThreshold = IntegerArgumentType.getInteger(ctx, "number");
                            saveConfig();
                            tell(NotificationSettings.Notice.THRESHOLD, "Ready threshold: " + config.readyThreshold);
                            return 1;
                        })))
                    .then(literal("status").executes(ctx -> {
                        tell(NotificationSettings.Notice.STATUS, String.format(Locale.ROOT, "%s | radius %.2f | Hypixel only: %s | preview: %s",
                                config.enabled ? "Enabled" : "Disabled", config.radius(), config.hypixelOnly, preview));
                        return 1;
                    })));
        });
    }

    private static void restoreLegacyKeyBindings() {
        Path options = FabricLoader.getInstance().getGameDir().resolve("options.txt");
        if (!java.nio.file.Files.exists(options)) return;
        try {
            var lines = java.nio.file.Files.readAllLines(options);
            for (String suffix : new String[]{"settings", "toggle"}) {
                String value = ConfigMigration.legacyBinding(lines, suffix);
                if (value != null) {
                    KeyMapping mapping = suffix.equals("settings") ? settingsKey : toggleKey;
                    mapping.setKey(InputConstants.getKey(value));
                    LOGGER.info("Migrated legacy {} key binding", suffix);
                }
            }
            KeyMapping.resetMapping();
        } catch (IOException | IllegalArgumentException ex) {
            LOGGER.warn("Cannot read legacy KittenAddons key bindings", ex);
        }
    }

    private static int setRingColor(String input, boolean ready) {
        try {
            int color = OverlayConfig.parseHexColor(input);
            if (ready) config.readyColor = color; else config.ringColor = color;
            saveConfig();
            tell(NotificationSettings.Notice.COLOUR, String.format(Locale.ROOT, "%s colour: #%06X", ready ? "Ready" : "Not ready", color));
            return 1;
        } catch (IllegalArgumentException ex) {
            tell(NotificationSettings.Notice.INVALID_COLOUR, "Invalid colour. Use exactly six hexadecimal digits, optionally preceded by #.");
            return 0;
        }
    }

    static boolean holdingRecognizedBlade(Minecraft mc) {
        return config.hyperionModuleEnabled && mc.player != null && mc.player.isAlive() && !mc.player.isSpectator()
                && (!config.hypixelOnly || (mc.getCurrentServer() != null
                    && ServerAddress.isHypixel(mc.getCurrentServer().ip)))
                && HyperionDetector.isHyperion(mc.player.getMainHandItem());
    }

    public static void saveConfig() {
        try { config.save(CONFIG_PATH); }
        catch (IOException ex) {
            LOGGER.error("Cannot save KittenAddons settings", ex);
            tell(NotificationSettings.Notice.SAVE_ERROR, "Settings work for this session but could not be saved; check latest.log.");
        }
    }

    private static void tell(NotificationSettings.Notice notice, String message) {
        LocalNotifications.show(notice, message);
    }
}
