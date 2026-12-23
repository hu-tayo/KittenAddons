package dev.kittenaddons;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ConfigMigrationTest {
    @TempDir Path configDir;

    @Test
    void readsLegacyKeyAssignmentsOnlyWhenNewAssignmentIsAbsent() {
        assertEquals("key.keyboard.j", ConfigMigration.legacyBinding(
                List.of("key_key.hyperion_overlay.settings:key.keyboard.j"), "settings"));
        assertNull(ConfigMigration.legacyBinding(List.of("key_key.hyperion_overlay.settings:key.keyboard.j",
                "key_key.kittenaddons.settings:key.keyboard.h"), "settings"));
    }

    @Test
    void migrates142SettingsAndProgressWithoutOverwritingBackupsOrNewFiles() throws Exception {
        Path oldSettings = configDir.resolve("hyperion-overlay.json");
        Path oldData = configDir.resolve("hyperion-rng-meter.json");
        String settings = """
                {"enabled":false,"extraRadius":0.81,"ringColor":1193046,"counterX":0.2,"counterY":0.7,
                 "counterScale":1.5,"castsWarningThreshold":7,"hitOutlines":false,
                 "rng":{"enabled":false,"x":0.18,"scale":2.1,"normalMessage":"Custom {item}",
                        "patterns":{"menuTitle":"Custom RNG"}}}
                """;
        String progress = """
                {"profiles":{"profile":{"lastFloor":"M4","floors":{"M4":{"item":"Second Master Star",
                 "current":1894,"required":11000,"requiredExact":true,"dropSeen":false,"scores":[280,300]}}}}}
                """;
        Files.writeString(oldSettings, settings);
        Files.writeString(oldData, progress);
        var log = new ArrayList<String>();
        ConfigMigration.migrate(configDir, log::add);
        Path newSettings = configDir.resolve("kittenaddons/hyperion.json");
        Path newData = configDir.resolve("kittenaddons/rng-meter.json");
        assertEquals(settings, Files.readString(newSettings));
        assertEquals(progress, Files.readString(newData));
        assertEquals(settings, Files.readString(oldSettings));
        assertEquals(progress, Files.readString(oldData));
        assertEquals(2, log.size());
        var config = OverlayConfig.load(newSettings);
        assertTrue(config.hyperionModuleEnabled);
        assertEquals(0x55EEFF, config.accentColor);
        assertFalse(config.enabled);
        assertFalse(config.hitOutlines);
        assertEquals(0.81, config.extraRadius);
        assertEquals(0x123456, config.ringColor);
        assertEquals(0.2, config.counterX);
        assertEquals(0.7, config.counterY);
        assertEquals(1.5, config.counterScale);
        assertEquals(7, config.castsWarningThreshold);
        assertFalse(config.rng.enabled);
        assertEquals(0.18, config.rng.x);
        assertEquals(2.1, config.rng.scale);
        assertEquals("Custom {item}", config.rng.normalMessage);
        assertEquals("Custom RNG", config.rng.patterns.get("menuTitle"));
        var data = RngMeterData.load(newData);
        var profile = data.profiles.get("profile");
        var meter = profile.floors.get("M4");
        assertEquals("M4", profile.lastFloor);
        assertEquals("Second Master Star", meter.item);
        assertEquals(1894, meter.current);
        assertEquals(11000, meter.required);
        assertEquals(List.of(280, 300), meter.scores);
        assertTrue(meter.requiredExact);

        config.extraRadius = 0.44;
        config.save(newSettings);
        meter.record(300);
        data.save(newData);
        ConfigMigration.migrate(configDir, log::add);
        assertEquals(2, log.size());
        assertEquals(0.44, OverlayConfig.load(newSettings).extraRadius);
        assertEquals(2194, RngMeterData.load(newData).profiles.get("profile").floors.get("M4").current);
        assertEquals(settings, Files.readString(oldSettings));
        assertEquals(progress, Files.readString(oldData));
    }
}
