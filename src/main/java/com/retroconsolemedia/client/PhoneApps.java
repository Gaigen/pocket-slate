package com.retroconsolemedia.client;

import com.retroconsolemedia.RetroConsoleMedia;
import com.retroconsolemedia.api.client.PhoneApp;
import com.retroconsolemedia.api.client.PhoneAppContext;
import com.retroconsolemedia.api.client.PhoneHeldApp;
import com.retroconsolemedia.api.client.PhoneWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

final class PhoneApps {
    static final Logger LOGGER = LoggerFactory.getLogger(RetroConsoleMedia.MOD_ID);
    private static final Set<ResourceLocation> WIDGET_FAILURES = new HashSet<>();

    private PhoneApps() {}

    static Registry load(PhonePreferences preferences, PhoneJournal journal, PhoneTimer timer, PhonePhotos photos,
                         Iterable<RetroConsoleMediaClient.Module> modules) {
        Map<ResourceLocation, PhoneApp> apps = new LinkedHashMap<>();
        Map<ResourceLocation, PhoneWidget> widgets = new LinkedHashMap<>();
        List<PhoneHeldApp> heldApps = new ArrayList<>();
        add(apps, "notes", context -> new PhoneNotesScreen(context, preferences, journal));
        add(apps, "waypoints", context -> new PhoneWaypointsScreen(context, preferences, journal));
        add(apps, "clock", context -> new PhoneClockScreen(context, preferences, timer));
        add(apps, "camera", context -> new PhoneCameraScreen(context, preferences, photos));
        add(apps, "gallery", context -> new PhoneGalleryScreen(context, preferences, photos));
        add(apps, "settings", context -> new PhoneSettingsScreen(context, preferences));
        add(apps, "weather", context -> new PhoneWeatherScreen(context, preferences));
        add(apps, "remote", context -> new PhoneRemoteScreen(context, preferences));

        for (var module : modules) {
            Map<ResourceLocation, PhoneApp> pendingApps = new LinkedHashMap<>();
            Map<ResourceLocation, PhoneWidget> pendingWidgets = new LinkedHashMap<>();
            String provider = module.provider();
            try {
                var entrypoint = module.entrypoint().get();
                entrypoint.registerApps(app -> {
                    var id = Objects.requireNonNull(app, "app").id();
                    if (apps.containsKey(id) || pendingApps.putIfAbsent(id, app) != null) {
                        throw new IllegalArgumentException("Duplicate phone app " + id);
                    }
                });
                entrypoint.registerWidgets(widget -> {
                    var id = Objects.requireNonNull(widget, "widget").id();
                    if (widgets.containsKey(id) || pendingWidgets.putIfAbsent(id, widget) != null) {
                        throw new IllegalArgumentException("Duplicate phone widget " + id);
                    }
                });
                List<PhoneHeldApp> pendingHeld = new ArrayList<>();
                entrypoint.registerHeldApps(app -> pendingHeld.add(Objects.requireNonNull(app, "held app")));
                apps.putAll(pendingApps);
                heldApps.addAll(pendingHeld);
                widgets.putAll(pendingWidgets);
            } catch (RuntimeException | LinkageError error) {
                LOGGER.warn("Could not register phone apps and widgets from {}", provider, error);
            }
        }
        return new Registry(List.copyOf(apps.values()), List.copyOf(widgets.values()), List.copyOf(heldApps));
    }

    static PhoneWidget.Content readWidget(PhoneWidget widget) {
        try {
            var content = Objects.requireNonNull(widget.content().get(), "Phone widget content");
            WIDGET_FAILURES.remove(widget.id());
            return content;
        } catch (RuntimeException | LinkageError error) {
            if (WIDGET_FAILURES.add(widget.id())) LOGGER.warn("Could not read phone widget {}", widget.id(), error);
            return new PhoneWidget.Content(Component.literal("—"));
        }
    }

    record Registry(List<PhoneApp> apps, List<PhoneWidget> widgets, List<PhoneHeldApp> heldApps) {
        void open(Minecraft minecraft, PhoneAppContext context) {
            var handset = minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getItemInHand(context.hand());
            var owner = displayOwner(minecraft, handset);
            var resumed = resume(minecraft, context, owner);
            if (resumed != null) minecraft.setScreen(resumed);
            else if (owner == null) minecraft.setScreen(context.home());
        }

        PhoneHeldApp displayOwner(Minecraft minecraft, ItemStack handset) {
            for (var app : heldApps) {
                if (app.ownsDisplay(minecraft, handset)) return app;
            }
            return null;
        }

        Screen resume(Minecraft minecraft, PhoneAppContext context, PhoneHeldApp owner) {
            if (owner != null) return resumeApp(minecraft, context, owner);
            for (var app : heldApps) {
                var screen = resumeApp(minecraft, context, app);
                if (screen != null) return screen;
            }
            return null;
        }

        private Screen resumeApp(Minecraft minecraft, PhoneAppContext context, PhoneHeldApp app) {
            try {
                return app.resume(minecraft, context);
            } catch (RuntimeException | LinkageError error) {
                LOGGER.warn("Could not resume phone app {}", app.getClass().getName(), error);
                return null;
            }
        }

        PhoneHeldApp.Frame heldFrame(Minecraft minecraft, ItemStack handset) {
            var owner = displayOwner(minecraft, handset);
            if (owner != null) {
                var frame = owner.frame(minecraft, handset);
                return frame != null ? frame : PhoneHeldApp.Frame.waiting(null);
            }
            for (var app : heldApps) {
                var frame = app.frame(minecraft, handset);
                if (frame != null) return frame;
            }
            return null;
        }
    }

    private static void add(Map<ResourceLocation, PhoneApp> apps, String name, Function<PhoneAppContext, Screen> open) {
        var id = ResourceLocation.fromNamespaceAndPath(RetroConsoleMedia.MOD_ID, name);
        var icon = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "textures/gui/apps/" + name + ".png");
        apps.put(id, new PhoneApp(id, PhoneAppScreen.text("app." + name), icon, open));
    }
}
