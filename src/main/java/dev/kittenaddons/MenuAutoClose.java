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

    public static boolean selectable(Menu menu, String name, List<String> lore) {
        if (menu == null || equipped(menu, name, lore)) return false;
        String text = normalize(name);
        if (text.matches(".*\\b(locked|empty|unavailable)\\b.*")) return false;
        if (menu == Menu.WARDROBE && text.matches("slot [0-9]+: ready")) return true;
        return lore.stream().map(MenuAutoClose::normalize).anyMatch(line -> {
            String verb = menu == Menu.WARDROBE ? "equip" : "equip|select|activate|apply|switch to|use|load";
            return line.matches("(left[- ]?)?click to (" + verb + ")( (this |the )?(slot|loadout|set|armor set))?[!.]?");
        });
    }
}
