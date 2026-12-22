package dev.hyperionoverlay;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class HitPreviewSettingsScreen extends Screen {
    private final Screen parent;
    HitPreviewSettingsScreen(Screen parent) { super(Component.literal("Hit preview")); this.parent = parent; }

    @Override protected void init() {
        var config = HyperionOverlayClient.config;
        int x = width / 2 - 150, y = height / 2 - 103;
        addRenderableWidget(Button.builder(OverlaySettingsScreen.toggleLabel("Mob outlines", config.hitOutlines), button -> {
            config.hitOutlines = !config.hitOutlines;
            button.setMessage(OverlaySettingsScreen.toggleLabel("Mob outlines", config.hitOutlines));
        }).bounds(x, y, 146, 20).build());
        addRenderableWidget(Button.builder(OverlaySettingsScreen.toggleLabel("Mob counter", config.hitCounter), button -> {
            config.hitCounter = !config.hitCounter;
            button.setMessage(OverlaySettingsScreen.toggleLabel("Mob counter", config.hitCounter));
        }).bounds(x + 154, y, 146, 20).build());
        addRenderableWidget(Button.builder(OverlaySettingsScreen.toggleLabel("Mob filter", config.mobFilter), button -> {
            config.mobFilter = !config.mobFilter;
            button.setMessage(OverlaySettingsScreen.toggleLabel("Mob filter", config.mobFilter));
        }).bounds(x, y + 26, 146, 20).build());
        addRenderableWidget(Button.builder(OverlaySettingsScreen.toggleLabel("Mob breakdown", config.mobBreakdown), button -> {
            config.mobBreakdown = !config.mobBreakdown;
            button.setMessage(OverlaySettingsScreen.toggleLabel("Mob breakdown", config.mobBreakdown));
        }).bounds(x + 154, y + 26, 146, 20).build());
        addRenderableWidget(Button.builder(OverlaySettingsScreen.toggleLabel("Ignore invisible mobs", config.ignoreInvisibleMobs), button -> {
            config.ignoreInvisibleMobs = !config.ignoreInvisibleMobs;
            button.setMessage(OverlaySettingsScreen.toggleLabel("Ignore invisible mobs", config.ignoreInvisibleMobs));
        }).bounds(x, y + 52, 300, 20).build());
        var color = new EditBox(font, x + 154, y + 78, 122, 20, Component.literal("Outline color (hex)"));
        color.setMaxLength(6);
        color.setValue(String.format(Locale.ROOT, "%06X", config.hitOutlineColor));
        color.setResponder(value -> {
            boolean valid = value.matches("[0-9a-fA-F]{6}");
            color.setTextColor(valid ? 0xFFFFFFFF : 0xFFFF7777);
            if (valid) config.hitOutlineColor = Integer.parseInt(value, 16);
        });
        addRenderableWidget(color);
        addRenderableWidget(Button.builder(OverlaySettingsScreen.toggleLabel("Casts display", config.castsDisplay), button -> {
            config.castsDisplay = !config.castsDisplay;
            button.setMessage(OverlaySettingsScreen.toggleLabel("Casts display", config.castsDisplay));
        }).bounds(x, y + 104, 146, 20).build());
        var threshold = new EditBox(font, x + 250, y + 104, 50, 20, Component.literal("Warning threshold"));
        threshold.setMaxLength(9);
        threshold.setValue(Integer.toString(config.castsWarningThreshold));
        threshold.setResponder(value -> {
            boolean valid = value.matches("[0-9]{1,9}");
            threshold.setTextColor(valid ? 0xFFFFFFFF : 0xFFFF7777);
            if (valid) config.castsWarningThreshold = Integer.parseInt(value);
        });
        addRenderableWidget(threshold);
        addRenderableWidget(Button.builder(Component.literal("Edit counter positions and scale"),
                button -> minecraft.gui.setScreen(new HitCounterEditor(this)))
                .bounds(x, y + 130, 300, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Ring colours"),
                button -> minecraft.gui.setScreen(new RingColorSettingsScreen(this)))
                .bounds(x, y + 156, 146, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Breakdown colours"),
                button -> minecraft.gui.setScreen(new BreakdownColorSettingsScreen(this)))
                .bounds(x + 154, y + 156, 146, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
                .bounds(x, y + 182, 300, 20).build());
    }
    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        int x = width / 2 - 150, y = height / 2 - 103;
        graphics.centeredText(font, title, width / 2, y - 20, 0xFF55EEFF);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.text(font, "Outline color (RRGGBB)", x, y + 84, 0xFFFFFFFF);
        graphics.fill(x + 280, y + 78, x + 300, y + 98, 0xFF000000 | HyperionOverlayClient.config.hitOutlineColor);
        graphics.text(font, "Red at <=", x + 158, y + 110, 0xFFFFFFFF);
        graphics.centeredText(font, "Hit range uses the ring radius and your feet.", width / 2, y + 212, 0xFFCCCCCC);
    }
    @Override public void onClose() { minecraft.gui.setScreen(parent); }
    @Override public void removed() { HyperionOverlayClient.saveConfig(); }
    @Override public boolean isPauseScreen() { return false; }
}
