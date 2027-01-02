package dev.kittenaddons;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static dev.kittenaddons.MenuAutoClose.Menu.*;

class MenuAutoCloseTest {
    @Test void recognizesOnlyMainMenus() {
        assertEquals(LOADOUT, MenuAutoClose.menu("§8Loadouts"));
        assertEquals(LOADOUT, MenuAutoClose.menu("§8(1/3) Loadouts"));
        assertEquals(LOADOUT, MenuAutoClose.menu("(2/3) Loadouts"));
        assertEquals(WARDROBE, MenuAutoClose.menu("§8(1/3) Armor Sets"));
        assertEquals(WARDROBE, MenuAutoClose.menu("Wardrobe (2/3)"));
        assertNull(MenuAutoClose.menu("Edit Loadout"));
        assertNull(MenuAutoClose.menu("(1/3) Edit Loadout"));
        assertNull(MenuAutoClose.menu("(1/3) Equipment Sets"));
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

    @Test void loadoutChatMatchesNumberedAndNamedPowerChanges() {
        assertTrue(MenuAutoClose.loadoutConfirmation("§aYou equipped Loadout 2!", "§bLoadout 2"));
        assertTrue(MenuAutoClose.loadoutConfirmation("You equipped Loadout 1!", "Loadout 1: Mage"));
        assertTrue(MenuAutoClose.loadoutConfirmation("You equipped SIGHTED!", "Loadout 2"));
        assertTrue(MenuAutoClose.loadoutConfirmation("You equipped SILKY!", "Loadout 2"));
        assertTrue(MenuAutoClose.loadoutConfirmation("You equipped FORT!", "Loadout 2"));
        assertTrue(MenuAutoClose.loadoutConfirmation("You equipped BIZARRE!", "Loadout 2"));
        assertFalse(MenuAutoClose.loadoutConfirmation("You equipped Loadout 1!", "Loadout 2"));
        assertFalse(MenuAutoClose.loadoutConfirmation("[VIP] Test: You equipped Loadout 2!", "Loadout 2"));
        assertFalse(MenuAutoClose.loadoutConfirmation("You equipped Loadout 20!", "Loadout 2"));
        assertTrue(MenuAutoClose.loadoutConfirmation("You equipped Dungeon Build!", "Dungeon Build"));
        assertTrue(MenuAutoClose.loadoutConfirmation("You equipped SILKY!", "SILKY"));
        assertFalse(MenuAutoClose.loadoutConfirmation("You equipped FORT!", "SILKY"));
        assertFalse(MenuAutoClose.loadoutConfirmation("You equipped Diamond Helmet!", "Loadout 2"));
        assertFalse(MenuAutoClose.loadoutConfirmation("You equipped LOADOUT 1!", "Loadout 2"));
        assertFalse(MenuAutoClose.loadoutConfirmation("[VIP] Name: You equipped SIGHTED!", "Loadout 2"));
    }

    @Test void numberedLoadoutWithoutClickLoreCanWaitForConfirmation() {
        assertTrue(MenuAutoClose.selectable(LOADOUT, "Loadout 2", List.of()));
        assertTrue(MenuAutoClose.selectable(LOADOUT, "SIGHTED", List.of()));
        assertTrue(MenuAutoClose.selectable(LOADOUT, "Loadout 2", List.of("Magical Power: 1300")));
        assertFalse(MenuAutoClose.selectable(LOADOUT, "Loadout 2: Equipped", List.of()));
        assertFalse(MenuAutoClose.selectable(LOADOUT, "Loadout 3", List.of("Right-click to edit!")));
        assertEquals(2, MenuAutoClose.slotNumber(LOADOUT, "Loadout 2: Mage"));
        assertEquals(9, MenuAutoClose.slotNumber(WARDROBE, "Slot 9: Equipped"));
        assertEquals(-1, MenuAutoClose.slotNumber(WARDROBE, "Next Page"));
    }
}
