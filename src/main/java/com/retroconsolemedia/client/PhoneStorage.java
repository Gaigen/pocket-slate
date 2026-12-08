package com.retroconsolemedia.client;

import java.nio.file.Files;
import java.nio.file.Path;

final class PhoneStorage {
    private PhoneStorage() {}

    static Path location(Path gameDirectory, String current, String legacy) {
        Path path = gameDirectory.resolve(current);
        Path previous = gameDirectory.resolve(legacy);
        return Files.notExists(path) && Files.exists(previous) ? previous : path;
    }
}
