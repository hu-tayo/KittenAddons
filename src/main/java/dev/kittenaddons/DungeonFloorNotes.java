package dev.kittenaddons;

import java.util.LinkedHashMap;
import java.util.Map;

final class DungeonFloorNotes {
    static final int MAX_LENGTH = 160;
    private static final long REPEAT_MS = 10_000;
    private static final RngMeterParser PARSER = new RngMeterParser(new RngSettings());

    boolean enabled;
    Map<String, String> notes = new LinkedHashMap<>();

    void sanitize() {
        if (notes == null) notes = new LinkedHashMap<>();
        notes.entrySet().removeIf(entry -> RngMeterParser.validFloor(entry.getKey()) == null || entry.getValue() == null);
        notes.replaceAll((floor, note) -> {
            String singleLine = RngMeterParser.strip(note).replaceAll("\\p{Cntrl}", " ").strip();
            return singleLine.substring(0, singleLine.offsetByCodePoints(0,
                    Math.min(MAX_LENGTH, singleLine.codePointCount(0, singleLine.length()))));
        });
        notes.values().removeIf(String::isBlank);
    }

    static final class Entry {
        private String lastFloor;
        private long lastShown;

        String reminder(DungeonFloorNotes settings, String systemMessage, long now) {
            if (!settings.enabled || settings.notes.isEmpty()) return null;
            String floor = PARSER.enteredFloor(RngMeterParser.strip(systemMessage));
            if (floor == null || floor.equals(lastFloor) && now - lastShown < REPEAT_MS) return null;
            String note = settings.notes.get(floor);
            if (note == null || note.isBlank()) return null;
            lastFloor = floor;
            lastShown = now;
            return floor + " · " + note.strip();
        }

        void clear() { lastFloor = null; }
    }
}
