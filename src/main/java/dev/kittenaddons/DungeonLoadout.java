package dev.kittenaddons;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class DungeonLoadout {
    enum Slot {
        HOTBAR_1("Hotbar 1"), HOTBAR_2("Hotbar 2"), HOTBAR_3("Hotbar 3"),
        HOTBAR_4("Hotbar 4"), HOTBAR_5("Hotbar 5"), HOTBAR_6("Hotbar 6"),
        HOTBAR_7("Hotbar 7"), HOTBAR_8("Hotbar 8"), HOTBAR_9("Hotbar 9"),
        HELMET("Helmet"), CHESTPLATE("Chestplate"), LEGGINGS("Leggings"), BOOTS("Boots");

        final String label;

        Slot(String label) { this.label = label; }
    }

    record Item(String id, String name) {
        static Item from(String skyBlockId, String vanillaId, String displayName) {
            String name = RngMeterParser.strip(displayName);
            String id = skyBlockId.isBlank() ? vanillaId + "/" + name.toLowerCase(Locale.ROOT)
                    : "skyblock:" + skyBlockId.strip().toLowerCase(Locale.ROOT);
            return new Item(id, name);
        }
    }

    record Difference(Slot slot, Item expected, Item actual) {
        String describe() {
            return slot.label + " · expected " + expected.name() + " · found " + (actual == null ? "empty" : actual.name());
        }
    }

    boolean enabled;
    Map<String, Map<Slot, Item>> references = new LinkedHashMap<>();

    static List<Difference> compare(Map<Slot, Item> expected, Map<Slot, Item> actual) {
        var differences = new ArrayList<Difference>();
        for (var slot : Slot.values()) {
            var reference = expected.get(slot);
            var equipped = actual.get(slot);
            if (reference != null && (equipped == null || !reference.id().equals(equipped.id()))) {
                differences.add(new Difference(slot, reference, equipped));
            }
        }
        return differences;
    }

    void sanitize() {
        if (references == null) references = new LinkedHashMap<>();
        references.values().removeIf(reference -> reference == null);
        for (var reference : references.values()) {
            reference.entrySet().removeIf(entry -> entry.getKey() == null || entry.getValue() == null
                    || entry.getValue().id() == null || entry.getValue().name() == null);
        }
    }

    void saveReference(String profile, EnumMap<Slot, Item> snapshot) {
        references.put(profile, new EnumMap<>(snapshot));
    }
}
