package dev.kittenaddons;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

final class BloodRushCounter {
    static final int GRID_SIZE = 6;
    static final int CELLS = GRID_SIZE * GRID_SIZE;
    private static final Pattern WITHER_MESSAGE = Pattern.compile("(?:\\[[^\\]\\r\\n]+]\\s+)*[a-zA-Z0-9_]+ opened a WITHER door!");
    private static final Pattern COLORS = Pattern.compile("(?i)&([0-9a-fk-or])");
    private static final long HIDE_DELAY_MS = 3000;

    enum DoorType { WITHER, BLOOD }
    record Counts(int wither, int blood, int scanned) {
        int left() { return wither + blood; }
        boolean incomplete() { return blood != 0 && scanned < CELLS; }
    }
    record Display(String main, String detail) {}

    private final Map<Long, DoorType> doors = new HashMap<>();
    private final Set<Long> openedDoors = new HashSet<>();
    private int witherFound;
    private int witherOpenedInWorld;
    private int witherOpenedInChat;
    private long bloodOpenedAt = Long.MIN_VALUE;

    boolean discover(long position, DoorType type) {
        if (doors.putIfAbsent(position, type) != null) return false;
        if (type == DoorType.WITHER) witherFound++;
        return true;
    }

    void opened(long position, long now) {
        DoorType type = doors.get(position);
        if (type == null || !openedDoors.add(position)) return;
        if (type == DoorType.WITHER) witherOpenedInWorld++;
        if (type == DoorType.BLOOD) bloodOpened(now);
    }

    boolean receive(DoorType type, long now) {
        if (type == null || bloodOpenedAt != Long.MIN_VALUE) return false;
        if (type == DoorType.BLOOD) bloodOpened(now);
        else witherOpenedInChat++;
        return true;
    }

    private void bloodOpened(long now) {
        if (bloodOpenedAt == Long.MIN_VALUE) bloodOpenedAt = now;
    }

    Counts counts(int scanned) {
        if (bloodOpenedAt != Long.MIN_VALUE) return new Counts(0, 0, scanned);
        // Chat has no door position. The two observations can describe the same openings.
        int opened = Math.max(witherOpenedInChat, witherOpenedInWorld);
        return new Counts(Math.max(0, witherFound - opened), 1, scanned);
    }

    boolean hidden(long now) { return bloodOpenedAt != Long.MIN_VALUE && now - bloodOpenedAt >= HIDE_DELAY_MS; }

    static DoorType parse(String message) {
        String plain = RngMeterParser.strip(message);
        if (plain.equals("The BLOOD DOOR has been opened!")) return DoorType.BLOOD;
        return WITHER_MESSAGE.matcher(plain).matches() ? DoorType.WITHER : null;
    }

    static Display display(BloodRushSettings settings, Counts counts) {
        if (counts.incomplete()) {
            return new Display("Rooms left: ?", "scanned " + counts.scanned() + "/" + CELLS);
        }
        return new Display(format(settings.mainFormat, counts),
                settings.showBreakdown ? format(settings.breakdownFormat, counts) : null);
    }

    private static String format(String template, Counts counts) {
        String text = template.replace("%LEFT%", Integer.toString(counts.left()))
                .replace("%WITHER%", Integer.toString(counts.wither()))
                .replace("%BLOOD%", Integer.toString(counts.blood()));
        return COLORS.matcher(text).replaceAll("§$1");
    }
}
