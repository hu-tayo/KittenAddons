package dev.hyperionoverlay;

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

public final class HyperionOverlayClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("hyperion_overlay");
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("hyperion-overlay.json");
    public static OverlayConfig config = new OverlayConfig();
    public static boolean preview;
    private static boolean openSettings;

    @Override
    public void onInitializeClient() {
        try {
            config = OverlayConfig.load(CONFIG_PATH);
        } catch (IOException ex) {
            LOGGER.warn("Cannot read Hyperion Overlay settings; using defaults. Original file preserved.", ex);
        }
        RngMeterTracker.load();
        ClientReceiveMessageEvents.GAME.register(RngMeterTracker::receive);
        ClientReceiveMessageEvents.GAME_CANCELED.register(RngMeterTracker::receiveCanceled);
        HypixelLocationListener.register();
        var category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("hyperion_overlay", "controls"));
        var settingsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hyperion_overlay.settings",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, category));
        var toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hyperion_overlay.toggle",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, category));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (settingsKey.consumeClick()) if (mc.player != null) openSettings = true;
            while (toggleKey.consumeClick()) {
                config.enabled = !config.enabled;
                saveConfig();
                tell("Ring " + (config.enabled ? "enabled" : "disabled"));
            }
            if (openSettings && mc.player != null) {
                openSettings = false;
                mc.gui.setScreen(new OverlaySettingsScreen());
            }
            HitPreview.tick(mc);
            CastsHud.tick(mc);
            RngMeterTracker.tick(mc);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> {
            preview = false;
            openSettings = false;
            HitPreview.clear();
            CastsHud.clear();
            RngMeterTracker.clear();
        });
        LevelExtractionEvents.END_EXTRACTION.register(OverlayRenderer::extract);
        LevelRenderEvents.COLLECT_SUBMITS.register(OverlayRenderer::render);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
                Identifier.fromNamespaceAndPath("hyperion_overlay", "hit_counter"), HitCounterHud::extract);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
                Identifier.fromNamespaceAndPath("hyperion_overlay", "mob_breakdown"), MobBreakdownHud::extract);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
                Identifier.fromNamespaceAndPath("hyperion_overlay", "casts"), CastsHud::extract);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
                Identifier.fromNamespaceAndPath("hyperion_overlay", "rng_meter"), RngMeterHud::extract);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) -> dispatcher.register(
                literal("hypeoverlay").requires(FabricClientCommandSource::attended)
                    .executes(ctx -> { openSettings = true; return 1; })
                    .then(literal("rng").executes(ctx -> RngMeterTracker.printAll(""))
                        .then(argument("item", StringArgumentType.greedyString())
                            .executes(ctx -> RngMeterTracker.printAll(StringArgumentType.getString(ctx, "item")))))
                    .then(literal("toggle").executes(ctx -> {
                        config.enabled = !config.enabled;
                        saveConfig();
                        tell("Ring " + (config.enabled ? "enabled" : "disabled"));
                        return 1;
                    }))
                    .then(literal("preview").executes(ctx -> {
                        preview = !preview;
                        tell("Preview " + (preview ? "ON (ignores weapon/server filters)" : "OFF"));
                        return 1;
                    }))
                    .then(literal("radius").then(argument("blocks", DoubleArgumentType.doubleArg(6, 7))
                        .executes(ctx -> {
                            config.extraRadius = DoubleArgumentType.getDouble(ctx, "blocks") - 6;
                            saveConfig();
                            tell(String.format(Locale.ROOT, "Approximate radius: %.2f blocks", config.radius()));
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
                            tell("Ready threshold: " + config.readyThreshold);
                            return 1;
                        })))
                    .then(literal("status").executes(ctx -> {
                        tell(String.format(Locale.ROOT, "%s | radius %.2f | Hypixel only: %s | preview: %s",
                                config.enabled ? "Enabled" : "Disabled", config.radius(), config.hypixelOnly, preview));
                        return 1;
                    }))));
    }

    private static int setRingColor(String input, boolean ready) {
        try {
            int color = OverlayConfig.parseHexColor(input);
            if (ready) config.readyColor = color; else config.ringColor = color;
            saveConfig();
            tell(String.format(Locale.ROOT, "%s colour: #%06X", ready ? "Ready" : "Not ready", color));
            return 1;
        } catch (IllegalArgumentException ex) {
            tell("Invalid colour. Use exactly six hexadecimal digits, optionally preceded by #.");
            return 0;
        }
    }

    static boolean holdingRecognizedBlade(Minecraft mc) {
        return mc.player != null && mc.player.isAlive() && !mc.player.isSpectator()
                && (!config.hypixelOnly || (mc.getCurrentServer() != null
                    && ServerAddress.isHypixel(mc.getCurrentServer().ip)))
                && HyperionDetector.isHyperion(mc.player.getMainHandItem());
    }

    public static void saveConfig() {
        try { config.save(CONFIG_PATH); }
        catch (IOException ex) {
            LOGGER.error("Cannot save Hyperion Overlay settings", ex);
            tell("Settings work for this session but could not be saved; check latest.log.");
        }
    }

    private static void tell(String message) {
        var player = Minecraft.getInstance().player;
        if (player != null) player.sendSystemMessage(Component.literal("[Hyperion Overlay] " + message));
    }
}
