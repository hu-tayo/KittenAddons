package dev.kittenaddons;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class BloodRushHud {
    private BloodRushHud() {}

    static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof HitCounterEditor) return;
        var display = BloodRushTracker.display();
        BloodRushTracker.logRender(display);
        if (display != null) draw(graphics, mc.font, display);
    }

    static BloodRushCounter.Display sample() {
        return BloodRushCounter.display(KittenAddonsClient.config.bloodRush,
                new BloodRushCounter.Counts(3, 1, BloodRushCounter.CELLS));
    }

    static HitCounterHud.Bounds bounds(Font font, BloodRushCounter.Display display, int width, int height) {
        var settings = KittenAddonsClient.config.bloodRush;
        int detailWidth = display.detail() == null ? 0 : font.width(display.detail());
        int lines = display.detail() == null ? 1 : 2;
        int w = (int) Math.ceil(Math.max(1, Math.max(font.width(display.main()), detailWidth)) * settings.scale) + 1;
        int h = (int) Math.ceil(font.lineHeight * lines * settings.scale) + 1;
        return new HitCounterHud.Bounds(Math.clamp((int) Math.round(settings.x * width), 0, Math.max(0, width - w)),
                Math.clamp((int) Math.round(settings.y * height - h / 2.0), 0, Math.max(0, height - h)), w, h);
    }

    static void draw(GuiGraphicsExtractor graphics, Font font, BloodRushCounter.Display display) {
        var bounds = bounds(font, display, graphics.guiWidth(), graphics.guiHeight());
        var settings = KittenAddonsClient.config.bloodRush;
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(bounds.x(), bounds.y());
            pose.scale((float) settings.scale, (float) settings.scale);
            graphics.text(font, display.main(), 0, 0, 0xFF000000 | settings.textColor, KittenAddonsClient.config.hudText.shadow);
            graphics.text(font, display.detail(), 0, font.lineHeight, 0xFF000000 | settings.accentColor, KittenAddonsClient.config.hudText.shadow);
        } finally { pose.popMatrix(); }
    }
}
