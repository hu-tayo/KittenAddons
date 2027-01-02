package dev.kittenaddons;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.ArmorStand;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class RagnarockWindowTracker {
    private static final Logger LOGGER = LoggerFactory.getLogger("kittenaddons");
    private static final RagWindowDamage WINDOW = new RagWindowDamage();
    private static ClientLevel level;

    private RagnarockWindowTracker() {}

    static void start(Minecraft mc, long now) {
        if (!RagnarockTracker.settings().windowDamage || mc.level == null) return;
        if (level != mc.level) clear();
        level = mc.level;
        var previous = WINDOW.start(now);
        for (var entity : level.entitiesForRendering()) {
            if (entity instanceof ArmorStand) WINDOW.exclude(entity.getId());
        }
        if (previous != null) report(mc, previous);
    }

    static void tick(Minecraft mc, long now) {
        if (!WINDOW.active()) return;
        var settings = RagnarockTracker.settings();
        if (!settings.windowDamage || mc.player == null || mc.level != level) {
            clear();
            return;
        }
        var result = WINDOW.expire(now);
        if (result != null) {
            level = null;
            report(mc, result);
            return;
        }
        double radius = settings.windowRadius;
        for (var stand : level.getEntitiesOfClass(ArmorStand.class, mc.player.getBoundingBox().inflate(radius))) {
            double distanceSquared = stand.distanceToSqr(mc.player);
            if (distanceSquared > radius * radius || !stand.isCustomNameVisible()) continue;
            var name = stand.getCustomName();
            if (name == null) continue;
            String raw = name.getString();
            double parsed = WINDOW.observe(stand.getId(), raw);
            if (parsed > 0) {
                LOGGER.info("[RagDmgDebug] stand id={} raw={} parsed={} dist={}",
                        stand.getId(), raw, parsed, Math.round(Math.sqrt(distanceSquared) * 10) / 10.0);
            }
        }
    }

    private static void report(Minecraft mc, RagWindowDamage.Result result) {
        String message = result.message();
        LocalNotifications.showBody(KittenAddonsClient.config.notifications.rag(result.damage(), result.hits()));
        if (!RagnarockTracker.settings().windowParty) {
            LOGGER.info("[RagDebug] window party message SKIPPED: party announcement disabled");
        } else if (mc.player == null || mc.getConnection() != mc.player.connection) {
            LOGGER.info("[RagDebug] window party message SKIPPED: connection changed");
        } else {
            mc.player.connection.sendCommand("pc " + message);
            LOGGER.info("[RagDebug] window party message SENT: {}", message);
        }
    }

    static void clear() {
        if (WINDOW.active()) LOGGER.info("[RagDebug] window party message SKIPPED: tracking disabled or world changed");
        WINDOW.clear();
        level = null;
    }
}
