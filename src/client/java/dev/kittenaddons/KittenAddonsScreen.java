package dev.kittenaddons;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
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

public final class KittenAddonsScreen extends Screen {
    private static final int ROW = 28;
    private static final int GAP = 6;
    private static int accent() { return 0xFF000000 | KittenAddonsClient.config.accentColor; }
    private static final int[] PRESETS = {
            0xFFFFFF, 0xAAAAAA, 0x555555, 0x000000, 0xFF5555, 0xFFAA00,
            0xFFFF55, 0x55FF55, 0x55FFFF, 0x55EEFF, 0x5555FF, 0xFF55FF
    };

    private record Colour(String label, IntSupplier get, IntConsumer set, int[] presets) {}
    private interface Row { void add(int x, int y, int width); }
    private final List<Row> rows = new ArrayList<>();
    private final java.util.Set<String> expanded = new java.util.HashSet<>();
    private String category = "Dungeons", query = "";
    private EditBox search;
    private boolean restoringSearch;
    private net.minecraft.client.KeyMapping capturingKey;
    private Colour picker;
    private int left, panelWidth, top, footer, bodyTop, visibleRows, scroll, bodyX, bodyWidth;
    private int pickerX, pickerY, pickerWidth;

    public KittenAddonsScreen() { super(Component.literal("KittenAddons")); }

    @Override
    protected void init() {
        panelWidth = Math.min(590, width - 16);
        left = (width - panelWidth) / 2;
        int panelHeight = Math.min(356, height - 12);
        top = (height - panelHeight) / 2;
        footer = top + panelHeight - 30;
        bodyTop = top + 42;
        int sidebar = Math.min(104, Math.max(82, panelWidth / 5));
        bodyX = left + sidebar + 10;
        bodyWidth = panelWidth - sidebar - 22;
        var modules = Modules.create();
        rows.clear();

        String term = query.toLowerCase(Locale.ROOT).trim();
        var appearance = Modules.appearance().stream()
                .filter(option -> matches(term, option.info().name(), option.info().description(), option.info().section())).toList();
        if ((category.equals("Appearance") || !term.isEmpty()) && !appearance.isEmpty()) {
            String preceding = "";
            for (var item : appearance) {
                if (!item.info().section().equals(preceding)) {
                    preceding = item.info().section();
                    rows.add(sectionRow(preceding));
                }
                addSettingRows(item);
            }
        }
        if (!category.equals("Appearance") || !query.isBlank()) {
            for (var module : modules) {
                if (!category.equals(module.category) && term.isEmpty()) continue;
                boolean matchModule = matches(term, module.name, module.category);
                var matching = module.settings.stream().filter(option -> matchModule ||
                        matches(term, option.info().name(), option.info().description(), option.info().section())).toList();
                if (matching.isEmpty()) {
                    if (!matches(term, module.description)) continue;
                    matching = module.settings;
                }
                rows.add((x, y, w) -> moduleCard(module, x, y, w));
                if (expanded.contains(module.name) || !term.isEmpty()) {
                    String previous = "";
                    for (var option : matching) {
                        if (!option.info().section().equals(previous)) {
                            previous = option.info().section();
                            rows.add(sectionRow(previous));
                        }
                        addSettingRows(option);
                    }
                }
            }
        }
        if (rows.isEmpty()) rows.add(sectionRow("No matching settings"));
        int capacity = Math.max(1, (footer - bodyTop - 6) / ROW);
        visibleRows = Math.min(rows.size(), capacity);
        scroll = Math.clamp(scroll, 0, rows.size() - visibleRows);

        int searchX = bodyX, searchWidth = Math.max(40, bodyWidth);
        search = new EditBox(font, searchX, top + 10, searchWidth, 20, Component.literal("Search"));
        search.setHint(Component.literal("Search modules and settings"));
        search.setMaxLength(128);
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            scroll = 0;
            restoringSearch = true;
        });
        addRenderableWidget(search);

        var categories = new java.util.LinkedHashSet<String>();
        modules.forEach(module -> categories.add(module.category));
        categories.add("Appearance");
        int y = bodyTop;
        for (String item : categories) {
            var categoryButton = button(item, left + 7, y, sidebar - 7, "Show " + item + " settings.", () -> {
                category = item;
                query = "";
                scroll = 0;
                rebuildWidgets();
            });
            if (category.equals(item)) ((CardButton) categoryButton).selected = true;
            y += ROW;
        }
        for (int i = 0; i < visibleRows; i++) rows.get(scroll + i).add(bodyX, bodyTop + i * ROW, bodyWidth);
        button("Reset", left + 7, footer, sidebar - 7, "Restore all settings to their defaults.", this::confirmReset);
        int actionWidth = Math.min(76, bodyWidth / 3);
        button("Done", bodyX + bodyWidth - actionWidth, footer, actionWidth, "Save settings and return to the game.", this::onClose);
        if (visibleRows < rows.size()) {
            button("↑", bodyX, footer, 24, "Scroll up.", () -> scrollBy(-1)).active = scroll > 0;
            button("↓", bodyX + 30, footer, 24, "Scroll down.", () -> scrollBy(1)).active = scroll + visibleRows < rows.size();
        }
        if (picker != null) {
            for (var child : List.copyOf(children())) {
                var widget = (AbstractWidget) child;
                removeWidget(widget);
                addRenderableOnly((graphics, mouseX, mouseY, delta) -> widget.extractRenderState(graphics, -1, -1, delta));
            }
            initPicker();
        }
    }

    @Override
    public void tick() {
        if (restoringSearch) {
            restoringSearch = false;
            int cursor = search.getCursorPosition();
            rebuildWidgets();
            setFocused(search);
            search.setCursorPosition(cursor);
        }
    }

    private static boolean matches(String term, String... values) {
        for (String value : values) if (value.toLowerCase(Locale.ROOT).contains(term)) return true;
        return false;
    }

    private Row sectionRow(String label) {
        return (x, y, w) -> addRenderableOnly((graphics, mouseX, mouseY, delta) -> {
            graphics.text(font, label, x + 4, y + 7, accent());
            int line = x + font.width(label) + 12;
            if (line < x + w) graphics.horizontalLine(line, x + w - 1, y + 11, 0xFF343C4C);
        });
    }

    private void moduleCard(Module module, int x, int y, int w) {
        var card = new CardButton(x, y, w - 48, 26, module.name, module.description, () -> {
            if (!expanded.add(module.name)) expanded.remove(module.name);
            rebuildWidgets();
        });
        card.expandedCard = expanded.contains(module.name) || !query.isBlank();
        tooltip(addRenderableWidget(card), module.description + ". Click to expand settings.");
        tooltip(addRenderableWidget(new ToggleButton(x + w - 44, y + 3, 44, "Toggle " + module.name, module.enabled, module.setEnabled)), "Enable or disable " + module.name + ".");
    }

    private void addSettingRows(Module.Setting option) {
        String label = option.info().name(), tip = option.info().description();
        switch (option) {
            case Module.Toggle item -> rows.add((x, y, w) -> tooltip(addRenderableWidget(
                    new ToggleButton(x, y, w, label, item.get(), item.set())), tip));
            case Module.Slider item -> rows.add(slider(label, tip, item));
            case Module.Number item -> rows.add(number(label, tip, item));
            case Module.Colour item -> rows.add((x, y, w) -> tooltip(addRenderableWidget(
                    new SwatchButton(x, y, w, label, item.get(), false, b -> {
                        picker = new Colour(label, item.get(), item.set(), item.presets() == null ? PRESETS : item.presets());
                        rebuildWidgets();
                    })), tip + " Click to choose a preset or enter a hex colour."));
            case Module.Text item -> rows.add(text(label, tip, item));
            case Module.Keybind item -> rows.add((x, y, w) ->
                    button(label + ": " + item.get().get().getTranslatedKeyMessage().getString(), x, y, w, tip, () -> {
                        capturingKey = item.get().get();
                        rebuildWidgets();
                    }));
            case Module.Action item -> rows.add((x, y, w) -> tooltip(addRenderableWidget(
                    new CardButton(x, y, w, 20, item.label().get(), "", () -> {
                        item.run().accept(this);
                        if (minecraft.gui.screen() == this) rebuildWidgets();
                    })), tip));
            case Module.Template item -> {
                rows.add((x, y, w) -> addRenderableOnly((graphics, mouseX, mouseY, delta) ->
                        graphics.text(font, label, x + 4, y + 6, 0xFFE8F0FC)));
                rows.add(template(label, tip, item));
            }
        }
    }

    private Row text(String label, String tip, Module.Text item) {
        return (x, y, w) -> {
            int labelWidth = Math.min(w / 2, font.width(label) + 12);
            addRenderableOnly((graphics, mouseX, mouseY, delta) -> graphics.text(font,
                    font.plainSubstrByWidth(label, labelWidth - 6), x + 4, y + 6, 0xFFE8F0FC));
            var field = new EditBox(font, x + labelWidth, y, w - labelWidth, 20, Component.literal(label));
            field.setMaxLength(item.limit());
            field.setValue(item.get().get());
            field.setResponder(item.set());
            tooltip(addRenderableWidget(field), tip);
        };
    }

    private Row template(String label, String tip, Module.Template item) {
        return (x, y, w) -> {
            int resetWidth = Math.min(font.width("Reset to default") + 12, w / 3);
            int previewWidth = Math.min(font.width("Preview") + 12, w / 3);
            int fieldWidth = w - resetWidth - previewWidth - GAP * 2;
            var field = new EditBox(font, x, y, fieldWidth, 20, Component.literal(label));
            field.setMaxLength(4096);
            field.setValue(item.get().get());
            field.setResponder(item.set());
            tooltip(addRenderableWidget(field), tip);
            button("Reset to default", x + fieldWidth + GAP, y, resetWidth,
                    "Restore the default " + label.toLowerCase(Locale.ROOT) + ".", () -> field.setValue(item.defaultValue()));
            button("Preview", x + w - previewWidth, y, previewWidth, "Print an example locally in chat.", item.preview());
        };
    }

    private Row slider(String label, String tip, Module.Slider item) {
        return (x, y, w) -> {
            int fieldWidth = 54;
            var slider = new SettingSlider(x, y, w - fieldWidth - GAP, label, item.suffix(),
                    item.min(), item.max(), item.decimals(), item.get().getAsDouble(), item.set());
            var field = new NumberField(x + w - fieldWidth, y, fieldWidth, label,
                    item.min(), item.max(), item.decimals(), item.get(), slider::setActual);
            slider.field = field;
            tooltip(addRenderableWidget(slider), tip);
            tooltip(addRenderableWidget(field), tip + " Type a value and press Enter or click away.");
        };
    }

    private Row number(String label, String tip, Module.Number item) {
        return (x, y, w) -> {
            int fieldWidth = item.steps() ? 52 : 70, stepWidth = 22;
            int fieldX = x + w - fieldWidth - (item.steps() ? stepWidth + GAP : 0);
            var field = new NumberField(fieldX, y, fieldWidth, label, item.min(), item.max(), 0,
                    item.get()::getAsInt, v -> item.set().accept((int) v));
            int labelEnd = fieldX - GAP - (item.steps() ? stepWidth + GAP : 0);
            addRenderableOnly((graphics, mouseX, mouseY, delta) -> {
                graphics.text(font, font.plainSubstrByWidth(label, Math.max(0, labelEnd - x - 7)), x + 4, y + 6, 0xFFE8F0FC);
                if (picker == null && mouseX >= x && mouseX < labelEnd && mouseY >= y && mouseY < y + 20)
                    graphics.setTooltipForNextFrame(Component.literal(tip), mouseX, mouseY);
            });
            if (item.steps()) {
                button("−", fieldX - GAP - stepWidth, y, stepWidth, tip, () -> field.adjust(-1));
                button("+", x + w - stepWidth, y, stepWidth, tip, () -> field.adjust(1));
            }
            tooltip(addRenderableWidget(field), tip);
        };
    }

    private void initPicker() {
        pickerWidth = Math.min(220, width - 20);
        pickerX = (width - pickerWidth) / 2;
        pickerY = Math.max(4, (height - 130) / 2);
        int columns = 6;
        int size = (pickerWidth - (columns - 1) * GAP) / columns;
        int paletteY = pickerY + 22;
        int pitch = 22;
        addRenderableOnly((graphics, mouseX, mouseY, delta) -> {
            graphics.nextStratum();
            graphics.fill(0, 0, width, height, 0x99000000);
            roundedRect(graphics, pickerX - 8, pickerY - 8, pickerWidth + 16, 126, 6, 0xFF192028);
            String label = picker.label();
            graphics.centeredText(font, label.endsWith("colour") ? label : label + " colour", width / 2, pickerY + 3, accent());
        });

        var hex = new EditBox(font, pickerX + 34, paletteY + 2 * pitch, pickerWidth - 72, 20, Component.literal("Hex colour"));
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

        for (int i = 0; i < picker.presets().length; i++) {
            int color = picker.presets()[i];
            int x = pickerX + (i % columns) * (size + GAP);
            int y = paletteY + (i / columns) * pitch;
            tooltip(addRenderableWidget(new SwatchButton(x, y, size, hexColor(color), () -> color, true,
                    b -> hex.setValue(hexColor(color)))), hexColor(color));
        }
        addRenderableOnly((graphics, mouseX, mouseY, delta) -> {
            int y = paletteY + 2 * pitch;
            graphics.text(font, "Hex", pickerX + 4, y + 6, 0xFFFFFFFF);
            int x = pickerX + pickerWidth - 30;
            graphics.fill(x, y + 2, x + 30, y + 18, 0xFF000000 | picker.get().getAsInt());
            graphics.outline(x, y + 2, 30, 16, 0xFFAAAAAA);
        });
        tooltip(addRenderableWidget(hex), "Use six hex digits, optionally preceded by #. Valid colours apply immediately.");
        button("Done", pickerX, paletteY + 3 * pitch + 4, pickerWidth, "Return to settings.", this::closePicker);
    }

    private void closePicker() {
        picker = null;
        rebuildWidgets();
    }

    private void confirmReset() {
        minecraft.gui.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) {
                KittenAddonsClient.config = new OverlayConfig();
                KittenAddonsClient.preview = false;
            }
            minecraft.gui.setScreen(this);
        }, Component.literal("Reset all settings?"), Component.literal("Restore every module, HUD position and colour to its default?")));
    }

    private Button button(String label, int x, int y, int w, String tip, Runnable action) {
        return tooltip(addRenderableWidget(new CardButton(x, y, w, 20, label, "", action)), tip);
    }

    private static <T extends AbstractWidget> T tooltip(T widget, String text) {
        widget.setTooltip(Tooltip.create(Component.literal(text)));
        return widget;
    }

    private void scrollBy(int amount) {
        int next = Math.clamp(scroll + amount, 0, rows.size() - visibleRows);
        if (next != scroll) {
            clearFocus();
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
    public boolean keyPressed(KeyEvent event) {
        if (capturingKey != null) {
            if (event.key() != GLFW.GLFW_KEY_ESCAPE) {
                capturingKey.setKey(event.key() == GLFW.GLFW_KEY_BACKSPACE
                        ? com.mojang.blaze3d.platform.InputConstants.UNKNOWN
                        : com.mojang.blaze3d.platform.InputConstants.getKey(event));
                net.minecraft.client.KeyMapping.resetMapping();
                minecraft.options.save();
            }
            capturingKey = null;
            rebuildWidgets();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        roundedRect(graphics, left, top, panelWidth, footer - top + 26, 7, 0xE9171C27);
        roundedRect(graphics, left + 4, top + 4, bodyX - left - 9, footer - top + 18, 5, 0xD91E2634);
        graphics.text(font, title, left + 9, top + 10, accent());
        graphics.text(font, "v2.2.8", left + 9, top + 23, 0xFF9CA9BE);
        graphics.horizontalLine(bodyX, bodyX + bodyWidth - 1, bodyTop - 6, 0xFF343C4C);
        if (visibleRows < rows.size()) {
            int h = footer - bodyTop - 8;
            int thumb = Math.max(8, h * visibleRows / rows.size());
            int offset = (h - thumb) * scroll / (rows.size() - visibleRows);
            roundedRect(graphics, bodyX + bodyWidth + 4, bodyTop, 3, h, 1, 0xFF343C4C);
            roundedRect(graphics, bodyX + bodyWidth + 4, bodyTop + offset, 3, thumb, 1, accent());
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        if (capturingKey != null) graphics.centeredText(font, "Press a key (Esc cancels, Backspace unbinds)", width / 2, footer - 10, accent());
        RngMeterTracker.drawDropTitle(graphics);
    }

    private static void roundedRect(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int radius, int color) {
        graphics.fill(x + radius, y, x + w - radius, y + h, color);
        for (int i = 0; i < radius; i++) {
            int inset = radius - (int) Math.sqrt(radius * radius - (radius - i - 0.5) * (radius - i - 0.5));
            graphics.fill(x + inset, y + i, x + radius, y + i + 1, color);
            graphics.fill(x + w - radius, y + i, x + w - inset, y + i + 1, color);
            graphics.fill(x + inset, y + h - i - 1, x + radius, y + h - i, color);
            graphics.fill(x + w - radius, y + h - i - 1, x + w - inset, y + h - i, color);
        }
        graphics.fill(x, y + radius, x + radius, y + h - radius, color);
        graphics.fill(x + w - radius, y + radius, x + w, y + h - radius, color);
    }

    private static int blend(int from, int to, float amount) {
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int a = from >>> shift & 255, b = to >>> shift & 255;
            result |= Math.round(a + (b - a) * amount) << shift;
        }
        return result;
    }

    private class CardButton extends Button {
        private final String description;
        private float hover;
        private boolean selected, expandedCard;

        CardButton(int x, int y, int w, int h, String name, String description, Runnable action) {
            super(x, y, w, h, Component.literal(name), b -> action.run(), DEFAULT_NARRATION);
            this.description = description;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            hover += ((isHoveredOrFocused() ? 1 : 0) - hover) * 0.22f;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            roundedRect(graphics, x, y, w, h, 4, blend(selected ? 0xFF355063 : 0xFF293242, 0xFF40556A, hover));
            int iconWidth = description.isEmpty() ? 0 : 12;
            String name = font.plainSubstrByWidth(getMessage().getString(), w - 12 - iconWidth);
            graphics.text(font, name, x + 6, y + (description.isEmpty() ? 6 : 3),
                    !active ? 0xFF8592A6 : selected || expandedCard ? accent() : 0xFFE8F0FC);
            if (!description.isEmpty()) {
                graphics.text(font, font.plainSubstrByWidth(description, w - 12), x + 6, y + 15, 0xFFA6B2C4);
                graphics.text(font, expandedCard ? "−" : "+", x + w - 10, y + 3, 0xFF9CA9BE);
            }
        }
    }

    private final class ToggleButton extends Button {
        private final BooleanSupplier get;
        private float position, hover;

        ToggleButton(int x, int y, int w, String label, BooleanSupplier get, Consumer<Boolean> set) {
            super(x, y, w, 20, Component.literal(label), b -> set.accept(!get.getAsBoolean()), DEFAULT_NARRATION);
            this.get = get;
            position = get.getAsBoolean() ? 1 : 0;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            position += ((get.getAsBoolean() ? 1 : 0) - position) * 0.25f;
            hover += ((isHoveredOrFocused() ? 1 : 0) - hover) * 0.22f;
            int x = getX(), y = getY(), w = getWidth();
            roundedRect(graphics, x, y, w, 20, 4, blend(0xFF202938, 0xFF394A5B, hover));
            if (w > 44) graphics.text(font,
                    font.plainSubstrByWidth(getMessage().getString(), w - 44), x + 6, y + 6, 0xFFE8F0FC);
            int track = x + w - 35;
            roundedRect(graphics, track, y + 4, 29, 12, 6, blend(0xFF566173, accent(), position));
            roundedRect(graphics, track + 2 + Math.round(position * 17), y + 6, 8, 8, 4, 0xFFFFFFFF);
        }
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
        KittenAddonsClient.saveConfig();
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
        public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            int x = getX(), y = getY(), w = getWidth();
            roundedRect(graphics, x, y, w, 20, 4, isHoveredOrFocused() ? 0xFF33455A : 0xFF293242);
            int filled = Math.round((float) value * (w - 8));
            if (filled > 0) graphics.fill(x + 4, y + 17, x + 4 + filled, y + 19, accent());
            graphics.fill(x + 4 + filled - 1, y + 15, x + 4 + filled + 2, y + 20, accent());
            var font = net.minecraft.client.Minecraft.getInstance().font;
            String message = font.plainSubstrByWidth(getMessage().getString(), w - 8);
            graphics.centeredText(font, message, x + w / 2, y + 4, 0xFFE8F0FC);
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
            roundedRect(graphics, x, y, w, 20, 4, isHoveredOrFocused() ? 0xFF354859 : 0xFF293242);
            graphics.outline(x, y, w, 20, isHoveredOrFocused() ? 0xFFFFFFFF : 0xFF687780);
            int swatchX = preset ? x + 3 : x + w - 32;
            graphics.fill(swatchX, y + 3, x + w - 3, y + 17, 0xFF000000 | color.getAsInt());
            graphics.outline(swatchX, y + 3, x + w - 3 - swatchX, 14, 0xFFAAAAAA);
            if (!preset) {
                int hexWidth = font.width(hexColor(color.getAsInt())) + 6;
                int labelWidth = w - 38 - hexWidth;
                if (labelWidth > 30) graphics.text(font, hexColor(color.getAsInt()), swatchX - hexWidth, y + 6, 0xFFABB9CA);
                else labelWidth = w - 38;
                graphics.text(font, font.plainSubstrByWidth(getMessage().getString(), labelWidth), x + 6, y + 6, 0xFFFFFFFF);
            }
        }
    }
}
