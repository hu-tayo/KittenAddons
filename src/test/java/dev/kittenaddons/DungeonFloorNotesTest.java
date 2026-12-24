package dev.kittenaddons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DungeonFloorNotesTest {
    @Test
    void normalAndMasterFloorsUseTheirOwnNotes() {
        var notes = new DungeonFloorNotes();
        notes.notes.put("F4", "Equip the right pet");
        notes.notes.put("M4", "Check the hotbar");
        var entry = new DungeonFloorNotes.Entry();
        String normal = "§b[MVP+] Player entered The Catacombs, Floor IV!";
        assertNull(entry.reminder(notes, normal, 1));
        notes.enabled = true;
        assertEquals("F4 · Equip the right pet", entry.reminder(notes, normal, 2));
        assertNull(entry.reminder(notes, normal, 3));
        assertEquals("F4 · Equip the right pet", entry.reminder(notes, normal, 10_002));
        assertEquals("M4 · Check the hotbar", entry.reminder(notes, "Player entered MM The Catacombs, Floor IV!", 10_003));
        assertNull(entry.reminder(notes, "Team Score: 300 (S+)", 11_000));
        assertNull(entry.reminder(notes, "Player entered The Catacombs, Floor VI!", 11_000));
        entry.clear();
        assertEquals("M4 · Check the hotbar", entry.reminder(notes, "Player entered Master Mode The Catacombs, Floor IV!", 11_000));
    }

    @Test
    void cleansBlankInvalidAndOverlongNotes() {
        var notes = new DungeonFloorNotes();
        notes.notes.put("F4", " ");
        notes.notes.put("M9", "Invalid");
        notes.notes.put("M4", "§a" + "x".repeat(200));
        notes.sanitize();
        assertEquals(java.util.Map.of("M4", "x".repeat(DungeonFloorNotes.MAX_LENGTH)), notes.notes);
    }
}
