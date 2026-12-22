package dev.hyperionoverlay;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

public final class HyperionDetector {
    private HyperionDetector() {}

    public static boolean isHyperion(ItemStack stack) {
        if (stack.isEmpty()) return false;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null) {
            CompoundTag tag = data.copyTag();
            String id = tag.getStringOr("id", "");
            if (id.isEmpty()) id = tag.getCompoundOrEmpty("ExtraAttributes").getStringOr("id", "");
            if (!id.isEmpty()) return id.equals("HYPERION");
        }
        // Some protocol translators omit custom data. Require ability lore as well as the name.
        String name = stack.getHoverName().getString().replaceAll("\u00a7.", "");
        if (!name.matches(".*\\bHyperion\\b.*")) return false;
        ItemLore lore = stack.get(DataComponents.LORE);
        return lore != null && lore.lines().stream().anyMatch(line -> {
            String text = line.getString();
            return text.contains("Wither Impact") || text.contains("Implosion");
        });
    }
}
