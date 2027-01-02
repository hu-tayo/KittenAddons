package dev.kittenaddons;

import java.util.Comparator;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;

final class MobBreakdownHud {
    static final String SAMPLE = "3 sheep \u00b7 2 cows \u00b7 1 bat";
    private record Part(String text, int color) {}
    private MobBreakdownHud() {}

    static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        if (!KittenAddonsClient.config.hyperionModuleEnabled || !KittenAddonsClient.config.mobBreakdown || mc.gui.screen() instanceof HitCounterEditor) return;
        java.util.Map<EntityType<?>, Long> counts = new java.util.HashMap<>();
        HitPreview.mobs(mc).values().forEach(type -> counts.merge(type, 1L, Long::sum));
        if (counts.isEmpty()) return;
        var entries = counts.entrySet().stream()
                .sorted(Comparator.<java.util.Map.Entry<EntityType<?>, Long>>comparingLong(e -> e.getValue())
                        .reversed().thenComparing(e -> label(e.getKey(), e.getValue()), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(e -> BuiltInRegistries.ENTITY_TYPE.getKey(e.getKey()).toString()))
                .toList();
        var parts = new ArrayList<Part>();
        int others = 0, hidden = 0;
        for (var entry : entries) {
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(entry.getKey()).toString();
            if (!isListed(id) && !KittenAddonsClient.config.mobFilter && ++others > 2) { hidden++; continue; }
            parts.add(new Part(entry.getValue() + " " + label(entry.getKey(), entry.getValue()), color(id)));
        }
        if (hidden > 0) parts.add(new Part("+" + hidden + " more", KittenAddonsClient.config.breakdownOtherColor));
        drawParts(graphics, mc.font, parts);
    }

    private static boolean isListed(String id) {
        return switch (id) {
            case "minecraft:cow", "minecraft:sheep", "minecraft:chicken", "minecraft:bat", "minecraft:wolf", "minecraft:rabbit" -> true;
            default -> false;
        };
    }

    private static int color(String id) {
        var config = KittenAddonsClient.config;
        return switch (id) {
            case "minecraft:cow" -> config.breakdownCowColor;
            case "minecraft:sheep" -> config.breakdownSheepColor;
            case "minecraft:chicken" -> config.breakdownChickenColor;
            case "minecraft:bat" -> config.breakdownBatColor;
            case "minecraft:wolf" -> config.breakdownWolfColor;
            case "minecraft:rabbit" -> config.breakdownRabbitColor;
            default -> config.breakdownOtherColor;
        };
    }

    private static String label(EntityType<?> type, long count) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        return switch (id) {
            case "minecraft:bat" -> count == 1 ? "bat" : "bats";
            case "minecraft:rabbit" -> count == 1 ? "rabbit" : "rabbits";
            case "minecraft:cow" -> count == 1 ? "cow" : "cows";
            case "minecraft:chicken" -> count == 1 ? "chicken" : "chickens";
            case "minecraft:wolf" -> count == 1 ? "wolf" : "wolves";
            case "minecraft:sheep" -> "sheep";
            default -> type.getDescription().getString() + (count == 1 ? "" : "s");
        };
    }

    static HitCounterHud.Bounds bounds(Font font, String text, int width, int height) {
        var config = KittenAddonsClient.config;
        return rawBounds(font, java.util.Arrays.stream(text.split(" · ", -1))
                .map(t -> config.hudText.format(HudTextSettings.Element.BREAKDOWN, t))
                .collect(java.util.stream.Collectors.joining(config.hudText.breakdownSeparator)), width, height);
    }

    private static HitCounterHud.Bounds rawBounds(Font font, String text, int width, int height) {
        var config = KittenAddonsClient.config;
        return HitCounterHud.bounds(font, text, width, height, config.breakdownX, config.breakdownY, config.breakdownScale);
    }

    static void draw(GuiGraphicsExtractor graphics, Font font, String text) {
        drawParts(graphics, font, List.of(
                new Part("3 sheep", color("minecraft:sheep")),
                new Part("2 cows", color("minecraft:cow")),
                new Part("1 bat", color("minecraft:bat"))));
    }

    private static void drawParts(GuiGraphicsExtractor graphics, Font font, List<Part> parts) {
        var style = KittenAddonsClient.config.hudText;
        parts = parts.stream().map(p -> new Part(style.format(HudTextSettings.Element.BREAKDOWN, p.text()), p.color())).toList();
        String text = parts.stream().map(Part::text).collect(java.util.stream.Collectors.joining(style.breakdownSeparator));
        var bounds = rawBounds(font, text, graphics.guiWidth(), graphics.guiHeight());
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(bounds.x(), bounds.y());
            float scale = (float) KittenAddonsClient.config.breakdownScale;
            pose.scale(scale, scale);
            int x = 0;
            for (int i = 0; i < parts.size(); i++) {
                if (i > 0) {
                    graphics.text(font, style.breakdownSeparator, x, 0, 0xFF000000 | KittenAddonsClient.config.breakdownSeparatorColor, style.shadow);
                    x += font.width(style.breakdownSeparator);
                }
                Part part = parts.get(i);
                graphics.text(font, part.text(), x, 0, 0xFF000000 | part.color(), style.shadow);
                x += font.width(part.text());
            }
        } finally { pose.popMatrix(); }
    }
}
