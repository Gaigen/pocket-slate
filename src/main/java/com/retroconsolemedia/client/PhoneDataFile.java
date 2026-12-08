package com.retroconsolemedia.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

final class PhoneDataFile<T> {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path path;
    private final Class<T> type;

    PhoneDataFile(String name, Class<T> type) {
        var gameDirectory = Minecraft.getInstance().gameDirectory.toPath();
        this.path = PhoneStorage.location(gameDirectory, "config/pocket-slate", "config/retroconsole-media").resolve(name);
        this.type = type;
    }

    Path sibling(String name) {
        return path.resolveSibling(name);
    }

    T read() {
        if (Files.notExists(path)) return null;
        try {
            return JSON.fromJson(Files.readString(path), type);
        } catch (IOException | JsonParseException error) {
            PhoneApps.LOGGER.warn("Could not read the phone data at {}", path, error);
            return null;
        }
    }

    boolean write(T value) {
        try {
            Files.createDirectories(path.getParent());
            Path temporary = Files.createTempFile(path.getParent(), "phone-", ".tmp");
            try {
                Files.writeString(temporary, JSON.toJson(value) + "\n");
                try {
                    Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }
            return true;
        } catch (IOException error) {
            PhoneApps.LOGGER.warn("Could not save the phone data at {}", path, error);
            return false;
        }
    }
}
