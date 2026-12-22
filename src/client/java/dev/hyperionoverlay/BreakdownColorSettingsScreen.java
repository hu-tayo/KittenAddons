package dev.hyperionoverlay;

import java.util.Locale;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class BreakdownColorSettingsScreen extends Screen {
    private final Screen parent;
    private static final String[] LABELS = {"Cow", "Sheep", "Chicken", "Bat", "Wolf", "Rabbit", "Other", "Separator"};

    BreakdownColorSettingsScreen(Screen parent) {
        super(Component.literal("Mob breakdown colours"));
        this.parent = parent;
    }

    @Override protected void init() {
        var c = HyperionOverlayClient.config;
        int x = width / 2 - 150, y = height / 2 - 65;
        int[] colors = {c.breakdownCowColor, c.breakdownSheepColor, c.breakdownChickenColor,
                c.breakdownBatColor, c.breakdownWolfColor, c.breakdownRabbitColor,
                c.breakdownOtherColor, c.breakdownSeparatorColor};
        IntConsumer[] setters = {v -> c.breakdownCowColor = v, v -> c.breakdownSheepColor = v,
                v -> c.breakdownChickenColor = v, v -> c.breakdownBatColor = v,
                v -> c.breakdownWolfColor = v, v -> c.breakdownRabbitColor = v,
                v -> c.breakdownOtherColor = v, v -> c.breakdownSeparatorColor = v};
        for (int i = 0; i < LABELS.length; i++) {
            var box = new EditBox(font, x + (i % 2) * 154 + 68, y + (i / 2) * 26, 78, 20,
                    Component.literal(LABELS[i] + " colour (hex)"));
            box.setMaxLength(7);
            box.setValue(String.format(Locale.ROOT, "%06X", colors[i]));
            IntConsumer setter = setters[i];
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
        addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
                .bounds(x, y + 110, 300, 20).build());
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        int x = width / 2 - 150, y = height / 2 - 65;
        graphics.centeredText(font, title, width / 2, y - 20, 0xFF55EEFF);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        for (int i = 0; i < LABELS.length; i++)
            graphics.text(font, LABELS[i], x + (i % 2) * 154, y + (i / 2) * 26 + 6, 0xFFFFFFFF);
    }

    @Override public void onClose() { minecraft.gui.setScreen(parent); }
    @Override public void removed() { HyperionOverlayClient.saveConfig(); }
    @Override public boolean isPauseScreen() { return false; }
}
