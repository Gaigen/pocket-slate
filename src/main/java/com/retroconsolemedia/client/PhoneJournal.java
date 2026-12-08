package com.retroconsolemedia.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

final class PhoneJournal {
    private final PhoneDataFile<Data> file = new PhoneDataFile<>("journal.json", Data.class);
    private Data data;

    PhoneJournal() {
        var saved = file.read();
        data = saved == null ? new Data(List.of(), List.of(), null, Map.of()) : saved.sanitized();
    }

    List<Note> notes() {
        return data.notes();
    }

    Note pinnedNote() {
        return note(data.pinnedNote());
    }

    Note note(UUID id) {
        if (id == null) return null;
        return notes().stream().filter(note -> note.id().equals(id)).findFirst().orElse(null);
    }

    boolean saveNote(Note note, boolean pin) {
        var notes = new ArrayList<>(notes());
        notes.removeIf(previous -> previous.id().equals(note.id()));
        notes.addFirst(note);
        return save(new Data(notes, data.waypoints(), pin ? note.id() : data.pinnedNote(), data.pinnedWaypoints()));
    }

    boolean deleteNote(UUID id) {
        var notes = notes().stream().filter(note -> !note.id().equals(id)).toList();
        return save(new Data(notes, data.waypoints(), id.equals(data.pinnedNote()) ? null : data.pinnedNote(),
                data.pinnedWaypoints()));
    }

    static String world(Minecraft minecraft) {
        if (minecraft.level == null) return null;
        if (minecraft.getSingleplayerServer() != null) {
            var folder = minecraft.getSingleplayerServer().getWorldPath(LevelResource.ROOT).normalize().getFileName();
            return folder == null ? null : "save:" + folder;
        }
        var server = minecraft.getCurrentServer();
        return server == null ? null : "server:" + server.ip.toLowerCase(Locale.ROOT);
    }

    List<Waypoint> waypoints(String world) {
        return data.waypoints().stream().filter(point -> point.world().equals(world)).toList();
    }

    Waypoint waypoint(UUID id) {
        if (id == null) return null;
        return data.waypoints().stream().filter(point -> point.id().equals(id)).findFirst().orElse(null);
    }

    Waypoint pinnedWaypoint(String world) {
        return world == null ? null : waypoint(data.pinnedWaypoints().get(world));
    }

    boolean saveWaypoint(Waypoint waypoint) {
        var waypoints = new ArrayList<>(data.waypoints());
        waypoints.removeIf(previous -> previous.id().equals(waypoint.id()));
        waypoints.addFirst(waypoint);
        return save(new Data(data.notes(), waypoints, data.pinnedNote(), data.pinnedWaypoints()));
    }

    boolean isTracking(Waypoint waypoint) {
        return waypoint.id().equals(data.pinnedWaypoints().get(waypoint.world()));
    }

    boolean track(Waypoint waypoint, boolean active) {
        var pinned = new HashMap<>(data.pinnedWaypoints());
        if (active) pinned.put(waypoint.world(), waypoint.id());
        else pinned.remove(waypoint.world(), waypoint.id());
        return save(new Data(data.notes(), data.waypoints(), data.pinnedNote(), pinned));
    }

    boolean deleteWaypoint(Waypoint waypoint) {
        var waypoints = data.waypoints().stream().filter(point -> !point.id().equals(waypoint.id())).toList();
        var notes = notes().stream().map(note -> waypoint.id().equals(note.waypoint())
                ? new Note(note.id(), note.title(), note.body(), null) : note).toList();
        var pinned = new HashMap<>(data.pinnedWaypoints());
        pinned.remove(waypoint.world(), waypoint.id());
        return save(new Data(notes, waypoints, data.pinnedNote(), pinned));
    }

    private boolean save(Data value) {
        if (!file.write(value)) return false;
        data = value.sanitized();
        return true;
    }

    record Note(UUID id, String title, String body, UUID waypoint) {}

    record Waypoint(UUID id, String world, String dimension, String title, int x, int y, int z) {
        Component coordinates() {
            return Component.literal(x + "  " + y + "  " + z);
        }

        Component dimensionName() {
            return switch (dimension) {
                case "minecraft:overworld" -> PhoneAppScreen.text("waypoints.overworld");
                case "minecraft:the_nether" -> PhoneAppScreen.text("waypoints.nether");
                case "minecraft:the_end" -> PhoneAppScreen.text("waypoints.end");
                default -> Component.literal(dimension);
            };
        }

    }

    private record Data(List<Note> notes, List<Waypoint> waypoints, UUID pinnedNote, Map<String, UUID> pinnedWaypoints) {
        Data sanitized() {
            var safeNotes = notes == null ? List.<Note>of() : notes.stream()
                    .filter(note -> note != null && note.id() != null && note.title() != null && note.body() != null).toList();
            var safePoints = waypoints == null ? List.<Waypoint>of() : waypoints.stream()
                    .filter(point -> point != null && point.id() != null && point.title() != null
                            && point.world() != null && point.dimension() != null).toList();
            var safePinned = new HashMap<String, UUID>();
            if (pinnedWaypoints != null) {
                for (var point : safePoints) {
                    if (Objects.equals(pinnedWaypoints.get(point.world()), point.id())) safePinned.put(point.world(), point.id());
                }
            }
            return new Data(safeNotes, safePoints, pinnedNote, Map.copyOf(safePinned));
        }
    }
}
