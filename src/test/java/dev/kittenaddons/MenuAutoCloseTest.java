package dev.kittenaddons;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static dev.kittenaddons.MenuAutoClose.Menu.*;

class MenuAutoCloseTest {
    @Test void recognizesOnlyMainMenus() {
        assertEquals(LOADOUT, MenuAutoClose.menu("§8Loadouts"));
        assertEquals(WARDROBE, MenuAutoClose.menu("Wardrobe (2/3)"));
        assertNull(MenuAutoClose.menu("Edit Loadout"));
        assertNull(MenuAutoClose.menu("Select Wardrobe Slot"));
        assertNull(MenuAutoClose.menu("Equipment Wardrobe"));
    }

    @Test void wardrobeSelection() {
        assertTrue(MenuAutoClose.selectable(WARDROBE, "§aSlot 2: Ready", List.of()));
        assertFalse(MenuAutoClose.selectable(WARDROBE, "Slot 2: Equipped", List.of("Click to unequip!")));
        assertFalse(MenuAutoClose.selectable(WARDROBE, "Slot 3: Empty", List.of("Click to equip!")));
        assertFalse(MenuAutoClose.selectable(WARDROBE, "Slot 4", List.of("Click to select!")));
    }

    @Test void loadoutSelection() {
        assertTrue(MenuAutoClose.selectable(LOADOUT, "Dungeon Build", List.of("§eLeft-click to equip!", "Right-click to edit!")));
        assertTrue(MenuAutoClose.selectable(LOADOUT, "Loadout 2", List.of("Click to select this loadout!")));
        assertFalse(MenuAutoClose.selectable(LOADOUT, "Dungeon Build", List.of("Currently equipped", "Click to equip!")));
        assertFalse(MenuAutoClose.selectable(LOADOUT, "Loadout 3", List.of("Right-click to edit!")));
    }

    @Test void confirmOnlyPositiveEquippedStatus() {
        assertTrue(MenuAutoClose.equipped(WARDROBE, "Slot 2: Equipped", List.of()));
        assertTrue(MenuAutoClose.equipped(LOADOUT, "Dungeon Build", List.of("§aThis loadout is currently active!")));
        assertFalse(MenuAutoClose.equipped(LOADOUT, "Dungeon Build", List.of("Armor: Equipped Dragon Armor", "Click to equip!")));
        assertFalse(MenuAutoClose.equipped(WARDROBE, "Slot 2: Ready", List.of()));
    }
}
