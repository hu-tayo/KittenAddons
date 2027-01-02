package dev.kittenaddons;

import java.util.List;
import java.util.Locale;

public final class MenuAutoClose {
    public enum Menu { LOADOUT, WARDROBE }

    private MenuAutoClose() {}

    private static String normalize(String text) {
        return ClickOutside.strip(text).toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    public static Menu menu(String title) {
        String text = normalize(title);
        if (text.matches("loadouts?( \\([0-9]+/[0-9]+\\))?")) return Menu.LOADOUT;
        if (text.matches("(armor )?wardrobe( \\([0-9]+/[0-9]+\\))?")) return Menu.WARDROBE;
        return null;
    }

    public static boolean equipped(Menu menu, String name, List<String> lore) {
        String text = normalize(name);
        if (menu == Menu.WARDROBE && text.matches("slot [0-9]+: equipped")) return true;
        if (menu == Menu.LOADOUT && text.matches("loadout [0-9]+: (equipped|selected|active)")) return true;
        return lore.stream().map(MenuAutoClose::normalize).anyMatch(line ->
                line.matches("(status: )?(currently )?(equipped|selected|active)[.!]?")
                || line.matches("this (slot|loadout|set) is (currently )?(equipped|selected|active)[.!]?")
                || line.matches("(left[- ]?)?click to (unequip|deactivate)( (this )?(slot|loadout|set))?[!.]?"));
    }

    public static int slotNumber(Menu menu, String name) {
        if (menu == null) return -1;
        var matcher = java.util.regex.Pattern.compile(menu == Menu.LOADOUT
                ? "^loadout ([0-9]{1,3})(?:\\b.*)?$" : "^slot ([0-9]{1,3})(?:\\b.*)?$").matcher(normalize(name));
        return matcher.matches() ? Integer.parseInt(matcher.group(1)) : -1;
    }

    /** Exact server confirmation; ignore power/accessory equip lines and chat prefixes. */
    public static boolean loadoutConfirmation(String message, String selectedName) {
        String text = normalize(message);
        if (!text.startsWith("you equipped ") || !text.endsWith("!")) return false;
        String equipped = text.substring("you equipped ".length(), text.length()-1).trim();
        String selected = normalize(selectedName);
        int target = slotNumber(Menu.LOADOUT, selected);
        if (target >= 0) return equipped.equals("loadout " + target);
        return !selected.isBlank() && equipped.equals(selected);
    }

    public static boolean selectable(Menu menu, String name, List<String> lore) {
        if (menu == null || equipped(menu, name, lore)) return false;
        String text = normalize(name);
        if (text.matches(".*\\b(locked|empty|unavailable)\\b.*")) return false;
        if (menu == Menu.WARDROBE && text.matches("slot [0-9]+: ready")) return true;
        // A numbered loadout entry may omit the click instruction; require a matching
        // server equip message or equipped slot status before closing.
        if (menu == Menu.LOADOUT && text.matches("loadout [0-9]{1,3}")
                && lore.stream().map(MenuAutoClose::normalize).noneMatch(line -> line.startsWith("right-click"))) return true;
        return lore.stream().map(MenuAutoClose::normalize).anyMatch(line -> {
            String verb = menu == Menu.WARDROBE ? "equip" : "equip|select|activate|apply|switch to|use|load";
            return line.matches("(left[- ]?)?click to (" + verb + ")( (this |the )?(slot|loadout|set|armor set))?[!.]?");
        });
    }
}
