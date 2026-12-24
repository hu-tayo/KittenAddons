package dev.kittenaddons;

import java.util.List;
import java.util.Locale;

public final class ClickOutside {
    private ClickOutside() {}

    public static boolean recipeSearchFocused;

    public static String strip(String text) {
        return text.replaceAll("(?i)§[0-9A-FK-OR]", "").replaceAll("[\\p{S}\\p{C}]", "").trim();
    }

    public static boolean excluded(String title, List<String> entries) {
        String clean = strip(title).toLowerCase(Locale.ROOT);
        return entries.stream().map(ClickOutside::strip).map(String::trim)
                .filter(entry -> !entry.isEmpty())
                .anyMatch(entry -> clean.contains(entry.toLowerCase(Locale.ROOT)));
    }

    public static boolean outsideBounds(double x, double y, int left, int top, int width, int height) {
        return x < left || y < top || x >= left + width || y >= top + height;
    }

    public static boolean shouldClose(boolean outside, boolean carryingItem) {
        return outside && !carryingItem;
    }
}
