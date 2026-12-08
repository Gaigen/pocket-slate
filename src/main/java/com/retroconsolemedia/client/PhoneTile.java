package com.retroconsolemedia.client;

import com.retroconsolemedia.api.client.PhoneApp;
import com.retroconsolemedia.api.client.PhoneAppContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

record PhoneTile(String key, Component label, ResourceLocation icon, Widget widget, PhoneApp app) {
    static final String NOTE_WIDGET = "widget:note";
    static final String WAYPOINT_WIDGET = "widget:waypoint";
    static final String TIMER_WIDGET = "widget:timer";
    static final String PHOTO_WIDGET = "widget:photo";
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    static PhoneTile app(PhoneApp app) {
        return new PhoneTile("app:" + app.id(), app.title(), app.icon(), null, app);
    }

    static boolean isWidgetKey(String key) {
        return switch (key) {
            case "widget:clock", "widget:world_day", NOTE_WIDGET, WAYPOINT_WIDGET, TIMER_WIDGET, PHOTO_WIDGET -> true;
            default -> key.startsWith("widget:addon:") && ResourceLocation.tryParse(key.substring("widget:addon:".length())) != null;
        };
    }

    static List<PhoneTile> widgets(PhonePreferences preferences, PhoneJournal journal, PhoneTimer timer, PhonePhotos photos,
                                   PhoneApps.Registry registry) {
        Function<PhoneAppContext, Screen> clock = context -> new PhoneClockScreen(context, preferences, timer);
        var widgets = new ArrayList<>(List.of(
                widget("widget:clock", "clock",
                        () -> new Readout(clockTime(), List.of(PhoneClockScreen.worldTime(Minecraft.getInstance()))), clock),
                widget("widget:world_day", "world_day",
                        () -> new Readout(worldDay(), List.of(PhoneClockScreen.worldTime(Minecraft.getInstance()))), clock),
                widget(NOTE_WIDGET, "note", () -> {
                    var note = journal.pinnedNote();
                    var title = note == null ? PhoneAppScreen.text("notes.empty_short") : Component.literal(note.title());
                    return Readout.shortcut(title);
                }, context -> new PhoneNotesScreen(context, preferences, journal).openPinned()),
                widget(WAYPOINT_WIDGET, "waypoint", () -> {
                    var minecraft = Minecraft.getInstance();
                    var point = journal.pinnedWaypoint(PhoneJournal.world(minecraft));
                    if (point == null) return new Readout(PhoneAppScreen.text("waypoints.empty_short"));
                    var navigation = PhoneNavigation.toward(point, minecraft, 1);
                    return new Readout(navigation.label(), List.of(Component.literal(point.title())), navigation, null, false);
                }, context -> new PhoneWaypointsScreen(context, preferences, journal)
                        .openPinned(PhoneJournal.world(Minecraft.getInstance()))),
                widget(TIMER_WIDGET, "timer",
                        () -> new Readout(Component.literal(timer.display())), clock),
                widget(PHOTO_WIDGET, "photo", () -> {
                    var photo = photos.pinned();
                    var preview = photos.preview(Minecraft.getInstance(), photo);
                    return preview == null ? Readout.shortcut(PhoneAppScreen.text("gallery.choose"))
                            : new Readout(PhoneAppScreen.text("gallery.photo_at", photo.date()), List.of(), null, preview, false);
                }, context -> {
                    var gallery = new PhoneGalleryScreen(context, preferences, photos);
                    var photo = photos.pinned();
                    return photo == null ? gallery : gallery.view(photo);
                })));
        for (var addon : registry.widgets()) {
            var app = registry.apps().stream().filter(entry -> entry.id().equals(addon.appId())).findFirst().orElse(null);
            widgets.add(new PhoneTile("widget:addon:" + addon.id(), addon.title(), null, new Widget(() -> {
                var content = PhoneApps.readWidget(addon);
                var detail = content.detail();
                return detail.getString().isBlank() ? new Readout(content.value()) : new Readout(content.value(), List.of(detail));
            }, null), app));
        }
        return List.copyOf(widgets);
    }

    private static PhoneTile widget(String key, String title, Supplier<Readout> content,
                                    Function<PhoneAppContext, Screen> open) {
        return new PhoneTile(key, PhoneAppScreen.text("widget." + title), null, new Widget(content, open), null);
    }

    static Component clockTime() {
        return Component.literal(LocalTime.now().format(CLOCK));
    }

    private static Component worldDay() {
        var level = Minecraft.getInstance().level;
        if (level == null) return Component.literal("—");
        long day = Math.max(1L, Math.floorDiv(level.getDayTime(), 24000L) + 1);
        return PhoneAppScreen.text("widget.day", day);
    }

    record Widget(Supplier<Readout> content, Function<PhoneAppContext, Screen> open) {}

    record Readout(Component primary, List<Component> details, PhoneNavigation navigation, PhonePhotos.Preview photo, boolean shortcut) {
        Readout(Component primary, List<Component> details) {
            this(primary, details, null, null, false);
        }

        Readout(Component primary) {
            this(primary, List.of());
        }

        static Readout shortcut(Component title) {
            return new Readout(title, List.of(), null, null, true);
        }
    }
}
