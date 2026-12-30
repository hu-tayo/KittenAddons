package dev.kittenaddons;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

final class HitCounterEditor extends Screen {
    private static final String SAMPLE = "12 mobs";
    private static final String CASTS_SAMPLE = "12 casts";
    private final Screen parent;
    private boolean dragging;
    private boolean draggingCasts;
    private boolean draggingBreakdown;
    private boolean draggingRng;
    private boolean draggingBloodRush;
    private boolean draggingRagnarock;
    private double grabX, grabY;
    private CombatSettings.Hud draggingCombat;

    HitCounterEditor(Screen parent) {
        super(Component.literal("Edit counters"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int x = width / 2 - 100;
        addRenderableWidget(Button.builder(Component.literal("Reset"), button -> resetPositions()).bounds(x, 34, 96, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
                .bounds(x + 104, 34, 96, 20).build());
    }

    static void resetPositions() {
        var defaults = new OverlayConfig();
        var config = KittenAddonsClient.config;
        config.counterX = defaults.counterX;
        config.counterY = defaults.counterY;
        config.counterScale = defaults.counterScale;
        config.breakdownX = defaults.breakdownX;
        config.breakdownY = defaults.breakdownY;
        config.breakdownScale = defaults.breakdownScale;
        config.castsX = defaults.castsX;
        config.castsY = defaults.castsY;
        config.castsScale = defaults.castsScale;
        config.rng.x = defaults.rng.x;
        config.rng.y = defaults.rng.y;
        config.rng.scale = defaults.rng.scale;
        config.bloodRush.x = defaults.bloodRush.x;
        config.bloodRush.y = defaults.bloodRush.y;
        config.bloodRush.scale = defaults.bloodRush.scale;
        config.ragnarock.x = defaults.ragnarock.x;
        config.ragnarock.y = defaults.ragnarock.y;
        config.ragnarock.scale = defaults.ragnarock.scale;
        resetCombat(config.miniboss, defaults.miniboss);
        resetCombat(config.gyro, defaults.gyro);
        resetCombat(config.cooldowns, defaults.cooldowns);
        resetCombat(config.powerOrb, defaults.powerOrb);
    }

    private static void resetCombat(CombatSettings.Hud hud, CombatSettings.Hud defaults) {
        hud.x = defaults.x; hud.y = defaults.y; hud.scale = defaults.scale;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, "Drag an element; scroll over it to resize.", width / 2, 8, 0xFFFFFFFF);
        graphics.centeredText(font, String.format(Locale.ROOT, "Mob: %.1fx  Types: %.1fx  Casts: %.1fx  RNG: %.1fx", KittenAddonsClient.config.counterScale, KittenAddonsClient.config.breakdownScale, KittenAddonsClient.config.castsScale, KittenAddonsClient.config.rng.scale),
                width / 2, 20, 0xFFCCCCCC);
        var bounds = counterBounds();
        graphics.outline(bounds.x() - 1, bounds.y() - 1, bounds.width() + 2, bounds.height() + 2, 0xFF55EEFF);
        HitCounterHud.draw(graphics, font, SAMPLE);
        var breakdown = breakdownBounds();
        graphics.outline(breakdown.x() - 1, breakdown.y() - 1, breakdown.width() + 2, breakdown.height() + 2, 0xFF55EEFF);
        MobBreakdownHud.draw(graphics, font, MobBreakdownHud.SAMPLE);
        var casts = castsBounds();
        graphics.outline(casts.x() - 1, casts.y() - 1, casts.width() + 2, casts.height() + 2, 0xFF55EEFF);
        CastsHud.draw(graphics, font, CASTS_SAMPLE, 0xFF55FFFF);
        var rng = rngBounds();
        graphics.outline(rng.x() - 1, rng.y() - 1, rng.width() + 2, rng.height() + 2, 0xFF55EEFF);
        RngMeterHud.draw(graphics, font, RngMeterHud.SAMPLE);
        var bloodRush = bloodRushBounds();
        graphics.outline(bloodRush.x() - 1, bloodRush.y() - 1, bloodRush.width() + 2, bloodRush.height() + 2, 0xFF55EEFF);
        BloodRushHud.draw(graphics, font, BloodRushHud.sample());
        if (RagnarockTracker.settings().enabled) {
            var rag = ragnarockBounds();
            graphics.outline(rag.x() - 1, rag.y() - 1, rag.width() + 2, rag.height() + 2, 0xFF55EEFF);
            RagnarockHud.draw(graphics, font, RagnarockHud.SAMPLE);
        }
        for (var panel : CombatHud.panels(true)) {
            var b = CombatHud.bounds(font, panel, width, height);
            graphics.outline(b.x() - 1, b.y() - 1, b.width() + 2, b.height() + 2, 0xFF55EEFF);
            CombatHud.draw(graphics, font, panel);
        }
    }

    private HitCounterHud.Bounds counterBounds() { return HitCounterHud.bounds(font, SAMPLE, width, height); }

    private HitCounterHud.Bounds breakdownBounds() { return MobBreakdownHud.bounds(font, MobBreakdownHud.SAMPLE, width, height); }

    private HitCounterHud.Bounds castsBounds() { return CastsHud.bounds(font, CASTS_SAMPLE, width, height); }
    private HitCounterHud.Bounds rngBounds() { return RngMeterHud.bounds(font, RngMeterHud.SAMPLE, width, height); }
    private HitCounterHud.Bounds bloodRushBounds() { return BloodRushHud.bounds(font, BloodRushHud.sample(), width, height); }
    private HitCounterHud.Bounds ragnarockBounds() { return RagnarockHud.bounds(font, RagnarockHud.SAMPLE, width, height); }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        draggingCombat = null;
        if (event.button() == 0) {
            for (var panel : CombatHud.panels(true).reversed()) {
                var b = CombatHud.bounds(font, panel, width, height);
                if (b.contains(event.x(), event.y())) {
                    draggingCombat = panel.settings();
                    grabX = event.x() - b.x();
                    grabY = event.y() - b.y() - b.height()/2.0;
                    return true;
                }
            }
        }
        var bounds = castsBounds();
        draggingRagnarock = RagnarockTracker.settings().enabled && ragnarockBounds().contains(event.x(), event.y());
        draggingBloodRush = bloodRushBounds().contains(event.x(), event.y());
        draggingRng = rngBounds().contains(event.x(), event.y());
        draggingCasts = !draggingRng && bounds.contains(event.x(), event.y());
        draggingBreakdown = !draggingRng && !draggingCasts && breakdownBounds().contains(event.x(), event.y());
        if (draggingRagnarock) bounds = ragnarockBounds();
        else if (draggingBloodRush) bounds = bloodRushBounds();
        else if (draggingRng) bounds = rngBounds();
        else if (draggingBreakdown) bounds = breakdownBounds();
        else if (!draggingCasts) bounds = counterBounds();
        if (event.button() == 0 && bounds.contains(event.x(), event.y())) {
            dragging = true;
            grabX = event.x() - bounds.x();
            grabY = event.y() - bounds.y() - bounds.height() / 2.0;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingCombat != null && event.button() == 0) {
            draggingCombat.x = Math.clamp((event.x() - grabX) / width, 0, 1);
            draggingCombat.y = Math.clamp((event.y() - grabY) / height, 0, 1);
            return true;
        }
        if (dragging && event.button() == 0) {
            var config = KittenAddonsClient.config;
            if (draggingRagnarock) {
                config.ragnarock.x = Math.clamp((event.x() - grabX) / width, 0, 1);
                config.ragnarock.y = Math.clamp((event.y() - grabY) / height, 0, 1);
            } else if (draggingBloodRush) {
                config.bloodRush.x = Math.clamp((event.x() - grabX) / width, 0, 1);
                config.bloodRush.y = Math.clamp((event.y() - grabY) / height, 0, 1);
            } else if (draggingRng) {
                config.rng.x = Math.clamp((event.x() - grabX) / width, 0, 1);
                config.rng.y = Math.clamp((event.y() - grabY) / height, 0, 1);
            } else if (draggingCasts) {
                config.castsX = Math.clamp((event.x() - grabX) / width, 0, 1);
                config.castsY = Math.clamp((event.y() - grabY) / height, 0, 1);
            } else if (draggingBreakdown) {
                config.breakdownX = Math.clamp((event.x() - grabX) / width, 0, 1);
                config.breakdownY = Math.clamp((event.y() - grabY) / height, 0, 1);
            } else {
                config.counterX = Math.clamp((event.x() - grabX) / width, 0, 1);
                config.counterY = Math.clamp((event.y() - grabY) / height, 0, 1);
            }
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingCombat != null && event.button() == 0) { draggingCombat = null; return true; }
        if (dragging && event.button() == 0) {
            dragging = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        for (var panel : CombatHud.panels(true).reversed()) {
            if (CombatHud.bounds(font, panel, width, height).contains(mouseX, mouseY)) {
                var hud = panel.settings();
                hud.scale = Math.clamp(Math.round((hud.scale + vertical * .1) * 10) / 10.0, .5, 3);
                return true;
            }
        }
        var rag = RagnarockTracker.settings();
        if (rag.enabled && ragnarockBounds().contains(mouseX, mouseY)) {
            rag.scale = Math.clamp(Math.round((rag.scale + vertical * 0.1) * 10) / 10.0, 0.5, 3);
            return true;
        }
        if (bloodRushBounds().contains(mouseX, mouseY)) {
            var blood = KittenAddonsClient.config.bloodRush;
            blood.scale = Math.clamp(Math.round((blood.scale + vertical * 0.1) * 10) / 10.0, 0.5, 3);
            return true;
        }
        if (rngBounds().contains(mouseX, mouseY)) {
            var rng = KittenAddonsClient.config.rng;
            rng.scale = Math.clamp(Math.round((rng.scale + vertical * 0.1) * 10) / 10.0, 0.5, 3);
            return true;
        }
        if (castsBounds().contains(mouseX, mouseY)) {
            var config = KittenAddonsClient.config;
            config.castsScale = Math.clamp(Math.round((config.castsScale + vertical * 0.1) * 10) / 10.0, 0.5, 3);
            return true;
        }
        if (breakdownBounds().contains(mouseX, mouseY)) {
            var config = KittenAddonsClient.config;
            config.breakdownScale = Math.clamp(Math.round((config.breakdownScale + vertical * 0.1) * 10) / 10.0, 0.5, 3);
            return true;
        }
        if (counterBounds().contains(mouseX, mouseY)) {
            var config = KittenAddonsClient.config;
            config.counterScale = Math.clamp(Math.round((config.counterScale + vertical * 0.1) * 10) / 10.0, 0.5, 3);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(parent); }

    @Override
    public void removed() { KittenAddonsClient.saveConfig(); }

    @Override
    public boolean isPauseScreen() { return false; }
}
