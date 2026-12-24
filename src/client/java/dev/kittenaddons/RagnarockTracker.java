package dev.kittenaddons;

import java.util.Locale;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RagnarockTracker {
    private static final Logger LOGGER = LoggerFactory.getLogger("kittenaddons");
    private static final long BUFF = 10_000;
    private static final Ragnarock.CastState CHANNEL = new Ragnarock.CastState();
    private static final Ragnarock.PartyRateLimit PARTY_RATE = new Ragnarock.PartyRateLimit();
    private record Cast(LocalPlayer player, int slot, String lore, Long strength) {}
    private record Completion(Cast cast, long time) {}

    private static Cast cast;
    private static Completion pending;
    private static long debugStarted = -Ragnarock.CastState.WINDOW - 1;
    private static long buffUntil;
    private static long buffStrength;
    private static long nextCast;
    private static float health;

    private RagnarockTracker() {}

    static RagnarockSettings settings() { return KittenAddonsClient.config.ragnarock; }

    static void register() {
        ClientReceiveMessageEvents.GAME.register(RagnarockTracker::receiveGame);
        ClientReceiveMessageEvents.GAME_CANCELED.register(RagnarockTracker::receiveGame);
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, type, time) -> logChat(message, "chat"));
        ClientReceiveMessageEvents.CHAT_CANCELED.register((message, signed, sender, type, time) -> logChat(message, "chat"));
    }

    private static boolean onHypixel(Minecraft mc) {
        return settings().enabled && mc.getCurrentServer() != null && ServerAddress.isHypixel(mc.getCurrentServer().ip);
    }

    private static boolean isRagnarock(ItemStack stack) {
        if (stack.isEmpty()) return false;
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null) {
            var tag = data.copyTag();
            String id = tag.getStringOr("id", "");
            if (id.isEmpty()) id = tag.getCompoundOrEmpty("ExtraAttributes").getStringOr("id", "");
            if (!id.isEmpty()) return id.equals("RAGNAROCK_AXE");
        }
        return RngMeterParser.strip(stack.getHoverName().getString()).toLowerCase(Locale.ROOT).contains("ragnarock");
    }

    public static void use(Minecraft mc) {
        if (!onHypixel(mc) || mc.player == null || !mc.player.isAlive() || mc.player.isSpectator()
                || mc.player.isHandsBusy() || mc.gameMode.isDestroying()) return;
        if (cast != null) cancel("another right-click");
        var stack = mc.player.getMainHandItem();
        if (!isRagnarock(stack)) return;
        long now = Util.getMillis();
        if (settings().debug) {
            debugStarted = now;
            LOGGER.info("[RagDebug] Ragnarock right-click");
        }

        String loreLine = null;
        Long gained = null;
        var lore = stack.get(DataComponents.LORE);
        if (lore != null) {
            for (Component line : lore.lines()) {
                String raw = line.getString();
                var strength = Ragnarock.strength(raw);
                if (strength == null) continue;
                loreLine = raw;
                try {
                    gained = Ragnarock.gained(strength);
                } catch (ArithmeticException ex) {
                    LOGGER.warn("[Ragnarock] Strength is out of range: {}", raw);
                }
                break;
            }
        }
        cast = new Cast(mc.player, mc.player.getInventory().getSelectedSlot(), loreLine, gained);
        CHANNEL.rightClick(now);
        health = mc.player.getHealth();
    }

    private static boolean debugging(long now) {
        return settings().enabled && settings().debug && now - debugStarted <= Ragnarock.CastState.WINDOW;
    }

    private static void logChat(Component message, String source) {
        long now = Util.getMillis();
        if (debugging(now)) LOGGER.info("[RagDebug] +{}ms {}: {}", now - debugStarted, source, message.getString());
    }

    private static void receiveGame(Component message, boolean overlay) {
        if (overlay) {
            actionBar(message);
        } else if (onHypixel(Minecraft.getInstance())) {
            logChat(message, "system chat");
            if (cast != null && Ragnarock.rejected(message.getString())) cancel("server rejected the cast");
        }
    }

    public static void actionBar(Component message) {
        var mc = Minecraft.getInstance();
        if (!onHypixel(mc)) return;
        logChat(message, "action bar");
        if (!checkChannel(mc)) return;
        long now = Util.getMillis();
        String line = message.getString();
        if (Ragnarock.rejected(line, true)) {
            cancel("server rejected the cast");
        } else if (CHANNEL.actionBar(line, now)) {
            pending = new Completion(cast, now);
            cast = null;
            RagnarockWindowTracker.start(mc, now);
        } else if (!CHANNEL.active()) {
            cancel("action bar interrupted the channel");
        }
    }

    public static void damage(int entityId) {
        if (settings().enabled && cast != null && cast.player().getId() == entityId) cancel("player took damage");
    }

    public static void health(float current) {
        if (!settings().enabled || cast == null) return;
        if (current < health) cancel("health dropped");
        health = current;
    }

    static void tick(Minecraft mc) {
        if (!settings().enabled) return;
        if (pending != null) {
            Completion completion = pending;
            pending = null;
            // Dispatch after packet processing. Minecraft.execute can run inline on the client thread.
            mc.execute(() -> complete(mc, completion));
        }
        if (checkChannel(mc) && CHANNEL.expired(Util.getMillis())) cancel("action bar confirmation timed out");
        RagnarockWindowTracker.tick(mc, Util.getMillis());
    }

    private static boolean checkChannel(Minecraft mc) {
        if (cast == null) return false;
        var player = mc.player;
        if (player != cast.player() || !player.isAlive() || player.getInventory().getSelectedSlot() != cast.slot()
                || !isRagnarock(player.getMainHandItem())) {
            cancel("player or held weapon changed");
            return false;
        }
        health(player.getHealth());
        return cast != null;
    }

    private static void complete(Minecraft mc, Completion completion) {
        Cast success = completion.cast();
        if (!settings().enabled || mc.player != success.player() || mc.getConnection() != success.player().connection) {
            LOGGER.info("[RagDebug] party message SKIPPED: module or connection changed");
            return;
        }
        if (success.strength() == null) {
            LOGGER.warn("[Ragnarock] Cast completed without a readable Strength lore line");
            LOGGER.info("[RagDebug] party message SKIPPED: Strength lore was unreadable");
            return;
        }
        buffStrength = success.strength();
        buffUntil = completion.time() + BUFF;
        LOGGER.info("[Ragnarock] Lore: {} | Strength gained: {}", success.lore(), buffStrength);
        if (!settings().chatFormat.isBlank()) {
            mc.gui.hud.getChat().addClientSystemMessage(RngMeterTracker.formatted(format(settings().chatFormat)));
        }
        long castNumber = ++nextCast;
        String command = Ragnarock.partyCommand(settings().partyFormat, buffStrength);
        if (!settings().partyChat) {
            LOGGER.info("[RagDebug] party message SKIPPED: party chat disabled");
        } else if (command.isEmpty()) {
            LOGGER.info("[RagDebug] party message SKIPPED: party message is blank");
        } else if (!PARTY_RATE.trySend(castNumber, Util.getMillis())) {
            LOGGER.info("[RagDebug] party message SKIPPED: 20-second cooldown");
        } else {
            mc.player.connection.sendCommand(command);
            LOGGER.info("[RagDebug] party message SENT: {}", command.substring(3));
        }
    }

    private static String format(String template) {
        return template.replace("%STRENGTH%", Long.toString(buffStrength));
    }

    static String hudText() {
        long remaining = buffUntil - Util.getMillis();
        return settings().enabled && settings().hud && remaining > 0
                ? String.format(Locale.ROOT, "Rag: +%d · %.1fs", buffStrength, remaining / 1000.0) : null;
    }

    private static void cancel(String reason) {
        if (debugging(Util.getMillis())) LOGGER.info("[RagDebug] Channel canceled: {}", reason);
        cast = null;
        CHANNEL.cancel();
    }

    static void clear() {
        cast = null;
        CHANNEL.cancel();
        if (pending != null) LOGGER.info("[RagDebug] party message SKIPPED: module disabled or disconnected");
        pending = null;
        RagnarockWindowTracker.clear();
        buffUntil = 0;
        debugStarted = -Ragnarock.CastState.WINDOW - 1;
    }
}
