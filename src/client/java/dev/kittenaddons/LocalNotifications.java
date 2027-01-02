package dev.kittenaddons;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

final class LocalNotifications {
    private static boolean emitting;
    static boolean emitting() { return emitting; }
    static Component component(String body) {
        var settings = KittenAddonsClient.config.notifications;
        return Component.empty().append(RngMeterTracker.formatted(settings.prefix))
                .append(RngMeterTracker.formatted(body, Style.EMPTY.withColor(settings.bodyColor)));
    }
    static void show(NotificationSettings.Notice notice, String body) {
        showBody(KittenAddonsClient.config.notifications.render(notice,body));
    }
    static void showBody(String body) {
        var mc = Minecraft.getInstance();
        if (body == null || body.isBlank() || mc.player == null) return;
        boolean previous = emitting;
        emitting = true;
        try { mc.gui.hud.getChat().addClientSystemMessage(component(body)); }
        finally { emitting = previous; }
    }
}
