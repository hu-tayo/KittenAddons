package dev.kittenaddons;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class HitCounterHud {
    record Bounds(int x, int y, int width, int height) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
        }
    }

    private HitCounterHud() {}

    static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!KittenAddonsClient.config.hyperionModuleEnabled || !KittenAddonsClient.config.hitCounter || mc.gui.screen() instanceof HitCounterEditor) return;
        int count = HitPreview.count(mc);
        if (count > 0) draw(graphics, mc.font, count + " mobs");
    }

    static Bounds bounds(Font font, String text, int width, int height) {
        OverlayConfig config = KittenAddonsClient.config;
        return bounds(font, KittenAddonsClient.config.hudText.format(HudTextSettings.Element.COUNTER, text), width, height, config.counterX, config.counterY, config.counterScale);
    }

    static Bounds bounds(Font font, String text, int width, int height, double posX, double posY, double scale) {
        int textWidth = (int) Math.ceil(font.width(text) * scale) + 1;
        int textHeight = (int) Math.ceil(font.lineHeight * scale) + 1;
        int x = Math.clamp((int) Math.round(posX * width), 0, Math.max(0, width - textWidth));
        int y = Math.clamp((int) Math.round(posY * height - textHeight / 2.0), 0, Math.max(0, height - textHeight));
        return new Bounds(x, y, textWidth, textHeight);
    }

    static void draw(GuiGraphicsExtractor graphics, Font font, String text) {
        Bounds bounds = bounds(font, text, graphics.guiWidth(), graphics.guiHeight());
        float scale = (float) KittenAddonsClient.config.counterScale;
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(bounds.x, bounds.y);
            pose.scale(scale, scale);
            graphics.text(font, KittenAddonsClient.config.hudText.format(HudTextSettings.Element.COUNTER, text), 0, 0, 0xFF000000 | KittenAddonsClient.config.hudText.counterColor, KittenAddonsClient.config.hudText.shadow);
        } finally {
            pose.popMatrix();
        }
    }
}
