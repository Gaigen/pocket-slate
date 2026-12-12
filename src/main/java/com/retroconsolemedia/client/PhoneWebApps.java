package com.retroconsolemedia.client;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.retroconsolemedia.RetroConsoleMedia;
import com.retroconsolemedia.api.client.PhoneApp;
import com.retroconsolemedia.api.client.PhoneAppContext;
import com.retroconsolemedia.api.client.PhoneWidget;
import com.retroconsolemedia.remote.PhoneRemote;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Base64;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/** Adapts the local web UI to the same records and timer used by the in-game phone. */
final class PhoneWebApps {
    private static byte[] encodePng(NativeImage image) throws java.io.IOException {
        var rgb = new java.awt.image.BufferedImage(image.getWidth(), image.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) rgb.setRGB(x, y, image.getPixel(x, y));
        }
        try (var bytes = new java.io.ByteArrayOutputStream()) {
            if (!javax.imageio.ImageIO.write(rgb, "PNG", bytes)) throw new java.io.IOException("No PNG writer");
            return bytes.toByteArray();
        }
    }

    private static final Gson JSON = new Gson();
    private final PhonePreferences preferences;
    private final PhoneJournal journal;
    private final PhoneTimer timer;
    private final PhonePhotos photos;
    private final PhoneWebCamera camera;
    private final PhoneActivity activity;
    private final IntPredicate acceptHeldLayout;
    private final IntPredicate acceptOpeningLayout;
    private final PhoneAppChrome.LauncherFrame launcherFrame;
    private final IntPredicate acceptAppFrameLayout;
    private final Predicate<PhoneBrowserScreen> ownsScreen;
    private final Supplier<InteractionHand> heldHand;
    private final Map<Identifier, PhoneApp> modules;
    private final Map<Identifier, PhoneWidget> widgets;

    PhoneWebApps(PhonePreferences preferences, PhoneJournal journal, PhoneTimer timer, PhonePhotos photos,
                 PhoneApps.Registry registry, PhoneWebCamera camera, PhoneActivity activity,
                 IntPredicate acceptHeldLayout, Predicate<PhoneBrowserScreen> ownsScreen, Supplier<InteractionHand> heldHand,
                 PhoneAppChrome.LauncherFrame launcherFrame, IntPredicate acceptAppFrameLayout,
                 IntPredicate acceptOpeningLayout) {
        this.preferences = preferences;
        this.journal = journal;
        this.timer = timer;
        this.photos = photos;
        this.camera = camera;
        this.activity = activity;
        this.acceptHeldLayout = acceptHeldLayout;
        this.acceptOpeningLayout = acceptOpeningLayout;
        this.launcherFrame = launcherFrame;
        this.acceptAppFrameLayout = acceptAppFrameLayout;
        this.ownsScreen = ownsScreen;
        this.heldHand = heldHand;
        this.modules = registry.apps().stream().filter(app -> !app.id().getNamespace().equals(RetroConsoleMedia.MOD_ID))
                .collect(Collectors.toUnmodifiableMap(PhoneApp::id, Function.identity()));
        this.widgets = registry.widgets().stream()
                .collect(Collectors.toUnmodifiableMap(PhoneWidget::id, Function.identity()));
    }

    CompletionStage<String> query(String message) {
        if (message.length() > 3_000_000) {
            return CompletableFuture.failedFuture(new IllegalArgumentException("Invalid phone message"));
        }
        var game = Minecraft.getInstance();
        return game.submit(() -> execute(game, JsonParser.parseString(message).getAsJsonObject()))
                .thenCompose(result -> result).thenApply(JSON::toJson);
    }

    private CompletionStage<JsonElement> execute(Minecraft game, JsonObject request) {
        var action = text(request, "action");
        if (action.equals("photo.image")) {
            var photo = requirePhoto(id(request));
            int edge = request.get("full").getAsBoolean() ? PhoneWebCamera.MAX_PHOTO_EDGE : 192;
            return CompletableFuture.supplyAsync(() -> JSON.toJsonTree(readPhoto(photo, edge)), Util.ioPool());
        }
        if (request.toString().length() > 32_000 && !action.equals("photo.save")) {
            throw new IllegalArgumentException("Invalid phone message");
        }
        if (action.equals("camera.capture")) {
            return camera.request(game).thenApply(shot -> JSON.toJsonTree(Map.of(
                    "id", shot.id().toString(), "preview", shot.preview())));
        }
        if (action.equals("camera.save")) return saveCameraPhoto(game, id(request));
        if (action.equals("photo.save")) return saveImage(game, request);
        if (action.equals("photo.delete")) {
            var photo = requirePhoto(id(request));
            return CompletableFuture.runAsync(() -> deleteFile(photo), Util.ioPool())
                    .thenCompose(ignored -> game.submit(() -> {
                        photos.removeDeleted(photo);
                        return JSON.toJsonTree(true);
                    }));
        }

        var screen = openScreen(game);
        Object result = switch (action) {
            case "initial" -> initial(game);
            case "state" -> liveState(game, request);
            case "module.open" -> openModule(game, text(request, "app"));
            case "remote.command" -> screen != null
                    && PhoneRemoteClient.command(game, screen.hand(), id(request),
                    PhoneRemote.Action.valueOf(text(request, "command")));
            case "note.new" -> UUID.randomUUID().toString();
            case "note.save" -> saveNote(request);
            case "note.delete" -> journal.deleteNote(id(request));
            case "mark.new" -> newMark(game);
            case "mark.save" -> saveMark(game, request);
            case "mark.track" -> journal.track(requireMark(game, id(request)), request.get("tracking").getAsBoolean());
            case "mark.delete" -> journal.deleteWaypoint(requireMark(game, id(request)));
            case "timer.toggle" -> toggleTimer(request);
            case "timer.reset" -> {
                timer.reset();
                yield timerState();
            }
            case "view" -> selectView(game, request);
            case "layout.ready" -> {
                int id = request.get("layoutId").getAsInt();
                yield acceptOpeningLayout.test(id) || screen != null && screen.acceptLayout(id);
            }
            case "held.ready" -> acceptHeldLayout.test(request.get("layoutId").getAsInt());
            case "app.frame.ready" -> acceptAppFrameLayout.test(request.get("layoutId").getAsInt());
            case "appearance" -> appearance(request);
            case "camera.layout" -> {
                var layout = new PhoneWebCamera.Layout(request.get("x").getAsFloat(), request.get("y").getAsFloat(),
                        request.get("width").getAsFloat(), request.get("height").getAsFloat(),
                        request.get("zoom").getAsInt(), request.get("filter").getAsInt(),
                        request.get("selfie").getAsBoolean());
                camera.layout(layout);
                if (screen != null) screen.cameraMode(layout.selfie());
                yield true;
            }
            case "camera.aim" -> {
                if (screen == null || !screen.cameraShown() || game.player == null) yield false;
                double x = request.get("x").getAsDouble(), y = request.get("y").getAsDouble();
                if (!Double.isFinite(x) || !Double.isFinite(y)) yield false;
                game.player.turn(Math.clamp(x, -180, 180), Math.clamp(screen.aimsSelfie() ? -y : y, -180, 180));
                yield true;
            }
            case "camera.discard" -> {
                camera.discard(id(request));
                yield true;
            }
            case "piano.note" -> {
                if (screen == null || !screen.pianoShown()) yield false;
                PhoneScreenShareClient.note(screen.hand(), request.get("pitch").getAsInt());
                yield true;
            }
            case "timer.sound" -> {
                timer.useCustomSound(request.get("custom").getAsBoolean());
                yield true;
            }
            default -> throw new IllegalArgumentException("Unknown phone action");
        };
        return CompletableFuture.completedFuture(JSON.toJsonTree(result));
    }

    private JsonObject initial(Minecraft game) {
        var data = state(game);
        data.add("notes", JSON.toJsonTree(journal.notes().stream().map(note -> Map.of(
                "id", note.id().toString(), "title", note.title(), "text", note.body())).toList()));
        var pinned = journal.pinnedNote();
        if (pinned != null) data.addProperty("pinnedNote", pinned.id().toString());
        String world = PhoneJournal.world(game);
        data.add("marks", JSON.toJsonTree(journal.waypoints(world)));
        var tracked = journal.pinnedWaypoint(world);
        if (tracked != null) data.addProperty("trackedMark", tracked.id().toString());
        data.add("photos", JSON.toJsonTree(photos.photos().stream().map(PhoneWebApps::photoData).toList()));
        data.add("modules", JSON.toJsonTree(modules.values().stream().sorted(java.util.Comparator.comparing(PhoneApp::id))
                .map(app -> Map.of("id", app.id().toString(), "title", app.title().getString(),
                        "icon", moduleIcon(game, app))).toList()));
        data.add("widgets", JSON.toJsonTree(widgets.values().stream().sorted(java.util.Comparator.comparing(PhoneWidget::id))
                .map(widget -> {
                    var appId = widget.appId();
                    var app = appId != null && modules.containsKey(appId) ? appId.toString() : "";
                    return Map.of("id", widget.id().toString(), "title", widget.title().getString(), "app", app);
                }).toList()));
        return data;
    }

    private JsonObject liveState(Minecraft game, JsonObject request) {
        var data = state(game);
        var readouts = new JsonObject();
        if (request.get("widgets") instanceof JsonArray wanted) {
            for (int i = 0; i < Math.min(wanted.size(), 24); i++) {
                var key = wanted.get(i);
                if (!key.isJsonPrimitive() || !key.getAsJsonPrimitive().isString()) continue;
                var id = Identifier.tryParse(key.getAsString());
                if (id == null || readouts.has(id.toString())) continue;
                var widget = widgets.get(id);
                if (widget == null) continue;
                var content = PhoneApps.readWidget(widget);
                readouts.add(id.toString(), JSON.toJsonTree(Map.of(
                        "value", content.value().getString(), "detail", content.detail().getString())));
            }
        }
        data.add("widgetReadouts", readouts);
        return data;
    }

    private JsonObject state(Minecraft game) {
        var data = new JsonObject();
        data.add("timer", timerState());
        data.addProperty("language", game.getLanguageManager().getSelected());
        var screen = openScreen(game);
        var hand = screen == null ? heldHand.get() : screen.hand();
        data.add("remote", JSON.toJsonTree(PhoneRemoteClient.view(game, hand)));
        data.add("distances", JSON.toJsonTree(activity.distances()));
        var weather = PhoneWeatherClient.read(game);
        data.add("weather", JSON.toJsonTree(Map.of("condition", weather.condition().key(),
                "current", weather.current().getString(), "biome", weather.biome().getString(),
                "next", weather.next().getString(), "remaining", weather.remaining().getString())));
        data.addProperty("world", PhoneJournal.world(game));
        if (game.level != null && game.player != null) {
            data.addProperty("dimension", game.level.dimension().identifier().toString());
            data.addProperty("x", game.player.getX());
            data.addProperty("z", game.player.getZ());
            data.addProperty("yaw", game.player.getYRot());
            long ticks = game.level.getDefaultClockTime();
            data.addProperty("worldMinutes", (Math.floorMod(ticks, 24000L) * 1440 / 24000 + 360) % 1440);
            data.addProperty("day", Math.floorDiv(ticks, 24000L) + 1);
        }
        return data;
    }

    private JsonObject timerState() {
        var value = new JsonObject();
        value.addProperty("status", timer.state().name());
        value.addProperty("remaining", (timer.remainingMillis() + 999) / 1000);
        return value;
    }

    private JsonObject toggleTimer(JsonObject request) {
        switch (timer.state()) {
            case PAUSED -> timer.resume();
            case RUNNING -> timer.pause();
            case IDLE, DONE -> timer.start(Math.clamp(request.get("duration").getAsInt(), 1, 5999));
        }
        PhoneHeldDisplay.showTimer();
        return timerState();
    }

    private boolean saveNote(JsonObject request) {
        UUID id = id(request);
        var previous = journal.note(id);
        var title = limit(text(request, "title"), 80);
        if (title.isBlank()) title = PhoneAppScreen.text("notes.untitled").getString();
        var note = new PhoneJournal.Note(id, title, limit(text(request, "text"), 8000),
                previous == null ? null : previous.waypoint());
        return journal.saveNote(note, request.get("pin").getAsBoolean());
    }

    private PhoneJournal.Waypoint newMark(Minecraft game) {
        var world = PhoneJournal.world(game);
        if (world == null || game.player == null || game.level == null) throw new IllegalStateException("No local world");
        var position = game.player.blockPosition();
        var point = new PhoneJournal.Waypoint(UUID.randomUUID(), world, game.level.dimension().identifier().toString(),
                PhoneAppScreen.text("waypoints.new").getString(), position.getX(), position.getY(), position.getZ());
        if (!journal.saveWaypoint(point)) throw new IllegalStateException("Could not save waypoint");
        return point;
    }

    private boolean saveMark(Minecraft game, JsonObject request) {
        var point = requireMark(game, id(request));
        var title = limit(text(request, "title").trim(), 64);
        if (title.isEmpty()) return false;
        return journal.saveWaypoint(new PhoneJournal.Waypoint(point.id(), point.world(), point.dimension(), title,
                point.x(), point.y(), point.z()));
    }

    private PhoneJournal.Waypoint requireMark(Minecraft game, UUID id) {
        var point = journal.waypoint(id);
        if (point == null || !point.world().equals(PhoneJournal.world(game))) {
            throw new IllegalArgumentException("Waypoint not available here");
        }
        return point;
    }

    private PhonePhotos.Photo requirePhoto(UUID id) {
        var photo = photos.find(id);
        if (photo == null) throw new IllegalArgumentException("Unknown phone photo");
        return photo;
    }

    private boolean appearance(JsonObject request) {
        var theme = switch (text(request, "theme")) {
            case "sand" -> PhoneThemes.PAPER;
            case "slate" -> PhoneThemes.GRAPHITE;
            default -> PhoneThemes.FOREST;
        };
        var colour = switch (text(request, "caseColor")) {
            case "linen" -> PhonePreferences.CaseColour.LINEN;
            case "pine" -> PhonePreferences.CaseColour.PINE;
            default -> PhonePreferences.CaseColour.GRAPHITE;
        };
        preferences.updateCaseAndClock(colour, text(request, "clockMode").equals("local"));
        return preferences.select(theme);
    }

    private boolean openModule(Minecraft game, String appId) {
        var screen = openScreen(game);
        if (screen == null) return false;
        var id = Identifier.tryParse(appId);
        if (id == null) return false;
        var app = modules.get(id);
        if (app == null) return false;
        var orientation = app.orientations().contains(screen.orientation()) ? screen.orientation()
                : app.orientations().iterator().next();
        try {
            var context = new PhoneAppContext(screen, orientation, preferences::theme, new PhoneAppChrome(orientation, preferences, launcherFrame),
                    screen.hand(), screen.hasHeldPointer());
            game.setScreen(Objects.requireNonNull(app.open().apply(context), "Phone module screen"));
            return true;
        } catch (RuntimeException | LinkageError error) {
            PhoneApps.LOGGER.warn("Could not open phone app {}", appId, error);
            return false;
        }
    }

    private static String moduleIcon(Minecraft game, PhoneApp app) {
        var resource = game.getResourceManager().getResource(app.icon());
        if (resource.isEmpty()) return "";
        try (var icon = resource.get().open()) {
            byte[] data = icon.readNBytes(65537);
            return data.length <= 65536 ? "data:image/png;base64," + Base64.getEncoder().encodeToString(data) : "";
        } catch (IOException error) {
            PhoneApps.LOGGER.warn("Could not read the app icon {}", app.icon(), error);
            return "";
        }
    }

    private PhoneBrowserScreen openScreen(Minecraft game) {
        return game.screen instanceof PhoneBrowserScreen screen && ownsScreen.test(screen) ? screen : null;
    }

    private boolean selectView(Minecraft game, JsonObject request) {
        var screen = openScreen(game);
        if (screen == null) return false;
        var view = text(request, "view");
        screen.selectView(view);
        camera.select(view.equals("camera"));
        switch (view) {
            case "notes" -> PhoneHeldDisplay.showNotes();
            case "note" -> {
                var note = journal.note(id(request));
                if (note != null) PhoneHeldDisplay.showNote(note.id());
            }
            case "marks" -> PhoneHeldDisplay.showWaypoints();
            case "mark" -> PhoneHeldDisplay.showWaypoint(requireMark(game, id(request)).id());
            case "timer" -> PhoneHeldDisplay.showTimer();
            case "gallery" -> PhoneHeldDisplay.showGallery();
            case "photo" -> {
                if (!text(request, "id").equals("capture-preview")) PhoneHeldDisplay.showPhoto(requirePhoto(id(request)).id());
            }
        }
        return true;
    }

    private CompletionStage<JsonElement> saveCameraPhoto(Minecraft game, UUID id) {
        var shot = camera.shot(id);
        return CompletableFuture.supplyAsync(() -> {
            try (var image = NativeImage.read(new ByteArrayInputStream(shot.png()))) {
                return photos.storeImage(image, false, shot.id());
            } catch (IOException error) {
                throw new IllegalStateException("Could not save phone photo", error);
            }
        }, Util.ioPool()).thenCompose(photo -> game.submit(() -> {
            camera.discard(id);
            photos.registerImage(photo);
            return JSON.toJsonTree(photoData(photo));
        }));
    }

    private CompletionStage<JsonElement> saveImage(Minecraft game, JsonObject request) {
        String source = text(request, "image");
        String prefix = "data:image/png;base64,";
        if (!source.startsWith(prefix)) return CompletableFuture.failedFuture(new IllegalArgumentException("Invalid image"));
        boolean drawing = text(request, "kind").equals("drawing");
        UUID replace = null;
        if (drawing && request.has("id")) {
            var existing = photos.find(id(request));
            if (existing != null && existing.drawing()) replace = existing.id();
        }
        UUID previous = replace;
        return CompletableFuture.supplyAsync(() -> {
            try (var image = NativeImage.read(new ByteArrayInputStream(Base64.getDecoder().decode(source.substring(prefix.length()))))) {
                return photos.storeImage(image, drawing, previous);
            } catch (IOException error) {
                throw new IllegalStateException("Could not save phone image", error);
            }
        }, Util.ioPool()).thenCompose(photo -> game.submit(() -> {
            photos.registerImage(photo);
            return JSON.toJsonTree(photoData(photo));
        }));
    }

    private static Map<String, String> photoData(PhonePhotos.Photo photo) {
        return Map.of("id", photo.id().toString(), "date", photo.date(), "kind", photo.drawing() ? "drawing" : "photo");
    }

    private static String readPhoto(PhonePhotos.Photo photo, int edge) {
        try (var source = NativeImage.read(Files.newInputStream(photo.file()))) {
            float scale = Math.min(1f, (float) edge / Math.max(source.getWidth(), source.getHeight()));
            if (scale == 1f) return "data:image/png;base64," + Base64.getEncoder().encodeToString(encodePng(source));
            int width = Math.max(1, Math.round(source.getWidth() * scale));
            int height = Math.max(1, Math.round(source.getHeight() * scale));
            try (var resized = new NativeImage(width, height, false)) {
                source.resizeSubRectTo(0, 0, source.getWidth(), source.getHeight(), resized);
                return "data:image/png;base64," + Base64.getEncoder().encodeToString(encodePng(resized));
            }
        } catch (IOException error) {
            throw new IllegalStateException("Could not read phone photo", error);
        }
    }

    private static void deleteFile(PhonePhotos.Photo photo) {
        try {
            Files.deleteIfExists(photo.file());
        } catch (IOException error) {
            throw new IllegalStateException("Could not delete phone photo", error);
        }
    }

    private static UUID id(JsonObject request) {
        return UUID.fromString(text(request, "id"));
    }

    private static String text(JsonObject request, String key) {
        return request.get(key).getAsString();
    }

    private static String limit(String value, int length) {
        return value.substring(0, Math.min(value.length(), length));
    }
}
