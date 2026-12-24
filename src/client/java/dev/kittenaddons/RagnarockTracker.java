package dev.kittenaddons;

import java.util.Locale;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RagnarockTracker {
    private static final Logger LOGGER = LoggerFactory.getLogger("kittenaddons");
    private static final long CHANNEL = 3_000;
    private static final long BUFF = 10_000;
    private static final long COOLDOWN = 20_000;
    private static final long DEBUG_WINDOW = 5_000;
    private static final Ragnarock.PartyRateLimit PARTY_RATE = new Ragnarock.PartyRateLimit();
    private record Cast(long started, LocalPlayer player, int slot, String lore, Long strength, Identifier sound) {}

    private static Cast cast;
    private static long debugStarted = -DEBUG_WINDOW - 1;
    private static long cooldownUntil;
    private static long buffUntil;
    private static long buffStrength;
    private static long nextCast;
    private static long completionTime;
    private static boolean inParty;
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
        var stack = mc.player.getMainHandItem();
        if (!isRagnarock(stack)) return;
        long now = Util.getMillis();
        if (settings().debug) {
            debugStarted = now;
            LOGGER.info("[RagDebug] Ragnarock right-click (channeling={}, cooldown={}ms)", cast != null,
                    Math.max(0, cooldownUntil - now));
        }
        if (cast != null || now < cooldownUntil) return;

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
        String sound = settings().completionSound.trim();
        cast = new Cast(now, mc.player, mc.player.getInventory().getSelectedSlot(), loreLine, gained,
                sound.isEmpty() ? null : Identifier.tryParse(sound));
        completionTime = 0;
        health = mc.player.getHealth();
    }

    private static boolean debugging(long now) {
        return settings().enabled && settings().debug && now - debugStarted <= DEBUG_WINDOW;
    }

    private static void logChat(Component message, String source) {
        long now = Util.getMillis();
        if (debugging(now)) LOGGER.info("[RagDebug] +{}ms {}: {}", now - debugStarted, source, message.getString());
    }

    private static void receiveGame(Component message, boolean overlay) {
        if (!onHypixel(Minecraft.getInstance())) return;
        logChat(message, overlay ? "action bar" : "system chat");
        String line = message.getString();
        if (!overlay) inParty = Ragnarock.inPartyAfter(line, inParty);
        if (cast != null && Ragnarock.rejected(line, overlay)) cancel("server rejected the cast");
    }

    public static void actionBar(Component message) { receiveGame(message, true); }

    public static void damage(int entityId) {
        if (settings().enabled && cast != null && cast.player().getId() == entityId) cancel("player took damage");
    }

    public static void health(float current) {
        if (!settings().enabled || cast == null) return;
        if (current < health) cancel("health dropped");
        health = current;
    }

    public static void sound(SoundInstance sound) {
        var mc = Minecraft.getInstance();
        if (!mc.isSameThread() || !settings().enabled || mc.player == null) return;
        long now = Util.getMillis();
        boolean debug = debugging(now);
        boolean candidate = cast != null && completionTime == 0 && sound.getIdentifier().equals(cast.sound())
                && now - cast.started() >= CHANNEL - 250 && now - cast.started() <= DEBUG_WINDOW;
        if (!debug && !candidate) return;
        double distance = sound.isRelative() ? 0 : mc.player.distanceToSqr(sound.getX(), sound.getY(), sound.getZ());
        if (debug && distance <= 32 * 32) {
            LOGGER.info("[RagDebug] +{}ms sound: {} volume={} pitch={} distance={}", now - debugStarted,
                    sound.getIdentifier(), sound.getVolume(), sound.getPitch(), Math.sqrt(distance));
        }
        if (candidate && distance <= 4 * 4) completionTime = now;
    }

    static void tick(Minecraft mc) {
        if (!settings().enabled || cast == null) return;
        var player = mc.player;
        if (player != cast.player() || !player.isAlive() || player.getInventory().getSelectedSlot() != cast.slot()
                || !isRagnarock(player.getMainHandItem())) {
            cancel("player or held weapon changed");
            return;
        }
        health(player.getHealth());
        if (cast == null) return;
        long now = Util.getMillis();
        if (now - cast.started() < CHANNEL) return;
        if (cast.sound() == null || completionTime != 0) {
            complete(mc, completionTime == 0 ? cast.started() + CHANNEL : completionTime, now);
        } else if (now - cast.started() > DEBUG_WINDOW) {
            cancel("configured completion sound was not heard");
        }
    }

    private static void complete(Minecraft mc, long completed, long now) {
        Cast success = cast;
        cast = null;
        cooldownUntil = success.started() + COOLDOWN;
        if (success.strength() == null) {
            LOGGER.warn("[Ragnarock] Cast completed without a readable Strength lore line");
            return;
        }
        buffStrength = success.strength();
        buffUntil = completed + BUFF;
        LOGGER.info("[Ragnarock] Lore: {} | Strength gained: {}", success.lore(), buffStrength);
        if (!settings().chatFormat.isBlank()) {
            mc.gui.hud.getChat().addClientSystemMessage(RngMeterTracker.formatted(format(settings().chatFormat)));
        }
        long castNumber = ++nextCast;
        if (settings().partyChat && inParty && !settings().partyFormat.isBlank() && PARTY_RATE.trySend(castNumber, now)) {
            mc.player.connection.sendCommand("pc " + format(settings().partyFormat));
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
    }

    static void clear() {
        cast = null;
        cooldownUntil = buffUntil = 0;
        debugStarted = -DEBUG_WINDOW - 1;
        inParty = false;
    }
}
