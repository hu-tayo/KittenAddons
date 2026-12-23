package dev.kittenaddons;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

final class ConfigMigration {
    private ConfigMigration() {}

    static void migrate(Path configDir, Consumer<String> log) throws IOException {
        copy(configDir, "hyperion-overlay.json", "hyperion.json", log);
        copy(configDir, "hyperion-rng-meter.json", "rng-meter.json", log);
    }

    static String legacyBinding(java.util.List<String> lines, String suffix) {
        String current = "key_key.kittenaddons." + suffix + ":";
        String previous = "key_key.hyperion_overlay." + suffix + ":";
        String binding = null;
        for (String line : lines) {
            if (line.startsWith(current)) return null;
            if (line.startsWith(previous)) binding = line.substring(previous.length());
        }
        return binding;
    }

    private static void copy(Path configDir, String oldName, String newName, Consumer<String> log) throws IOException {
        Path source = configDir.resolve(oldName);
        Path destination = configDir.resolve("kittenaddons").resolve(newName);
        if (!Files.exists(source) || Files.exists(destination)) return;
        Files.createDirectories(destination.getParent());
        Path temp = Files.createTempFile(destination.getParent(), "migration-", ".tmp");
        try {
            Files.copy(source, temp, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            try {
                Files.move(temp, destination);
            } catch (java.nio.file.FileAlreadyExistsException ignored) {
                return;
            }
            log.accept("Migrated " + oldName + " to kittenaddons/" + newName + "; kept original as backup.");
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
