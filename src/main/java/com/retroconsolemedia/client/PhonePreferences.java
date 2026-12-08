package com.retroconsolemedia.client;

import com.retroconsolemedia.client.PhoneHomeLayout.WidgetSize;
import com.retroconsolemedia.RetroConsoleMedia;
import com.retroconsolemedia.api.client.PhoneOrientation;
import com.retroconsolemedia.api.client.PhoneTheme;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;

final class PhonePreferences {
    private static final int PREVIOUS_GRID_COLUMNS = 3;
    private static final int PREVIOUS_GRID_SLOTS = 9;
    private static final int PREVIOUS_DOCK_SLOTS = 2;
    private final PhoneDataFile<State> file = new PhoneDataFile<>("phone.json", State.class);
    private State state;
    private CaseColour caseColour = CaseColour.GRAPHITE;
    private boolean localClock;

    PhonePreferences() {
        state = load();
    }

    enum CaseColour {
        GRAPHITE(0xFF9CA89C, 0xFF242A27), LINEN(0xFFE7DABA, 0xFF54493B), PINE(0xFF9BB9A9, 0xFF213E34);

        final int edge;
        final int body;

        CaseColour(int edge, int body) {
            this.edge = edge;
            this.body = body;
        }
    }

    CaseColour caseColour() { return caseColour; }

    boolean usesLocalClock() { return localClock; }

    void updateCaseAndClock(CaseColour colour, boolean local) {
        caseColour = colour;
        localClock = local;
    }

    Accent accent() {
        return state.accent();
    }

    Wallpaper wallpaper() {
        return state.wallpaper();
    }

    PhoneThemes themePreset() {
        return state.theme();
    }

    PhoneTheme theme() {
        return themePreset().palette;
    }

    boolean select(PhoneThemes requested) {
        return themePreset() == requested || save(new State(requested, accent(), wallpaper(), state.home(), state.widgetSizes()));
    }

    PhoneHomeLayout layout() {
        return new PhoneHomeLayout(state.home(), state.widgetSizes());
    }

    boolean select(Accent requested) {
        return accent() == requested || save(new State(themePreset(), requested, wallpaper(), state.home(), state.widgetSizes()));
    }

    boolean select(Wallpaper requested) {
        return wallpaper() == requested || save(new State(themePreset(), accent(), requested, state.home(), state.widgetSizes()));
    }

    EditResult swap(int from, int to) {
        String[] home = state.home().clone();
        String previous = home[to];
        home[to] = home[from];
        home[from] = previous;
        return saveLayout(new PhoneHomeLayout(home, state.widgetSizes()));
    }

    EditResult setPin(int slot, String key) {
        String[] home = state.home().clone();
        var sizes = new HashMap<>(state.widgetSizes());
        if (key != null) {
            for (int i = 0; i < home.length; i++) {
                if (i != slot && key.equals(home[i])) home[i] = null;
            }
        }
        if (home[slot] != null && !home[slot].equals(key)) sizes.remove(home[slot]);
        home[slot] = key;
        return saveLayout(new PhoneHomeLayout(home, sizes));
    }

    EditResult cycleWidgetSize(int slot) {
        var current = layout();
        String key = current.pins()[slot];
        var original = current.sizeAt(slot);
        for (var size = original.next(); size != original; size = size.next()) {
            var sizes = new HashMap<>(current.widgetSizes());
            sizes.put(key, size);
            var proposed = new PhoneHomeLayout(current.pins(), sizes);
            if (proposed.occupiedGrid() != null) return saveLayout(proposed);
        }
        return EditResult.NO_SPACE;
    }

    private EditResult saveLayout(PhoneHomeLayout layout) {
        if (layout.occupiedGrid() == null) return EditResult.NO_SPACE;
        var updated = new State(themePreset(), accent(), wallpaper(), layout.pins(), Map.copyOf(layout.widgetSizes()));
        return save(updated) ? EditResult.SAVED : EditResult.WRITE_FAILED;
    }

    EditResult pinWidget(String key) {
        var home = layout();
        if (Arrays.asList(home.pins()).contains(key)) return EditResult.SAVED;
        int[] occupied = home.occupiedGrid();
        for (int slot = 0; slot < occupied.length; slot++) {
            if (occupied[slot] < 0) return setPin(slot, key);
        }
        return EditResult.NO_SPACE;
    }

    private State load() {
        var saved = file.read();
        if (saved == null) return new State(PhoneThemes.PAPER, legacyAccent(), Wallpaper.FOREST, defaultHome(), Map.of());

        var theme = saved.theme() == null ? PhoneThemes.PAPER : saved.theme();
        var accent = saved.accent() == null ? Accent.AMBER : saved.accent();
        var wallpaper = saved.wallpaper() == null ? Wallpaper.GRAPHITE : saved.wallpaper();
        String[] home = readPins(saved.home());
        var keys = new HashSet<String>();
        for (int i = 0; i < home.length; i++) {
            String key = home[i];
            if (key == null) continue;
            boolean widgetInDock = PhoneHomeLayout.isDockSlot(i) && PhoneHomeLayout.isWidget(key);
            if (!validKey(key) || widgetInDock || !keys.add(key)) home[i] = null;
        }
        var sizes = new HashMap<String, WidgetSize>();
        var layout = new PhoneHomeLayout(home, sizes);
        if (saved.widgetSizes() != null) {
            for (String key : home) {
                if (!PhoneHomeLayout.isWidget(key)) continue;
                WidgetSize size = saved.widgetSizes().get(key);
                if (size == null) continue;
                sizes.put(key, size);
                if (layout.occupiedGrid() == null) sizes.remove(key);
            }
        }
        return new State(theme, accent, wallpaper, home, Map.copyOf(sizes));
    }

    private static String[] readPins(String[] saved) {
        if (saved == null) return defaultHome();
        if (saved.length != PREVIOUS_GRID_SLOTS + PREVIOUS_DOCK_SLOTS) {
            return Arrays.copyOf(saved, PhoneHomeLayout.TOTAL_SLOTS);
        }

        String[] migrated = new String[PhoneHomeLayout.TOTAL_SLOTS];
        for (int slot = 0; slot < PREVIOUS_GRID_SLOTS; slot++) {
            int row = slot / PREVIOUS_GRID_COLUMNS;
            int column = slot % PREVIOUS_GRID_COLUMNS;
            migrated[row * PhoneHomeLayout.COLUMNS + column] = saved[slot];
        }
        System.arraycopy(saved, PREVIOUS_GRID_SLOTS, migrated, PhoneHomeLayout.GRID_SLOTS, PREVIOUS_DOCK_SLOTS);
        return migrated;
    }

    private static String[] defaultHome() {
        String[] home = new String[PhoneHomeLayout.TOTAL_SLOTS];
        home[0] = "widget:world_day";
        home[PhoneHomeLayout.GRID_SLOTS] = "app:retroconsole_media:settings";
        return home;
    }

    private static boolean validKey(String key) {
        if (key.startsWith("app:")) return ResourceLocation.tryParse(key.substring(4)) != null;
        return PhoneTile.isWidgetKey(key);
    }

    private Accent legacyAccent() {
        Path previous = file.sibling("accent.txt");
        if (Files.notExists(previous)) return Accent.AMBER;
        try {
            return Accent.valueOf(Files.readString(previous).strip().toUpperCase(Locale.ROOT));
        } catch (IOException | IllegalArgumentException error) {
            PhoneApps.LOGGER.warn("Could not read the previous phone accent from {}", previous, error);
            return Accent.AMBER;
        }
    }

    private boolean save(State requested) {
        if (!file.write(requested)) return false;
        state = requested;
        return true;
    }

    private record State(PhoneThemes theme, Accent accent, Wallpaper wallpaper, String[] home, Map<String, WidgetSize> widgetSizes) {}

    enum EditResult {
        SAVED, NO_SPACE, WRITE_FAILED
    }

    enum Accent {
        AMBER(0xFFE7AF66),
        MINT(0xFFA8BEAB),
        BLUE(0xFF9FBBD7);

        final int colour;

        Accent(int colour) {
            this.colour = colour;
        }

        Component title() {
            return Component.translatable("screen.retroconsole_media.accent." + name().toLowerCase(Locale.ROOT));
        }
    }

    enum Wallpaper {
        GRAPHITE, FOREST, SUNSET;

        Component title() {
            return Component.translatable("screen.retroconsole_media.wallpaper." + name().toLowerCase(Locale.ROOT));
        }

        ResourceLocation texture(PhoneOrientation orientation) {
            String type = name().toLowerCase(Locale.ROOT);
            String layout = orientation == PhoneOrientation.LANDSCAPE ? "wide" : "tall";
            return ResourceLocation.fromNamespaceAndPath(RetroConsoleMedia.MOD_ID,
                    "textures/gui/wallpapers/" + type + "_" + layout + ".png");
        }
    }
}
