package dev.kittenaddons;

import java.util.ArrayList;
import java.util.List;
import java.util.function.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;

/** A module's master switch and settings are backed by the persistent configuration. */
final class Module {
    record Info(String section, String name, String description) {}

    sealed interface Setting permits Toggle, Slider, Number, Colour, Text, Template, Keybind, Action {
        Info info();
    }

    record Toggle(Info info, BooleanSupplier get, Consumer<Boolean> set) implements Setting {}
    record Slider(Info info, double min, double max, int decimals, String suffix,
                  DoubleSupplier get, DoubleConsumer set) implements Setting {}
    record Number(Info info, int min, int max, IntSupplier get, IntConsumer set, boolean steps) implements Setting {}
    record Colour(Info info, IntSupplier get, IntConsumer set, int[] presets) implements Setting {
        Colour(Info info, IntSupplier get, IntConsumer set) { this(info, get, set, null); }
    }
    record Text(Info info, Supplier<String> get, Consumer<String> set, int limit) implements Setting {}
    record Template(Info info, Supplier<String> get, Consumer<String> set, String defaultValue, Runnable preview) implements Setting {}
    record Keybind(Info info, Supplier<KeyMapping> get) implements Setting {}
    record Action(Info info, Supplier<String> label, Consumer<Screen> run) implements Setting {}

    final String name, description, category;
    final BooleanSupplier enabled;
    final Consumer<Boolean> setEnabled;
    final List<Setting> settings = new ArrayList<>();

    Module(String name, String description, String category, BooleanSupplier enabled, Consumer<Boolean> setEnabled) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.enabled = enabled;
        this.setEnabled = setEnabled;
    }
}
