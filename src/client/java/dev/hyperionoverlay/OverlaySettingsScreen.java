package dev.hyperionoverlay;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class OverlaySettingsScreen extends Screen {
    private static final int ROW = 22;
    private static final int GAP = 6;
    private static final int ACCENT = 0xFF55EEFF;
    private static final int[] PRESETS = {
            0xFFFFFF, 0xAAAAAA, 0x555555, 0x000000, 0xFF5555, 0xFFAA00,
            0xFFFF55, 0x55FF55, 0x55FFFF, 0x55EEFF, 0x5555FF, 0xFF55FF
    };

    private enum Tab {
        RING("Ring"), HIT_PREVIEW("Hit preview"), CASTS("Casts"), COLOURS("Colours"), HUD("HUD"), DUNGEONS("Dungeons");

        final String label;
        Tab(String label) { this.label = label; }
    }

    private record Colour(String label, IntSupplier get, IntConsumer set) {}
    private interface Option { void add(int x, int y, int w); }

    private final List<Option> rows = new ArrayList<>();
    private Tab tab = Tab.RING;
    private Colour picker;
    private int left, panelWidth, top, footer, bodyTop, visibleRows, scroll;
    private int pickerX, pickerY, pickerWidth;

    public OverlaySettingsScreen() { super(Component.literal("Hyperion Overlay")); }

    @Override
    protected void init() {
        panelWidth = Math.min(420, width - 20);
        left = (width - panelWidth) / 2;
        rows.clear();
        switch (tab) {
            case RING -> ringOptions();
            case HIT_PREVIEW -> hitOptions();
            case CASTS -> castsOptions();
            case COLOURS -> colourOptions();
            case HUD -> hudOptions();
            case DUNGEONS -> rngOptions();
        }

        int tabWidth = 0;
        for (Tab item : Tab.values()) tabWidth += font.width(item.label) + 12 + GAP;
        int tabRows = panelWidth + GAP >= tabWidth ? 1 : 2;
        int header = 22 + tabRows * ROW;
        int capacity = Math.min(panelWidth < 296 ? 12 : 7, Math.max(1, (height - header - 38) / ROW));
        visibleRows = Math.min(rows.size(), capacity);
        scroll = Math.clamp(scroll, 0, rows.size() - visibleRows);
        int panelHeight = header + capacity * ROW + 30;
        top = Math.max(6, (height - panelHeight) / 2);
        bodyTop = top + header;

        if (tabRows == 1) addTabs(top + 22, 0, Tab.values().length);
        else {
            addTabs(top + 22, 0, 3);
            addTabs(top + 22 + ROW, 3, Tab.values().length - 3);
        }

        for (int i = 0; i < visibleRows; i++) {
            rows.get(scroll + i).add(left, bodyTop + i * ROW, panelWidth);
        }

        footer = bodyTop + capacity * ROW + 4;
        int actionWidth = Math.min(100, (panelWidth - 74) / 2);
        button("Reset", left, footer, actionWidth, "Restore all settings to their defaults.", this::confirmReset);
        button("Done", left + panelWidth - actionWidth, footer, actionWidth, "Save settings and return to the game.", this::onClose);
        if (visibleRows < rows.size()) {
            var up = button("↑", width / 2 - 26, footer, 24, "Scroll up.", () -> scrollBy(-1));
            var down = button("↓", width / 2 + 2, footer, 24, "Scroll down.", () -> scrollBy(1));
            up.active = scroll > 0;
            down.active = scroll + visibleRows < rows.size();
        }
        if (picker != null) {
            // Keep the settings visible behind the picker, without accepting input or tooltips.
            for (var child : List.copyOf(children())) {
                var widget = (AbstractWidget) child;
                removeWidget(widget);
                addRenderableOnly((graphics, mouseX, mouseY, delta) -> widget.extractRenderState(graphics, -1, -1, delta));
            }
            initPicker();
        }
    }

    private void addTabs(int y, int start, int count) {
        Tab[] tabs = Tab.values();
        int spare = panelWidth - (count - 1) * GAP;
        for (int i = start; i < start + count; i++) spare -= font.width(tabs[i].label) + 12;
        int x = left;
        for (int i = start; i < start + count; i++) {
            Tab item = tabs[i];
            int w = i == start + count - 1 ? left + panelWidth - x : font.width(item.label) + 12 + spare / count;
            var button = button(item.label, x, y, w, "Show " + item.label + " settings.", () -> {
                tab = item;
                scroll = 0;
                rebuildWidgets();
            });
            button.active = item != tab;
            if (item == tab) button.setMessage(Component.literal(item.label).withColor(ACCENT & 0xFFFFFF));
            x += w + GAP;
        }
    }

    private void pair(Option first, Option second) {
        if (panelWidth < 296) {
            rows.add(first);
            rows.add(second);
        } else {
            rows.add((x, y, w) -> {
                int half = (w - GAP) / 2;
                first.add(x, y, half);
                second.add(x + half + GAP, y, w - half - GAP);
            });
        }
    }

    private void ringOptions() {
        var c = HyperionOverlayClient.config;
        pair(toggle("Ring", "Display the approximate Wither Impact range ring.", () -> c.enabled, v -> c.enabled = v),
                toggle("Hypixel only", "Restrict the overlay to Hypixel servers.", () -> c.hypixelOnly, v -> c.hypixelOnly = v));
        rows.add(slider("Radius offset", "Add 0–1 blocks to the base 6-block radius.", 0, 1, 2, "", () -> c.extraRadius, v -> c.extraRadius = v));
        rows.add(slider("Opacity", "Set the ring opacity from transparent to fully opaque.", 0, 100, 0, "%", () -> c.opacity * 100, v -> c.opacity = v / 100));
        rows.add(slider("Line width", "Set the thickness of the range ring in blocks.", 0.02, 0.20, 2, "", () -> c.ringWidth, v -> c.ringWidth = v));
        rows.add(toggle("Ground to blocks", "Scan downward for the first solid block surface.", () -> c.groundToBlocks, v -> c.groundToBlocks = v));
        rows.add(toggle("Preview with any held item", "Preview the overlay without the weapon or server restrictions.", () -> HyperionOverlayClient.preview, v -> HyperionOverlayClient.preview = v));
    }

    private void hitOptions() {
        var c = HyperionOverlayClient.config;
        pair(toggle("Mob outlines", "Outline mobs within the approximate hit range.", () -> c.hitOutlines, v -> c.hitOutlines = v),
                toggle("Mob counter", "Show the number of mobs within hit range.", () -> c.hitCounter, v -> c.hitCounter = v));
        pair(toggle("Mob filter", "Only count and outline the configured mob types.", () -> c.mobFilter, v -> c.mobFilter = v),
                toggle("Mob breakdown", "Show hit counts by mob type.", () -> c.mobBreakdown, v -> c.mobBreakdown = v));
        rows.add(toggle("Ignore invisible mobs", "Exclude invisible mobs such as dungeon door bats.", () -> c.ignoreInvisibleMobs, v -> c.ignoreInvisibleMobs = v));
        rows.add((x, y, w) -> tooltip(addRenderableWidget(Button.builder(Component.literal("Outline style: " + styleLabel(c.outlineStyle)), b -> {
            var styles = OverlayConfig.OutlineStyle.values();
            c.outlineStyle = styles[(c.outlineStyle.ordinal() + 1) % styles.length];
            b.setMessage(Component.literal("Outline style: " + styleLabel(c.outlineStyle)));
        }).bounds(x, y, w, 20).build()), "Choose edges, filled faces, or both."));
        rows.add(slider("Outline thickness", "Set the box edge thickness in blocks.", 0.01, 0.20, 2, "", () -> c.outlineThickness, v -> c.outlineThickness = v));
        rows.add(slider("Fill opacity", "Set the opacity of the box faces.", 0, 100, 0, "%", () -> c.fillOpacity * 100, v -> c.fillOpacity = v / 100));
        rows.add(colour("Outline colour", "Colour of the hit preview mob outlines.", () -> c.hitOutlineColor, v -> c.hitOutlineColor = v));
    }

    private static String styleLabel(OverlayConfig.OutlineStyle style) {
        return switch (style) {
            case OUTLINE -> "Outline";
            case FILLED -> "Filled";
            case FILLED_OUTLINE -> "Filled outline";
        };
    }

    private void castsOptions() {
        var c = HyperionOverlayClient.config;
        rows.add(toggle("Casts display", "Show the estimated remaining casts using mana and item lore.", () -> c.castsDisplay, v -> c.castsDisplay = v));
        rows.add(threshold("Red warning threshold", "Display the casts counter in red at or below this count.", () -> c.castsWarningThreshold, v -> c.castsWarningThreshold = v));
    }

    private void colourOptions() {
        var c = HyperionOverlayClient.config;
        pair(colour("Ring ready", "Ring colour when the mob count reaches the ready threshold.", () -> c.readyColor, v -> c.readyColor = v),
                colour("Ring not ready", "Default ring colour when the ready threshold is not met.", () -> c.ringColor, v -> c.ringColor = v));
        rows.add(toggle("Count-based colour", "Switch the ring colour based on the mob counter.", () -> c.readyRingColor, v -> c.readyRingColor = v));
        rows.add(threshold("Ready at mob count", "Minimum number of mobs required for the ready ring colour.", () -> c.readyThreshold, v -> c.readyThreshold = v));
        pair(breakdown("Cow", () -> c.breakdownCowColor, v -> c.breakdownCowColor = v),
                breakdown("Sheep", () -> c.breakdownSheepColor, v -> c.breakdownSheepColor = v));
        pair(breakdown("Chicken", () -> c.breakdownChickenColor, v -> c.breakdownChickenColor = v),
                breakdown("Bat", () -> c.breakdownBatColor, v -> c.breakdownBatColor = v));
        pair(breakdown("Wolf", () -> c.breakdownWolfColor, v -> c.breakdownWolfColor = v),
                breakdown("Rabbit", () -> c.breakdownRabbitColor, v -> c.breakdownRabbitColor = v));
        pair(breakdown("Other", () -> c.breakdownOtherColor, v -> c.breakdownOtherColor = v),
                breakdown("Separator", () -> c.breakdownSeparatorColor, v -> c.breakdownSeparatorColor = v));
    }

    private void hudOptions() {
        rows.add((x, y, w) -> button("Open HUD editor", x, y, w,
                "Drag and resize the mob counter, breakdown, casts display and RNG meter.", () -> minecraft.gui.setScreen(new HitCounterEditor(this))));
        rows.add((x, y, w) -> button("Reset positions & scale", x, y, w,
                "Restore all HUD elements to their default positions and scales.", HitCounterEditor::resetPositions));
    }

    private void rngOptions() {
        var rng = HyperionOverlayClient.config.rng;
        pair(toggle("RNG Meter Tracker", "Read dungeon RNG meters and estimate progress after each run.", () -> rng.enabled, v -> rng.enabled = v),
                toggle("RNG HUD", "Show the selected RNG drop, progress bar and estimated runs.", () -> rng.hud, v -> rng.hud = v));
        pair(toggle("Only in dungeons", "When off, show the last dungeon floor played.", () -> rng.dungeonOnly, v -> rng.dungeonOnly = v),
                toggle("Run chat message", "Display a local RNG summary when the dungeon ends.", () -> rng.chat, v -> rng.chat = v));
        pair(toggle("Full-meter sound", "Play a sound when a run ends with a full RNG meter.", () -> rng.fullSound, v -> rng.fullSound = v),
                toggle("RNG debug logging", "Log RNG menu tooltips and Hypixel system chat to latest.log.", () -> rng.debug, v -> rng.debug = v));
        rows.add((x, y, w) -> {
            String tip = "Score to use until you have completed runs on this floor.";
            addRenderableOnly((graphics, mouseX, mouseY, delta) -> graphics.text(font, "Default score per run", x + 4, y + 6, 0xFFFFFFFF));
            var field = new NumberField(x + w - 70, y, 70, "Default score per run", 1, Integer.MAX_VALUE, 0,
                    () -> rng.defaultScore, value -> rng.defaultScore = (int) value);
            tooltip(addRenderableWidget(field), tip);
        });
        rngTemplate("Normal message", () -> rng.normalMessage, v -> rng.normalMessage = v, RngSettings.NORMAL_MESSAGE, false);
        rngTemplate("Full message", () -> rng.fullMessage, v -> rng.fullMessage = v, RngSettings.FULL_MESSAGE, true);
        rngTemplate("Claim message", () -> rng.claimMessage, v -> rng.claimMessage = v, RngSettings.CLAIM_MESSAGE, false);
        pair(toggle("Drop title", "Show a title when the selected drop appears.", () -> rng.dropTitle, v -> rng.dropTitle = v),
                toggle("Drop sound", "Play a level-up sound when the selected drop appears.", () -> rng.dropSound, v -> rng.dropSound = v));
        rows.add((x, y, w) -> {
            addRenderableOnly((graphics, mouseX, mouseY, delta) -> graphics.text(font, "Title duration (seconds)", x + 4, y + 6, 0xFFFFFFFF));
            tooltip(addRenderableWidget(new NumberField(x + w - 70, y, 70, "Title duration", 1, 60, 0,
                    () -> rng.dropTitleSeconds, value -> rng.dropTitleSeconds = (int) value)), "Set the title duration from 1 to 60 seconds.");
        });
        titleTemplate("Title format", () -> rng.dropTitleText, value -> rng.dropTitleText = value);
        titleTemplate("Subtitle format", () -> rng.dropSubtitleText, value -> rng.dropSubtitleText = value);
        rows.add((x, y, w) -> button("Test title", x, y, w, "Preview using the current floor's selected item.", RngMeterTracker::previewDropTitle));
        rows.add((x, y, w) -> button("Reset RNG data for this profile", x, y, w,
                "Delete saved RNG progress and score history for the active SkyBlock profile.", this::confirmRngReset));
    }

    private void titleTemplate(String label, Supplier<String> get, Consumer<String> set) {
        rows.add((x, y, w) -> {
            int labelWidth = Math.min(w / 2, font.width(label) + 12);
            addRenderableOnly((graphics, mouseX, mouseY, delta) -> graphics.text(font, label, x + 4, y + 6, 0xFFFFFFFF));
            var field = new EditBox(font, x + labelWidth, y, w - labelWidth, 20, Component.literal(label));
            field.setMaxLength(1024);
            field.setValue(get.get());
            field.setResponder(set);
            tooltip(addRenderableWidget(field), "Use %ITEM% and %FLOOR% placeholders and & colour codes.");
        });
    }

    private void rngTemplate(String label, Supplier<String> get, Consumer<String> set, String defaultValue, boolean full) {
        rows.add((x, y, w) -> addRenderableOnly((graphics, mouseX, mouseY, delta) ->
                graphics.text(font, label, x + 4, y + 6, 0xFFFFFFFF)));
        rows.add((x, y, w) -> {
            int resetWidth = font.width("Reset to default") + 12;
            int previewWidth = font.width("Preview") + 12;
            int fieldWidth = w - resetWidth - previewWidth - GAP * 2;
            var field = new EditBox(font, x, y, fieldWidth, 20, Component.literal(label));
            field.setMaxLength(4096);
            field.setValue(get.get());
            field.setResponder(set);
            tooltip(addRenderableWidget(field), "Placeholders: {floor}, {item}, {current}, {required}, {percent}, {gained}, {runs}. Use & colour codes. Empty disables this message.");
            button("Reset to default", x + fieldWidth + GAP, y, resetWidth, "Restore the default " + label.toLowerCase(Locale.ROOT) + ".", () -> field.setValue(defaultValue));
            button("Preview", x + w - previewWidth, y, previewWidth, "Print an example locally in chat.", () -> RngMeterTracker.preview(get.get(), full));
        });
    }

    private void confirmRngReset() {
        String profile = RngMeterTracker.profileId();
        minecraft.gui.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) RngMeterTracker.resetProfile(profile);
            minecraft.gui.setScreen(this);
        }, Component.literal("Reset RNG data for this profile?"), Component.literal("Delete all saved RNG meter data for " + profile + "?")));
    }

    private Option toggle(String label, String tip, BooleanSupplier get, Consumer<Boolean> set) {
        return (x, y, w) -> {
            var button = addRenderableWidget(Button.builder(toggleLabel(label, get.getAsBoolean()), b -> {
                set.accept(!get.getAsBoolean());
                b.setMessage(toggleLabel(label, get.getAsBoolean()));
            }).bounds(x, y, w, 20).build());
            tooltip(button, tip);
        };
    }

    private static Component toggleLabel(String label, boolean enabled) {
        return Component.literal(label + ": ").append(Component.literal(enabled ? "ON" : "OFF")
                .withColor(enabled ? 0x55FF55 : 0xFF7777));
    }

    private Option slider(String label, String tip, double min, double max, int decimals, String suffix,
                          DoubleSupplier get, DoubleConsumer set) {
        return (x, y, w) -> {
            int fieldWidth = 54;
            var slider = new SettingSlider(x, y, w - fieldWidth - GAP, label, suffix, min, max, decimals, get.getAsDouble(), set);
            var field = new NumberField(x + w - fieldWidth, y, fieldWidth, label, min, max, decimals, get, slider::setActual);
            slider.field = field;
            tooltip(addRenderableWidget(slider), tip);
            tooltip(addRenderableWidget(field), tip + " Type a value and press Enter or click away.");
        };
    }

    private Option threshold(String label, String tip, IntSupplier get, IntConsumer set) {
        return (x, y, w) -> {
            int fieldWidth = 62, stepWidth = 22;
            int fieldX = x + w - stepWidth - GAP - fieldWidth;
            var field = new NumberField(fieldX, y, fieldWidth, label, 0, Integer.MAX_VALUE, 0, get::getAsInt, v -> set.accept((int) v));
            int minusX = fieldX - GAP - stepWidth;
            addRenderableOnly((graphics, mouseX, mouseY, delta) -> {
                graphics.text(font, label, x + 4, y + 6, 0xFFFFFFFF);
                if (picker == null && mouseX >= x && mouseX < minusX && mouseY >= y && mouseY < y + 20)
                    graphics.setTooltipForNextFrame(Component.literal(tip), mouseX, mouseY);
            });
            button("−", minusX, y, stepWidth, tip, () -> field.adjust(-1));
            tooltip(addRenderableWidget(field), tip);
            button("+", x + w - stepWidth, y, stepWidth, tip, () -> field.adjust(1));
        };
    }

    private Option breakdown(String label, IntSupplier get, IntConsumer set) {
        return colour(label, "Colour of the " + label.toLowerCase(Locale.ROOT) + " text in the mob breakdown.", get, set);
    }

    private Option colour(String label, String tip, IntSupplier get, IntConsumer set) {
        var item = new Colour(label, get, set);
        return (x, y, w) -> tooltip(addRenderableWidget(new SwatchButton(x, y, w, label, get, false, b -> {
            picker = item;
            rebuildWidgets();
        })), tip + " Click to choose a preset or enter a hex colour.");
    }

    private void initPicker() {
        pickerWidth = Math.min(220, width - 20);
        pickerX = (width - pickerWidth) / 2;
        pickerY = Math.max(4, (height - 130) / 2);
        int columns = 6;
        int size = (pickerWidth - (columns - 1) * GAP) / columns;
        int paletteY = pickerY + 22;
        addRenderableOnly((graphics, mouseX, mouseY, delta) -> {
            graphics.nextStratum();
            graphics.fill(0, 0, width, height, 0x99000000);
            graphics.fill(pickerX - 8, pickerY - 8, pickerX + pickerWidth + 8, pickerY + 126, 0xFF192028);
            graphics.outline(pickerX - 8, pickerY - 8, pickerWidth + 16, 134, 0xFF455760);
            String label = picker.label();
            graphics.centeredText(font, label.endsWith("colour") ? label : label + " colour", width / 2, pickerY + 3, ACCENT);
        });

        var hex = new EditBox(font, pickerX + 34, paletteY + 2 * ROW, pickerWidth - 72, 20, Component.literal("Hex colour"));
        hex.setMaxLength(7);
        hex.setValue(hexColor(picker.get().getAsInt()));
        hex.setResponder(value -> {
            try {
                picker.set().accept(OverlayConfig.parseHexColor(value));
                hex.setTextColor(0xFFFFFFFF);
            } catch (IllegalArgumentException ex) {
                hex.setTextColor(0xFFFF7777);
            }
        });

        for (int i = 0; i < PRESETS.length; i++) {
            int color = PRESETS[i];
            int x = pickerX + (i % columns) * (size + GAP);
            int y = paletteY + (i / columns) * ROW;
            tooltip(addRenderableWidget(new SwatchButton(x, y, size, hexColor(color), () -> color, true,
                    b -> hex.setValue(hexColor(color)))), hexColor(color));
        }
        addRenderableOnly((graphics, mouseX, mouseY, delta) -> {
            int y = paletteY + 2 * ROW;
            graphics.text(font, "Hex", pickerX + 4, y + 6, 0xFFFFFFFF);
            int x = pickerX + pickerWidth - 30;
            graphics.fill(x, y + 2, x + 30, y + 18, 0xFF000000 | picker.get().getAsInt());
            graphics.outline(x, y + 2, 30, 16, 0xFFAAAAAA);
        });
        tooltip(addRenderableWidget(hex), "Use six hex digits, optionally preceded by #. Valid colours apply immediately.");
        button("Done", pickerX, paletteY + 3 * ROW + 4, pickerWidth, "Return to " + tab.label + " settings.", this::closePicker);
    }

    private void closePicker() {
        picker = null;
        rebuildWidgets();
    }

    private void confirmReset() {
        minecraft.gui.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) {
                HyperionOverlayClient.config = new OverlayConfig();
                HyperionOverlayClient.preview = false;
            }
            minecraft.gui.setScreen(this);
        }, Component.literal("Reset all settings?"), Component.literal("Restore every tab, HUD position and colour to its default?")));
    }

    private Button button(String label, int x, int y, int w, String tip, Runnable action) {
        return tooltip(addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, w, 20).build()), tip);
    }

    private static <T extends AbstractWidget> T tooltip(T widget, String text) {
        widget.setTooltip(Tooltip.create(Component.literal(text)));
        return widget;
    }

    private void scrollBy(int amount) {
        int next = Math.clamp(scroll + amount, 0, rows.size() - visibleRows);
        if (next != scroll) {
            scroll = next;
            rebuildWidgets();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (picker == null && visibleRows < rows.size() && vertical != 0) {
            scrollBy(vertical > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (getFocused() instanceof NumberField field && !field.isMouseOver(event.x(), event.y())) clearFocus();
        boolean handled = super.mouseClicked(event, doubleClick);
        if (getFocused() != null && !children().contains(getFocused())) clearFocus();
        return handled;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(left - 6, top - 6, left + panelWidth + 6, footer + 26, 0xE6192028);
        graphics.outline(left - 6, top - 6, panelWidth + 12, footer - top + 32, 0xFF455760);
        graphics.centeredText(font, title, width / 2, top + 4, ACCENT);
        graphics.horizontalLine(left, left + panelWidth - 1, bodyTop - 4, 0xFF455760);
        graphics.horizontalLine(left, left + panelWidth - 1, footer - 5, 0xFF455760);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        RngMeterTracker.drawDropTitle(graphics);
    }

    @Override
    public void onClose() {
        if (picker != null) closePicker();
        else {
            clearFocus();
            minecraft.gui.setScreen(null);
        }
    }

    @Override
    public void removed() {
        clearFocus();
        HyperionOverlayClient.saveConfig();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private static String format(double value, int decimals) {
        return String.format(Locale.ROOT, "%." + decimals + "f", value);
    }

    private static String hexColor(int value) {
        return String.format(Locale.ROOT, "#%06X", value);
    }

    private static double rounded(double value, int decimals) {
        double scale = Math.pow(10, decimals);
        return Math.round(value * scale) / scale;
    }

    private final class NumberField extends EditBox {
        private final double min, max;
        private final int decimals;
        private final DoubleSupplier get;
        private final DoubleConsumer set;
        private long invalidUntil;

        NumberField(int x, int y, int w, String label, double min, double max, int decimals, DoubleSupplier get, DoubleConsumer set) {
            super(font, x, y, w, 20, Component.literal(label));
            this.min = min;
            this.max = max;
            this.decimals = decimals;
            this.get = get;
            this.set = set;
            setMaxLength(24);
            setCentered(true);
            refresh();
        }

        void refresh() { setValue(format(get.getAsDouble(), decimals)); }

        void commit() {
            if (getValue().equals(format(get.getAsDouble(), decimals))) return;
            boolean invalid;
            try {
                double number = Double.parseDouble(getValue().trim());
                if (!Double.isFinite(number)) throw new NumberFormatException();
                invalid = number < min || number > max;
                set.accept(rounded(Math.clamp(number, min, max), decimals));
            } catch (NumberFormatException ex) {
                invalid = true;
            }
            refresh();
            if (invalid) invalidUntil = System.nanoTime() + 900_000_000L;
        }

        void adjust(int delta) {
            commit();
            set.accept(Math.clamp(get.getAsDouble() + delta, min, max));
            refresh();
        }

        @Override
        public void setFocused(boolean focused) {
            if (!focused && isFocused()) commit();
            super.setFocused(focused);
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (isFocused() && (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)) {
                commit();
                return true;
            }
            return super.keyPressed(event);
        }

        @Override
        public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            boolean invalid = System.nanoTime() < invalidUntil;
            setTextColor(invalid ? 0xFFFF7777 : 0xFFFFFFFF);
            super.extractWidgetRenderState(graphics, mouseX, mouseY, delta);
            if (invalid) graphics.outline(getX(), getY(), getWidth(), getHeight(), 0xFFFF5555);
        }
    }

    private static final class SettingSlider extends AbstractSliderButton {
        private final String label, suffix;
        private final double min, max;
        private final int decimals;
        private final DoubleConsumer setter;
        private NumberField field;

        SettingSlider(int x, int y, int w, String label, String suffix, double min, double max, int decimals,
                      double initial, DoubleConsumer setter) {
            super(x, y, w, 20, Component.empty(), (initial - min) / (max - min));
            this.label = label;
            this.suffix = suffix;
            this.min = min;
            this.max = max;
            this.decimals = decimals;
            this.setter = setter;
            updateMessage();
        }

        private double actual() { return rounded(min + value * (max - min), decimals); }

        void setActual(double actual) {
            value = (actual - min) / (max - min);
            applyValue();
            updateMessage();
        }

        @Override
        protected void setValue(double normalized) {
            setActual(rounded(min + Math.clamp(normalized, 0, 1) * (max - min), decimals));
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (canChangeValue && (event.isLeft() || event.isRight())) {
                double step = Math.pow(10, -decimals);
                setActual(rounded(Math.clamp(actual() + (event.isRight() ? step : -step), min, max), decimals));
                return true;
            }
            return super.keyPressed(event);
        }

        @Override
        protected void updateMessage() { setMessage(Component.literal(label + ": " + format(actual(), decimals) + suffix)); }

        @Override
        protected void applyValue() {
            setter.accept(actual());
            if (field != null) field.refresh();
        }
    }

    private final class SwatchButton extends Button {
        private final IntSupplier color;
        private final boolean preset;

        SwatchButton(int x, int y, int w, String label, IntSupplier color, boolean preset, OnPress onPress) {
            super(x, y, w, 20, Component.literal(label), onPress, DEFAULT_NARRATION);
            this.color = color;
            this.preset = preset;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            int x = getX(), y = getY(), w = getWidth();
            graphics.fill(x, y, x + w, y + 20, isHoveredOrFocused() ? 0xFF35454F : 0xFF242D35);
            graphics.outline(x, y, w, 20, isHoveredOrFocused() ? 0xFFFFFFFF : 0xFF687780);
            int swatchX = preset ? x + 3 : x + w - 32;
            graphics.fill(swatchX, y + 3, x + w - 3, y + 17, 0xFF000000 | color.getAsInt());
            graphics.outline(swatchX, y + 3, x + w - 3 - swatchX, 14, 0xFFAAAAAA);
            if (!preset) graphics.text(font, getMessage(), x + 6, y + 6, 0xFFFFFFFF);
        }
    }
}
