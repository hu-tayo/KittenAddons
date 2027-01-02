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
        // Hypixel puts the page before the current menu titles.
        String text = normalize(title).replaceFirst("^\\([0-9]+/[0-9]+\\) ", "");
        if (text.matches("loadouts?( \\([0-9]+/[0-9]+\\))?")) return Menu.LOADOUT;
        if (text.matches("(armor sets|(armor )?wardrobe)( \\([0-9]+/[0-9]+\\))?")) return Menu.WARDROBE;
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

    /** Exact local server confirmation after a manually selected loadout. */
    public static boolean loadoutConfirmation(String message, String selectedName) {
        String plain = ClickOutside.strip(message).replaceAll("\\s+", " ").trim();
        String text = plain.toLowerCase(Locale.ROOT);
        if (!text.startsWith("you equipped ") || !text.endsWith("!")) return false;
        String equipped = text.substring("you equipped ".length(), text.length()-1).trim();
        String selected = normalize(selectedName);
        int target = slotNumber(Menu.LOADOUT, selected);
        if (target >= 0) {
            if (equipped.equals("loadout " + target)) return true;
            // Hypixel also reports the named power loadout (e.g. SIGHTED,
            // SILKY, FORT, BIZARRE) when the numbered loadout is equipped.
            // Match the observed uppercase name convention, not another
            // numbered loadout and not a prefixed player-chat message.
            String name = plain.substring("you equipped ".length(), plain.length()-1).trim();
            return !equipped.startsWith("loadout ") && namedPower(name);
        }
        return !selected.isBlank() && equipped.equals(selected);
    }

    private static boolean namedPower(String name) {
        return name.matches("[A-Z][A-Z0-9 '’-]{1,63}") && !name.matches(".*[0-9].*");
    }

    public static boolean selectable(Menu menu, String name, List<String> lore) {
        if (menu == null || equipped(menu, name, lore)) return false;
        String text = normalize(name);
        if (text.matches(".*\\b(locked|empty|unavailable)\\b.*")) return false;
        if (menu == Menu.WARDROBE && text.matches("slot [0-9]+: ready")) return true;
        // A numbered loadout entry may omit the click instruction; require a matching
        // server equip message or equipped slot status before closing.
        if (menu == Menu.LOADOUT && (text.matches("loadout [0-9]{1,3}") || namedPower(ClickOutside.strip(name)))
                && lore.stream().map(MenuAutoClose::normalize).noneMatch(line -> line.startsWith("right-click"))) return true;
        return lore.stream().map(MenuAutoClose::normalize).anyMatch(line -> {
            String verb = menu == Menu.WARDROBE ? "equip" : "equip|select|activate|apply|switch to|use|load";
            return line.matches("(left[- ]?)?click to (" + verb + ")( (this |the )?(slot|loadout|set|armor set))?[!.]?");
        });
    }
}
