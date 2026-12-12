package com.retroconsolemedia.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.retroconsolemedia.RetroConsoleMedia;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

final class PhonePhotos {
    private static final String PREFIX = "phone-";
    private static final String DRAWING_PREFIX = PREFIX + "drawing-";
    private static final String EXTENSION = ".png";
    private static final int PREVIEW_EDGE = 512;
    private static final int CACHE_CAPACITY = 12;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
            .withZone(ZoneId.systemDefault());

    private final Path directory;
    private final PhoneDataFile<Pin> pinFile = new PhoneDataFile<>("gallery.json", Pin.class);
    private final LinkedHashMap<UUID, Optional<Preview>> previews = new LinkedHashMap<>(16, 0.75f, true);
    private final List<Photo> photos;
    private UUID pinned;
    private Capture pending;

    PhonePhotos(Path directory) {
        this.directory = directory;
        photos = readPhotos();
        var saved = pinFile.read();
        if (saved != null) pinned = saved.id();
    }

    List<Photo> photos() {
        return List.copyOf(photos);
    }

    Photo latest() {
        return photos.isEmpty() ? null : photos.getFirst();
    }

    Photo find(UUID id) {
        return id == null ? null : photos.stream().filter(photo -> photo.id().equals(id)).findFirst().orElse(null);
    }

    Photo pinned() {
        return find(pinned);
    }

    void removeDeleted(Photo photo) {
        photos.remove(photo);
        invalidatePreview(photo.id());
        if (photo.id().equals(pinned)) {
            pinned = null;
            pinFile.write(new Pin(null));
        }
    }

    boolean pin(Photo photo) {
        if (!pinFile.write(new Pin(photo.id()))) return false;
        pinned = photo.id();
        return true;
    }

    boolean request(Minecraft minecraft, Screen requester, PhoneCameraFrame framing, Consumer<Photo> result) {
        if (minecraft.level == null || minecraft.screen != requester || pending != null) return false;
        pending = new Capture(requester, minecraft.level, framing, result);
        return true;
    }

    void cancel(Screen requester) {
        if (pending != null && pending.screen() == requester) pending = null;
    }

    void captureFrame(Minecraft minecraft) {
        if (pending == null) return;
        var capture = pending;
        pending = null;
        if (minecraft.screen != capture.screen() || minecraft.level != capture.level()) return;

        try {
            Screenshot.takeScreenshot(minecraft.getMainRenderTarget(), frame -> saveCapturedFrame(minecraft, capture, frame));
        } catch (RuntimeException error) {
            PhoneApps.LOGGER.warn("Could not capture a phone photo", error);
            capture.result().accept(null);
        }
    }

    private void saveCapturedFrame(Minecraft minecraft, Capture capture, NativeImage frame) {
        CompletableFuture.supplyAsync(() -> saveCapture(frame, capture.framing()), Util.ioPool()).whenComplete((photo, error) ->
                minecraft.execute(() -> {
                    if (error != null) PhoneApps.LOGGER.warn("Could not save a phone photo", error);
                    if (photo != null) photos.addFirst(photo);
                    if (minecraft.screen == capture.screen() && minecraft.level == capture.level()) {
                        capture.result().accept(photo);
                    }
                }));
    }

    Preview preview(Minecraft minecraft, Photo photo) {
        if (photo == null) return null;
        var cached = previews.get(photo.id());
        if (cached != null) return cached.orElse(null);

        Preview preview = null;
        try (var file = Files.newInputStream(photo.file()); var source = NativeImage.read(file)) {
            int longestEdge = Math.max(source.getWidth(), source.getHeight());
            float scale = Math.min(1f, (float) PREVIEW_EDGE / longestEdge);
            int width = Math.max(1, Math.round(source.getWidth() * scale));
            int height = Math.max(1, Math.round(source.getHeight() * scale));
            var image = new NativeImage(width, height, false);
            var id = Identifier.fromNamespaceAndPath(RetroConsoleMedia.MOD_ID, "phone_photo/" + photo.id());
            try {
                source.resizeSubRectTo(0, 0, source.getWidth(), source.getHeight(), image);
                minecraft.getTextureManager().register(id, new DynamicTexture(id::toString, image));
            } catch (RuntimeException error) {
                image.close();
                throw error;
            }
            preview = new Preview(id, width, height);
        } catch (IOException | RuntimeException error) {
            PhoneApps.LOGGER.warn("Could not open phone photo {}", photo.file(), error);
        }

        previews.put(photo.id(), Optional.ofNullable(preview));
        if (previews.size() > CACHE_CAPACITY) {
            var oldest = previews.pollFirstEntry();
            oldest.getValue().ifPresent(value -> minecraft.getTextureManager().release(value.texture()));
        }
        return preview;
    }

    void close(Minecraft minecraft) {
        pending = null;
        previews.values().forEach(preview -> preview.ifPresent(value -> minecraft.getTextureManager().release(value.texture())));
        previews.clear();
    }

    private Photo saveCapture(NativeImage frame, PhoneCameraFrame framing) {
        UUID id = UUID.randomUUID();
        try (frame; var crop = framing.extract(frame)) {
            Files.createDirectories(directory);
            Path file = directory.resolve(PREFIX + id + EXTENSION);
            Path temporary = Files.createTempFile(directory, "capture-", ".tmp");
            try {
                crop.writeToFile(temporary);
                try {
                    Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(temporary, file);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }
            return new Photo(id, file, Instant.now(), false);
        } catch (IOException | RuntimeException error) {
            PhoneApps.LOGGER.warn("Could not write a phone photo", error);
            return null;
        }
    }

    private List<Photo> readPhotos() {
        var items = new ArrayList<Photo>();
        if (Files.notExists(directory)) return items;
        try (var files = Files.list(directory)) {
            files.filter(Files::isRegularFile).forEach(path -> {
                String name = path.getFileName().toString();
                if (!name.startsWith(PREFIX) || !name.endsWith(EXTENSION)) return;
                try {
                    boolean drawing = name.startsWith(DRAWING_PREFIX);
                    var prefix = drawing ? DRAWING_PREFIX : PREFIX;
                    var id = UUID.fromString(name.substring(prefix.length(), name.length() - EXTENSION.length()));
                    items.add(new Photo(id, path, Files.getLastModifiedTime(path).toInstant(), drawing));
                } catch (IllegalArgumentException ignored) {
                    // Ignore images that were not named by the phone camera.
                } catch (IOException error) {
                    PhoneApps.LOGGER.warn("Could not read the date of phone photo {}", path, error);
                }
            });
        } catch (IOException error) {
            PhoneApps.LOGGER.warn("Could not list phone photos at {}", directory, error);
        }
        items.sort(Comparator.comparing(Photo::taken).reversed().thenComparing(Photo::id));
        return items;
    }

    Photo storeImage(NativeImage image, boolean drawing, UUID previous) throws IOException {
        int maxEdge = drawing ? 128 : PhoneWebCamera.MAX_PHOTO_EDGE;
        if (image.getWidth() > maxEdge || image.getHeight() > maxEdge) throw new IOException("Phone image is too large");
        UUID id = previous == null ? UUID.randomUUID() : previous;
        Files.createDirectories(directory);
        Path file = directory.resolve((drawing ? DRAWING_PREFIX : PREFIX) + id + EXTENSION);
        Path temporary = Files.createTempFile(directory, "phone-image-", ".tmp");
        try {
            image.writeToFile(temporary);
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
            return new Photo(id, file, Instant.now(), drawing);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    void registerImage(Photo photo) {
        photos.removeIf(previous -> previous.id().equals(photo.id()));
        invalidatePreview(photo.id());
        photos.addFirst(photo);
    }

    private void invalidatePreview(UUID id) {
        var cached = previews.remove(id);
        if (cached != null) cached.ifPresent(value -> Minecraft.getInstance().getTextureManager().release(value.texture()));
    }

    record Photo(UUID id, Path file, Instant taken, boolean drawing) {
        String date() {
            return DATE.format(taken);
        }
    }

    record Preview(Identifier texture, int width, int height) {
        void draw(GuiGraphicsExtractor graphics, int x, int y, int boxWidth, int boxHeight, boolean crop) {
            if (boxWidth <= 0 || boxHeight <= 0) return;
            if (crop) {
                float scale = Math.max((float) boxWidth / width, (float) boxHeight / height);
                int regionWidth = Math.min(width, Math.max(1, Math.round(boxWidth / scale)));
                int regionHeight = Math.min(height, Math.max(1, Math.round(boxHeight / scale)));
                PhoneDraw.blit(graphics, texture, x, y, boxWidth, boxHeight, (width - regionWidth) / 2f, (height - regionHeight) / 2f,
                        regionWidth, regionHeight, width, height);
            } else {
                float scale = Math.min((float) boxWidth / width, (float) boxHeight / height);
                int shownWidth = Math.max(1, Math.round(width * scale));
                int shownHeight = Math.max(1, Math.round(height * scale));
                PhoneDraw.blit(graphics, texture, x + (boxWidth - shownWidth) / 2, y + (boxHeight - shownHeight) / 2,
                        shownWidth, shownHeight, 0, 0, width, height, width, height);
            }
        }
    }

    private record Pin(UUID id) {}

    private record Capture(Screen screen, ClientLevel level, PhoneCameraFrame framing, Consumer<Photo> result) {}
}
