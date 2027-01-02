package dev.kittenaddons;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class RagnarockHud {
    static final String SAMPLE = "Rag: +375 · 7.2s";

    private RagnarockHud() {}

    static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof HitCounterEditor) return;
        String text = RagnarockTracker.hudText();
        if (text != null) draw(graphics, mc.font, text);
    }

    static HitCounterHud.Bounds bounds(Font font, String text, int width, int height) {
        var settings = RagnarockTracker.settings();
        int w = (int) Math.ceil(font.width(KittenAddonsClient.config.hudText.format(HudTextSettings.Element.RAGNAROCK, text)) * settings.scale) + 1;
        int h = (int) Math.ceil(font.lineHeight * settings.scale) + 1;
        return new HitCounterHud.Bounds(Math.clamp((int) Math.round(settings.x * width), 0, Math.max(0, width - w)),
                Math.clamp((int) Math.round(settings.y * height - h / 2.0), 0, Math.max(0, height - h)), w, h);
    }

    static void draw(GuiGraphicsExtractor graphics, Font font, String text) {
        var bounds = bounds(font, text, graphics.guiWidth(), graphics.guiHeight());
        float scale = (float) RagnarockTracker.settings().scale;
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(bounds.x(), bounds.y());
            pose.scale(scale, scale);
            graphics.text(font, KittenAddonsClient.config.hudText.format(HudTextSettings.Element.RAGNAROCK, text), 0, 0, 0xFF000000 | KittenAddonsClient.config.hudText.ragColor, KittenAddonsClient.config.hudText.shadow);
        } finally { pose.popMatrix(); }
    }
}
