package dev.hyperionoverlay;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class RngMeterHud {
    record Display(String title, String details, double fraction) {}
    static final Display SAMPLE = new Display("M4 RNG: Giant's Sword", "45,200 / 62,500 (72.3%) · ~58 runs", 0.7232);

    private RngMeterHud() {}

    static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        var settings = RngMeterTracker.settings();
        if (!settings.enabled || !settings.hud || mc.player == null || mc.gui.screen() instanceof HitCounterEditor) return;
        String floor = RngMeterTracker.displayedFloor();
        if (floor == null) return;
        var meter = RngMeterTracker.profile().floors.getOrDefault(floor, new RngMeterData.Meter());
        var display = new Display(floor + " RNG: " + meter.itemName(),
                RngMeterData.format(meter.current) + " / " + RngMeterData.format(meter.required)
                        + " (" + meter.percent() + "%) · ~" + meter.runs(settings.defaultScore) + " runs", meter.fraction());
        draw(graphics, mc.font, display);
    }

    private static int textWidth(Font font, Display display) {
        return Math.max(font.width(display.title()), font.width(display.details()));
    }

    static HitCounterHud.Bounds bounds(Font font, Display display, int width, int height) {
        var settings = RngMeterTracker.settings();
        int w = (int) Math.ceil(textWidth(font, display) * settings.scale) + 1;
        int h = (int) Math.ceil((font.lineHeight * 2 + 6) * settings.scale) + 1;
        return new HitCounterHud.Bounds(Math.clamp((int) Math.round(settings.x * width), 0, Math.max(0, width - w)),
                Math.clamp((int) Math.round(settings.y * height - h / 2.0), 0, Math.max(0, height - h)), w, h);
    }

    static void draw(GuiGraphicsExtractor graphics, Font font, Display display) {
        var bounds = bounds(font, display, graphics.guiWidth(), graphics.guiHeight());
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(bounds.x(), bounds.y());
            float scale = (float) RngMeterTracker.settings().scale;
            pose.scale(scale, scale);
            graphics.text(font, display.title(), 0, 0, 0xFF55FFFF, true);
            graphics.text(font, display.details(), 0, font.lineHeight, 0xFFFFFFFF, true);
            int y = font.lineHeight * 2 + 2, w = textWidth(font, display);
            graphics.fill(0, y, w, y + 3, 0xAA222222);
            graphics.fill(0, y, (int) Math.round(w * Math.clamp(display.fraction(), 0, 1)), y + 3, 0xFF55FFFF);
        } finally { pose.popMatrix(); }
    }
}
