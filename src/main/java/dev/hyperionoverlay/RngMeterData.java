package dev.hyperionoverlay;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

final class RngMeterData {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([^{}]+)}");

    Map<String, Profile> profiles = new LinkedHashMap<>();

    static final class Profile {
        String lastFloor;
        Map<String, Meter> floors = new LinkedHashMap<>();
        Meter meter(String floor) { return floors.computeIfAbsent(floor, ignored -> new Meter()); }
    }

    static final class Meter {
        String item = "";
        long current;
        long required;
        boolean requiredExact;
        boolean dropSeen;
        List<Integer> scores = new ArrayList<>();

        boolean selected() { return item != null && !item.isBlank(); }
        String itemName() { return selected() ? item : "no item selected"; }
        boolean full() { return selected() && required > 0 && current >= required; }
        double fraction() { return required > 0 ? (double) current / required : 0; }
        String percent() { return String.format(Locale.US, "%.1f", fraction() * 100); }
        void record(int score) {
            scores.add(score);
            while (scores.size() > 10) scores.removeFirst();
            current = Math.min(Long.MAX_VALUE - score, current) + score;
        }
        String runs(int defaultScore) {
            if (!selected() || required <= 0) return "-";
            if (full()) return "0";
            double average = scores.stream().mapToInt(Integer::intValue).average().orElse(defaultScore);
            return average > 0 ? format((long) Math.ceil((required - current) / average)) : "-";
        }
        boolean update(RngMeterParser.MenuValue value) {
            boolean preserveExact = selected() && item.equalsIgnoreCase(value.item()) && requiredExact && !value.exact();
            long goal = preserveExact ? required : value.required();
            boolean exact = preserveExact || value.exact();
            if (item.equals(value.item()) && current == value.current() && required == goal && requiredExact == exact) return false;
            item = value.item();
            current = value.current();
            required = goal;
            requiredExact = exact;
            return true;
        }
    }

    Profile profile(String id) { return profiles.computeIfAbsent(id, ignored -> new Profile()); }

    static String format(long value) { return String.format(Locale.US, "%,d", value); }

    static String message(String template, String floor, Meter meter, int gained, int defaultScore) {
        var values = Map.of("floor", floor, "item", meter.itemName(), "current", format(meter.current),
                "required", format(meter.required), "percent", meter.percent(), "gained", format(gained),
                "runs", meter.runs(defaultScore));
        return PLACEHOLDER.matcher(template).replaceAll(match ->
                java.util.regex.Matcher.quoteReplacement(values.getOrDefault(match.group(1), match.group())));
    }

    static RngMeterData load(Path path) throws IOException {
        if (!Files.exists(path)) return new RngMeterData();
        try (var reader = Files.newBufferedReader(path)) {
            var data = GSON.fromJson(reader, RngMeterData.class);
            if (data == null || data.profiles == null) throw new IOException("Missing RNG profiles");
            for (var profile : data.profiles.values()) {
                if (profile == null || profile.floors == null) throw new IOException("Invalid RNG profile");
                for (var meter : profile.floors.values()) {
                    if (meter == null || meter.scores == null) throw new IOException("Invalid RNG meter");
                    if (meter.item == null) meter.item = "";
                    meter.current = Math.max(0, meter.current);
                    meter.required = Math.max(0, meter.required);
                    meter.scores.removeIf(score -> score == null || score < 0);
                    while (meter.scores.size() > 10) meter.scores.removeFirst();
                }
            }
            return data;
        } catch (com.google.gson.JsonParseException ex) {
            throw new IOException("Invalid RNG data", ex);
        }
    }

    void save(Path path) throws IOException {
        Path dir = path.toAbsolutePath().getParent();
        Files.createDirectories(dir);
        Path temp = Files.createTempFile(dir, "hyperion-rng-", ".tmp");
        try {
            Files.writeString(temp, GSON.toJson(this) + System.lineSeparator());
            try { Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ex) { Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temp); }
    }
}
