package dev.kittenaddons;

import java.util.EnumMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

final class DungeonLoadoutModule {
    private DungeonLoadoutModule() {}

    static int save() {
        var settings = KittenAddonsClient.config.dungeonLoadout;
        var player = Minecraft.getInstance().player;
        if (!settings.enabled || player == null) return 0;
        var snapshot = snapshot(player);
        if (snapshot.isEmpty()) {
            print(NotificationSettings.Notice.LOADOUT_EMPTY, "Equip the items you want to check before saving a reference.");
            return 0;
        }
        settings.saveReference(profile(player), snapshot);
        KittenAddonsClient.saveConfig();
        print(NotificationSettings.Notice.LOADOUT_SAVED, "Saved a reference for " + snapshot.size() + " occupied slots.");
        return 1;
    }

    static int check() {
        var settings = KittenAddonsClient.config.dungeonLoadout;
        var player = Minecraft.getInstance().player;
        if (!settings.enabled || player == null) return 0;
        var reference = settings.references.get(profile(player));
        if (reference == null || reference.isEmpty()) {
            print(NotificationSettings.Notice.LOADOUT_MISSING, "Save a reference for this profile first.");
            return 0;
        }
        var differences = DungeonLoadout.compare(reference, snapshot(player));
        if (differences.isEmpty()) print(NotificationSettings.Notice.LOADOUT_MATCH, "All " + reference.size() + " saved slots match.");
        for (var difference : differences) print(NotificationSettings.Notice.LOADOUT_DIFFERENCE, difference.describe());
        return 1;
    }

    private static String profile(LocalPlayer player) {
        String profile = SkyBlockProfile.current();
        return profile.equals("default") ? "player:" + player.getUUID() : profile;
    }

    private static EnumMap<DungeonLoadout.Slot, DungeonLoadout.Item> snapshot(LocalPlayer player) {
        var snapshot = new EnumMap<DungeonLoadout.Slot, DungeonLoadout.Item>(DungeonLoadout.Slot.class);
        var slots = DungeonLoadout.Slot.values();
        for (int i = 0; i < 9; i++) capture(snapshot, slots[i], player.getInventory().getItem(i));
        capture(snapshot, DungeonLoadout.Slot.HELMET, player.getItemBySlot(EquipmentSlot.HEAD));
        capture(snapshot, DungeonLoadout.Slot.CHESTPLATE, player.getItemBySlot(EquipmentSlot.CHEST));
        capture(snapshot, DungeonLoadout.Slot.LEGGINGS, player.getItemBySlot(EquipmentSlot.LEGS));
        capture(snapshot, DungeonLoadout.Slot.BOOTS, player.getItemBySlot(EquipmentSlot.FEET));
        return snapshot;
    }

    private static void capture(EnumMap<DungeonLoadout.Slot, DungeonLoadout.Item> snapshot, DungeonLoadout.Slot slot, ItemStack stack) {
        if (stack.isEmpty()) return;
        String id = "";
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null) {
            var tag = data.copyTag();
            id = tag.getStringOr("id", "");
            if (id.isBlank()) id = tag.getCompoundOrEmpty("ExtraAttributes").getStringOr("id", "");
        }
        snapshot.put(slot, DungeonLoadout.Item.from(id, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getHoverName().getString()));
    }

    private static void print(NotificationSettings.Notice notice, String message) {
        LocalNotifications.show(notice, message);
    }
}
