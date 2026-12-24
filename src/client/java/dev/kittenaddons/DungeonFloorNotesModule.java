package dev.kittenaddons;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

final class DungeonFloorNotesModule {
    private static final DungeonFloorNotes.Entry ENTRY = new DungeonFloorNotes.Entry();

    private DungeonFloorNotesModule() {}

    static void register() {
        ClientReceiveMessageEvents.GAME.register(DungeonFloorNotesModule::receive);
        ClientReceiveMessageEvents.GAME_CANCELED.register(DungeonFloorNotesModule::receive);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> clear());
    }

    static void clear() { ENTRY.clear(); }

    private static void receive(Component message, boolean overlay) {
        var settings = KittenAddonsClient.config.dungeonFloorNotes;
        if (overlay || !settings.enabled) return;
        var mc = Minecraft.getInstance();
        var server = mc.getCurrentServer();
        if (server == null || !ServerAddress.isHypixel(server.ip)) return;
        String note = ENTRY.reminder(settings, message.getString(), Util.getMillis());
        if (note != null) mc.gui.hud.getChat().addClientSystemMessage(Component.literal("[Floor Notes] " + note));
    }
}
