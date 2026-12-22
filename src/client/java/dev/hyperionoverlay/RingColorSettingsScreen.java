package dev.hyperionoverlay;

import java.util.Locale;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class RingColorSettingsScreen extends Screen {
    private final Screen parent;
    RingColorSettingsScreen(Screen parent) { super(Component.literal("Ring colours")); this.parent = parent; }

    @Override protected void init() {
        var config = HyperionOverlayClient.config;
        int x = width / 2 - 150, y = height / 2 - 70;
        addRenderableWidget(Button.builder(OverlaySettingsScreen.toggleLabel("Count-based colour", config.readyRingColor), button -> {
            config.readyRingColor = !config.readyRingColor;
            button.setMessage(OverlaySettingsScreen.toggleLabel("Count-based colour", config.readyRingColor));
        }).bounds(x, y, 300, 20).build());
        addColorBox(x + 154, y + 26, config.readyColor, value -> config.readyColor = value);
        addColorBox(x + 154, y + 52, config.ringColor, value -> config.ringColor = value);
        var threshold = new EditBox(font, x + 154, y + 78, 146, 20, Component.literal("Ready threshold"));
        threshold.setMaxLength(9);
        threshold.setValue(Integer.toString(config.readyThreshold));
        threshold.setResponder(value -> {
            boolean valid = value.matches("[0-9]{1,9}");
            threshold.setTextColor(valid ? 0xFFFFFFFF : 0xFFFF7777);
            if (valid) config.readyThreshold = Integer.parseInt(value);
        });
        addRenderableWidget(threshold);
        addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
                .bounds(x, y + 104, 300, 20).build());
    }

    private void addColorBox(int x, int y, int initial, IntConsumer setter) {
        var box = new EditBox(font, x, y, 146, 20, Component.literal("Colour (hex)"));
        box.setMaxLength(7);
        box.setValue(String.format(Locale.ROOT, "%06X", initial));
        box.setResponder(value -> {
            try {
                setter.accept(OverlayConfig.parseHexColor(value));
                box.setTextColor(0xFFFFFFFF);
            } catch (IllegalArgumentException ex) {
                box.setTextColor(0xFFFF7777);
            }
        });
        addRenderableWidget(box);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        int x = width / 2 - 150, y = height / 2 - 70;
        graphics.centeredText(font, title, width / 2, y - 20, 0xFF55EEFF);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.text(font, "Ready colour (hex)", x, y + 32, 0xFFFFFFFF);
        graphics.text(font, "Normal / not ready", x, y + 58, 0xFFFFFFFF);
        graphics.text(font, "Ready at mob count", x, y + 84, 0xFFFFFFFF);
    }
    @Override public void onClose() { minecraft.gui.setScreen(parent); }
    @Override public void removed() { HyperionOverlayClient.saveConfig(); }
    @Override public boolean isPauseScreen() { return false; }
}
