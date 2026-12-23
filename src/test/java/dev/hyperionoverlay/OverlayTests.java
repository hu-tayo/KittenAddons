package dev.hyperionoverlay;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class OverlayTests {
    @TempDir Path temp;

    @Test void boundsAndNonFiniteConfigCannotBreakRendering() {
        var config = new OverlayConfig();
        config.extraRadius = Double.NaN;
        config.opacity = Double.POSITIVE_INFINITY;
        config.ringWidth = -99;
        config.sanitize();
        assertEquals(6.3, config.radius(), 1e-10);
        assertEquals(0.8, config.opacity);
        assertEquals(0.02, config.ringWidth);
        config.extraRadius = 99;
        config.sanitize();
        assertEquals(7, config.radius());
    }

    @Test void settingsSurviveSaveAndReload() throws Exception {
        var config = new OverlayConfig();
        config.enabled = false;
        config.extraRadius = 0.75;
        config.opacity = 0;
        config.hypixelOnly = false;
        config.ignoreInvisibleMobs = false;
        config.hitOutlines = false;
        config.mobFilter = false;
        config.allowedMobTypes = new java.util.ArrayList<>(java.util.List.of("minecraft:pig"));
        config.hitOutlineColor = 0xABCDEF;
        config.castsDisplay = false;
        config.castsWarningThreshold = 5;
        config.castsX = 0.7;
        config.castsY = 0.8;
        config.castsScale = 1.5;
        config.counterX = 0.91;
        config.counterY = 0.12;
        config.counterScale = 1.7;
        Path path = temp.resolve("config/settings.json");
        config.save(path);
        var loaded = OverlayConfig.load(path);
        assertFalse(loaded.enabled);
        assertFalse(loaded.hypixelOnly);
        assertFalse(loaded.ignoreInvisibleMobs);
        assertEquals(6.75, loaded.radius());
        assertEquals(0, loaded.opacity);
        assertFalse(loaded.hitOutlines);
        assertFalse(loaded.mobFilter);
        assertEquals(java.util.List.of("minecraft:pig"), loaded.allowedMobTypes);
        assertTrue(loaded.hitCounter);
        assertEquals(0xABCDEF, loaded.hitOutlineColor);
        assertFalse(loaded.castsDisplay);
        assertEquals(5, loaded.castsWarningThreshold);
        assertEquals(0.7, loaded.castsX);
        assertEquals(0.8, loaded.castsY);
        assertEquals(1.5, loaded.castsScale);
        assertEquals(0.91, loaded.counterX);
        assertEquals(0.12, loaded.counterY);
        assertEquals(1.7, loaded.counterScale);
        loaded.extraRadius = 0;
        loaded.save(path);
        assertEquals(6, OverlayConfig.load(path).radius());
    }

    @Test void damagedFileIsNotOverwrittenOnLoad() throws Exception {
        Path path = temp.resolve("settings.json");
        Files.writeString(path, "{broken");
        assertThrows(java.io.IOException.class, () -> OverlayConfig.load(path));
        assertEquals("{broken", Files.readString(path));
        Files.writeString(path, "null");
        assertThrows(java.io.IOException.class, () -> OverlayConfig.load(path));
    }

    @Test void oldOrMissingConfigGetsDefaults() throws Exception {
        assertEquals(6.3, OverlayConfig.load(temp.resolve("missing.json")).radius());
        Path path = temp.resolve("settings.json");
        Files.writeString(path, "{}");
        var loaded = OverlayConfig.load(path);
        assertEquals(6.3, loaded.radius());
        assertTrue(loaded.ignoreInvisibleMobs);
        assertTrue(loaded.hitOutlines);
        assertTrue(loaded.mobFilter);
        assertEquals(java.util.List.of("minecraft:bat", "minecraft:rabbit", "minecraft:cow",
                "minecraft:chicken", "minecraft:wolf", "minecraft:sheep"), loaded.allowedMobTypes);
        assertTrue(loaded.hitCounter);
        assertEquals(0.54, loaded.counterX);
        assertEquals(0.5, loaded.counterY);
        assertEquals(1.0, loaded.counterScale);
    }

    @Test void readyRingUsesCachedCountAndSettings() throws Exception {
        var config = new OverlayConfig();
        assertTrue(config.readyRingColor);
        assertEquals(3, config.readyThreshold);
        assertEquals(0x55EEFF, config.ringColorForCount(-1));
        assertEquals(0x55EEFF, config.ringColorForCount(2));
        assertEquals(0x55FF55, config.ringColorForCount(3));
        config.readyColor = 0x123456;
        config.ringColor = 0xABCDEF;
        config.readyThreshold = 5;
        Path path = temp.resolve("ring.json");
        config.save(path);
        config = OverlayConfig.load(path);
        assertEquals(0xABCDEF, config.ringColorForCount(4));
        assertEquals(0x123456, config.ringColorForCount(5));
        config.hitCounter = false;
        assertEquals(0xABCDEF, config.ringColorForCount(5));
        config.hitCounter = true;
        config.readyRingColor = false;
        assertEquals(0xABCDEF, config.ringColorForCount(5));
        assertEquals(0xABCDEF, OverlayConfig.parseHexColor("#abcdef"));
        assertEquals(0x123456, OverlayConfig.parseHexColor("123456"));
        assertThrows(IllegalArgumentException.class, () -> OverlayConfig.parseHexColor("#12345G"));
    }

    @Test void ringClosesExactlyAndKeepsEveryVertexWithinConfiguredBoundary() {
        var vertices = new ArrayList<float[]>();
        RingGeometry.emit(6.3, 0.06, (x, z) -> vertices.add(new float[] {x, z}));
        assertEquals(RingGeometry.SEGMENTS * 4, vertices.size());
        for (int i = 0; i < vertices.size(); i++) {
            var vertex = vertices.get(i);
            double expected = i % 4 == 0 || i % 4 == 3 ? 6.3 : 6.24;
            assertEquals(expected, Math.hypot(vertex[0], vertex[1]), 1e-6);
        }
        assertArrayEquals(vertices.getFirst(), vertices.getLast());
        for (int i = 0; i < vertices.size() - 4; i += 4) {
            assertArrayEquals(vertices.get(i + 3), vertices.get(i + 4));
            assertArrayEquals(vertices.get(i + 2), vertices.get(i + 5));
        }
    }

    @Test void serverFilterUsesDomainBoundary() {
        assertTrue(ServerAddress.isHypixel("mc.hypixel.net"));
        assertTrue(ServerAddress.isHypixel("HYPIXEL.NET:25565"));
        assertTrue(ServerAddress.isHypixel("mc.hypixel.net."));
        assertFalse(ServerAddress.isHypixel("nothypixel.net"));
        assertFalse(ServerAddress.isHypixel("hypixel.net.example.com"));
        assertFalse(ServerAddress.isHypixel(null));
    }
}
