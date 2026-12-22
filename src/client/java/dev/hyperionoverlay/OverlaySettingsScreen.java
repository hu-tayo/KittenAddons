package dev.hyperionoverlay;

import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class OverlaySettingsScreen extends Screen {
    public OverlaySettingsScreen() { super(Component.literal("Hyperion Overlay")); }

    @Override
    protected void init() {
        var config = HyperionOverlayClient.config;
        int x = width / 2 - 150;
        int row = rowSpacing();
        int y = top();
        addRenderableWidget(Button.builder(toggleLabel("Ring", config.enabled), button -> {
            config.enabled = !config.enabled;
            button.setMessage(toggleLabel("Ring", config.enabled));
        }).bounds(x, y, 146, 20).build());
        addRenderableWidget(Button.builder(toggleLabel("Hypixel only", config.hypixelOnly), button -> {
            config.hypixelOnly = !config.hypixelOnly;
            button.setMessage(toggleLabel("Hypixel only", config.hypixelOnly));
        }).bounds(x + 154, y, 146, 20).build());
        addRenderableWidget(new SettingSlider(x, y + row, config.extraRadius,
                v -> String.format(Locale.ROOT, "Radius: 6 + %.2f = %.2f blocks", v, 6 + v),
                v -> config.extraRadius = Math.round(v * 100) / 100.0));
        addRenderableWidget(new SettingSlider(x, y + 2 * row, (config.opacity - 0.1) / 0.9,
                v -> String.format(Locale.ROOT, "Opacity: %.0f%%", (0.1 + 0.9 * v) * 100),
                v -> config.opacity = 0.1 + 0.9 * v));
        addRenderableWidget(new SettingSlider(x, y + 3 * row, (config.ringWidth - 0.02) / 0.18,
                v -> String.format(Locale.ROOT, "Line width: %.2f blocks", 0.02 + 0.18 * v),
                v -> config.ringWidth = 0.02 + 0.18 * v));
        addRenderableWidget(Button.builder(toggleLabel("Ground to blocks", config.groundToBlocks), button -> {
            config.groundToBlocks = !config.groundToBlocks;
            button.setMessage(toggleLabel("Ground to blocks", config.groundToBlocks));
        }).bounds(x, y + 4 * row, 300, 20).build());
        addRenderableWidget(Button.builder(toggleLabel("Preview (any held item)", HyperionOverlayClient.preview), button -> {
            HyperionOverlayClient.preview = !HyperionOverlayClient.preview;
            button.setMessage(toggleLabel("Preview (any held item)", HyperionOverlayClient.preview));
        }).bounds(x, y + 5 * row, 146, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Hit preview settings"),
                button -> minecraft.gui.setScreen(new HitPreviewSettingsScreen(this)))
                .bounds(x + 154, y + 5 * row, 146, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Reset"), button -> {
            HyperionOverlayClient.config = new OverlayConfig();
            HyperionOverlayClient.preview = false;
            rebuildWidgets();
        }).bounds(x, y + 6 * row, 146, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
                .bounds(x + 154, y + 6 * row, 146, 20).build());
    }

    private int rowSpacing() { return Math.clamp((height - 76) / 6, 20, 26); }

    private int top() { return Math.max(24, height / 2 - 3 * rowSpacing() - 20); }

    static Component toggleLabel(String title, boolean enabled) {
        return Component.literal(title + ": " + (enabled ? "ON" : "OFF"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        int y = top();
        graphics.centeredText(font, title, width / 2, y - 20, 0xFF55EEFF);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, "Ground mode: scan downward for the first solid block surface.", width / 2, y + 6 * rowSpacing() + 28, 0xFFCCCCCC);
        graphics.centeredText(font, "Range stays approximate. No teleport prediction.", width / 2, y + 6 * rowSpacing() + 40, 0xFFCCCCCC);
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(null); }

    @Override
    public void removed() { HyperionOverlayClient.saveConfig(); }

    @Override
    public boolean isPauseScreen() { return false; }

    private static final class SettingSlider extends AbstractSliderButton {
        private final DoubleFunction<String> label;
        private final DoubleConsumer setter;

        private SettingSlider(int x, int y, double initial, DoubleFunction<String> label, DoubleConsumer setter) {
            super(x, y, 300, 20, Component.empty(), initial);
            this.label = label;
            this.setter = setter;
            updateMessage();
        }

        @Override
        protected void updateMessage() { setMessage(Component.literal(label.apply(value))); }

        @Override
        protected void applyValue() { setter.accept(value); }
    }
}

