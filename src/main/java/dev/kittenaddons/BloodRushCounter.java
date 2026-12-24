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
    }
    record Display(String main, String detail) {}

    private final Map<Long, DoorType> doors = new HashMap<>();
    private final Set<Long> openedDoors = new HashSet<>();
    private int witherFound;
    private final int offset;
    private int routeTotal = -1;

    BloodRushCounter() { this(0); }
    BloodRushCounter(int offset) { this.offset = Math.clamp(offset, -3, 3); }

    void setRouteTotal(int total) { routeTotal = total; }
    int scannedWither() { return routeTotal >= 0 ? routeTotal : witherFound > 0 ? witherFound : mapWitherFound; }
    int offset() { return offset; }
    int shownInitial() { return Math.max(0, scannedWither() + offset); }
    int uncorrectedRemaining() {
        int chat = routeTotal >= 0 || witherFound > 0 ? witherOpenedInChat : witherOpenedInChat - chatAtFirstMapWither;
        return Math.max(0, scannedWither() - chat);
    }
    private boolean bloodFound;
    private boolean scanIncomplete;
    private int witherOpenedInChat;
    private int mapWitherFound;
    private int chatAtFirstMapWither;
    private boolean mapBloodFound;
    private long bloodOpenedAt = Long.MIN_VALUE;

    boolean discover(long position, DoorType type) {
        if (doors.putIfAbsent(position, type) != null) return false;
        if (type == DoorType.WITHER) witherFound++;
        else bloodFound = true;
        return true;
    }

    void removeBlood(long position) {
        if (doors.remove(position) == DoorType.BLOOD) bloodFound = false;
    }

    boolean markOpened(long position) {
        return doors.containsKey(position) && openedDoors.add(position);
    }

    boolean receive(DoorType type, long now) {
        if (type == null || bloodOpened()) return false;
        if (type == DoorType.BLOOD) bloodOpened(now);
        else {
            if (remainingWither() == 0 && uncorrectedRemaining() == 0) scanIncomplete = true;
            witherOpenedInChat++;
        }
        return true;
    }

    private void bloodOpened(long now) {
        if (bloodOpenedAt == Long.MIN_VALUE) bloodOpenedAt = now;
    }

    Counts counts(int scanned) {
        if (bloodOpened()) return new Counts(0, 0, scanned);
        return new Counts(remainingWither(), bloodFound || mapBloodFound ? 1 : 0, scanned);
    }

    void observeMap(int witherSeen, boolean blood) {
        if (mapWitherFound == 0 && witherSeen > 0) chatAtFirstMapWither = witherOpenedInChat;
        mapWitherFound = witherSeen;
        mapBloodFound |= blood;
    }

    private int remainingWither() {
        int chat = routeTotal >= 0 || witherFound > 0 ? witherOpenedInChat : witherOpenedInChat - chatAtFirstMapWither;
        return Math.max(0, shownInitial() - chat);
    }

    boolean mapHasDoors() { return mapWitherFound > 0 || mapBloodFound; }
    boolean foundDoors() { return witherFound > 0 || bloodFound || mapHasDoors(); }
    boolean scanIncomplete() { return scanIncomplete; }
    boolean bloodOpened() { return bloodOpenedAt != Long.MIN_VALUE; }
    boolean hidden(long now) { return bloodOpened() && now - bloodOpenedAt >= HIDE_DELAY_MS; }

    static DoorType parse(String message) {
        String plain = RngMeterParser.strip(message);
        if (plain.equals("The BLOOD DOOR has been opened!")) return DoorType.BLOOD;
        return WITHER_MESSAGE.matcher(plain).matches() ? DoorType.WITHER : null;
    }

    static Display display(BloodRushSettings settings, Counts counts) {
        return new Display(format(settings.mainFormat, counts),
                settings.showBreakdown ? format(settings.breakdownFormat, counts) : null);
    }

    static Display unknown(String status) { return new Display("Rooms left: ?", status); }

    private static String format(String template, Counts counts) {
        String text = template.replace("%LEFT%", Integer.toString(counts.left()))
                .replace("%WITHER%", Integer.toString(counts.wither()))
                .replace("%BLOOD%", Integer.toString(counts.blood()));
        return COLORS.matcher(text).replaceAll("§$1");
    }
}
