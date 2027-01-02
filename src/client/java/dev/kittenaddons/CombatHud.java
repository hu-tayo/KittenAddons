package dev.kittenaddons;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

final class CombatHud {
    record Line(String text, double progress, int color) {}
    record Panel(CombatSettings.Hud settings, List<Line> lines) {}

    static List<Panel> panels(boolean sample) {
        var c = KittenAddonsClient.config;
        List<Panel> panels = new ArrayList<>();
        if (c.miniboss.enabled) {
            List<Line> lines = new ArrayList<>();
            if (sample) lines.add(new Line("Shadow Assassin  36M/50M HP  8m", c.miniboss.bars ? .72 : -1, c.miniboss.color));
            else for (var m : CombatTracker.minis) {
                var label = m.label();
                double fraction = label.maximum() > 0 ? Math.clamp(label.current()/label.maximum(), 0, 1) : -1;
                String percentage = fraction >= 0 ? String.format(Locale.ROOT, " (%.0f%%)", fraction * 100) : "";
                String distance = c.miniboss.showDistance ? String.format(Locale.ROOT, "  %.0fm", m.distance()) : "";
                lines.add(new Line(label.name() + "  " + label.hp() + percentage + distance, c.miniboss.bars ? fraction : -1, c.miniboss.color));
            }
            if (!lines.isEmpty()) panels.add(new Panel(c.miniboss, lines));
        }
        if (c.gyro.enabled && c.gyro.counter && (sample || CombatTracker.gyroCount >= 0)) {
            panels.add(new Panel(c.gyro, List.of(new Line("Gyro: ~" + (sample ? 14 : CombatTracker.gyroCount) + " mobs", -1, c.gyro.color))));
        }
        if (c.cooldowns.enabled) {
            List<Line> lines = new ArrayList<>();
            if (sample) {
                lines.add(new Line("Gravity Storm  12.4s", c.cooldowns.bars ? .41 : -1, c.cooldowns.color));
                lines.add(new Line("Ice Spray  2.8s", c.cooldowns.bars ? .56 : -1, c.cooldowns.color));
            } else {
                long now = Util.getMillis();
                CombatTracker.abilities.values().stream().filter(a -> c.cooldowns.ready || a.end() > now)
                    .sorted(Comparator.comparingLong(CombatTracker.Ability::end)).limit(c.cooldowns.limit).forEach(a -> {
                        double remaining = Math.max(0, (a.end() - now) / 1000.0);
                        lines.add(new Line(a.name() + "  " + (remaining > 0 ? seconds(remaining) : "READY"),
                                c.cooldowns.bars ? Math.clamp(remaining / a.duration(), 0, 1) : -1, c.cooldowns.color));
                    });
            }
            if (!lines.isEmpty()) panels.add(new Panel(c.cooldowns, lines));
        }
        if (c.powerOrb.enabled && (sample || c.powerOrb.timer)) {
            var orb = CombatTracker.activeOrb(Minecraft.getInstance());
            if (sample || orb != null) {
                String text = sample ? "Overflux in range ~42.6s" : orb.label().name() + " in range ~" + seconds(Math.max(0, (orb.expires() - Util.getMillis()) / 1000.0));
                panels.add(new Panel(c.powerOrb, List.of(new Line(text, -1, sample ? 0xFF5555 : orb.label().color()))));
            }
        }
        var style = c.hudText;
        return panels.stream().map(panel -> {
            var element = panel.settings == c.miniboss ? HudTextSettings.Element.MINIBOSS
                    : panel.settings == c.gyro ? HudTextSettings.Element.GYRO
                    : panel.settings == c.cooldowns ? HudTextSettings.Element.COOLDOWNS : HudTextSettings.Element.ORB;
            return new Panel(panel.settings, panel.lines.stream().map(line ->
                    new Line(style.format(element, line.text), line.progress,
                            element == HudTextSettings.Element.ORB && !style.orbUseTypeColor ? c.powerOrb.color : line.color)).toList());
        }).toList();
    }

    private static String seconds(double seconds) { return String.format(Locale.ROOT, "%.1fs", seconds); }
    private static int lineHeight(Font font, Line line) { return font.lineHeight + (line.progress >= 0 ? 5 : 1); }
    static HitCounterHud.Bounds bounds(Font font, Panel panel, int width, int height) {
        int rawWidth = panel.lines.stream().mapToInt(l -> font.width(l.text)).max().orElse(1);
        int rawHeight = panel.lines.stream().mapToInt(l -> lineHeight(font, l)).sum();
        int w = (int) Math.ceil(rawWidth * panel.settings.scale) + 1;
        int h = (int) Math.ceil(rawHeight * panel.settings.scale) + 1;
        return new HitCounterHud.Bounds(Math.clamp((int) Math.round(panel.settings.x * width), 0, Math.max(0, width - w)),
                Math.clamp((int) Math.round(panel.settings.y * height - h / 2.0), 0, Math.max(0, height - h)), w, h);
    }

    static void draw(GuiGraphicsExtractor graphics, Font font, Panel panel) {
        var bounds = bounds(font, panel, graphics.guiWidth(), graphics.guiHeight());
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(bounds.x(), bounds.y());
            pose.scale((float) panel.settings.scale, (float) panel.settings.scale);
            int y = 0;
            int width = panel.lines.stream().mapToInt(l -> font.width(l.text)).max().orElse(1);
            for (Line line : panel.lines) {
                graphics.text(font, line.text, 0, y, 0xFF000000 | line.color, KittenAddonsClient.config.hudText.shadow);
                if (line.progress >= 0) {
                    graphics.fill(0, y + font.lineHeight, width, y + font.lineHeight + 3, 0xAA333333);
                    graphics.fill(0, y + font.lineHeight, (int) Math.round(width * line.progress), y + font.lineHeight + 3, 0xFF000000 | line.color);
                }
                y += lineHeight(font, line);
            }
        } finally { pose.popMatrix(); }
    }

    static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        if (!CombatTracker.active(mc) || mc.gui.screen() instanceof HitCounterEditor) return;
        for (Panel panel : panels(false)) draw(graphics, mc.font, panel);
    }
}
