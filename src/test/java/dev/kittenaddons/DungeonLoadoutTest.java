package dev.kittenaddons;

import static dev.kittenaddons.DungeonLoadout.Slot.*;
import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DungeonLoadoutTest {
    @Test
    void comparesOccupiedReferenceSlotsByItemIdentity() {
        var blade = DungeonLoadout.Item.from("HYPERION", "minecraft:iron_sword", "§dHeroic Hyperion");
        var differentBlade = DungeonLoadout.Item.from("  hyperion ", "minecraft:iron_sword", "Hyperion");
        var helmet = DungeonLoadout.Item.from("DIAMOND_NECRON_HEAD", "minecraft:player_head", "Diamond Necron Head");
        var boots = DungeonLoadout.Item.from("MAXOR_BOOTS", "minecraft:leather_boots", "Maxor's Boots");
        var expected = Map.of(HOTBAR_1, blade, HELMET, helmet);
        assertTrue(DungeonLoadout.compare(expected, Map.of(HOTBAR_1, differentBlade, HELMET, helmet, BOOTS, boots)).isEmpty());
        var differences = DungeonLoadout.compare(expected, Map.of(HOTBAR_2, blade, HELMET, boots));
        assertEquals(2, differences.size());
        assertEquals("Hotbar 1 · expected Heroic Hyperion · found empty", differences.getFirst().describe());
        assertEquals(HELMET, differences.getLast().slot());
    }

    @Test
    void usesVanillaIdAndNameWithoutSkyBlockId() {
        var first = DungeonLoadout.Item.from("", "minecraft:player_head", "§dDiamond Necron Head");
        var same = DungeonLoadout.Item.from("", "minecraft:player_head", "Diamond Necron Head");
        var other = DungeonLoadout.Item.from("", "minecraft:player_head", "Golden Necron Head");
        assertEquals(first.id(), same.id());
        assertNotEquals(first.id(), other.id());
    }

    @Test
    void persistsIndependentReferences(@TempDir Path dir) throws IOException {
        var config = new OverlayConfig();
        assertFalse(config.dungeonLoadout.enabled);
        var snapshot = new EnumMap<DungeonLoadout.Slot, DungeonLoadout.Item>(DungeonLoadout.Slot.class);
        snapshot.put(HOTBAR_1, DungeonLoadout.Item.from("HYPERION", "minecraft:iron_sword", "Hyperion"));
        config.dungeonLoadout.saveReference("first", snapshot);
        snapshot.clear();
        snapshot.put(HELMET, DungeonLoadout.Item.from("", "minecraft:iron_helmet", "Iron Helmet"));
        config.dungeonLoadout.saveReference("second", snapshot);
        Path path = dir.resolve("hyperion.json");
        config.save(path);
        var references = OverlayConfig.load(path).dungeonLoadout.references;
        assertEquals("Hyperion", references.get("first").get(HOTBAR_1).name());
        assertEquals("Iron Helmet", references.get("second").get(HELMET).name());
    }
}
