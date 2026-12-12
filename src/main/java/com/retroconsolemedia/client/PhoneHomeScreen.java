package com.retroconsolemedia.client;

import com.retroconsolemedia.RetroConsoleMedia;
import com.retroconsolemedia.api.client.PhoneApp;
import com.retroconsolemedia.api.client.PhoneOrientation;
import com.retroconsolemedia.client.PhoneHomeLayout.WidgetSize;
import com.retroconsolemedia.client.PhonePreferences.EditResult;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class PhoneHomeScreen extends PhonePanelScreen {
    private final List<PhoneTile> apps;
    private final List<PhoneTile> widgets;
    private final Map<String, PhoneTile> available;
    private final boolean editing;
    private final int selected;

    PhoneHomeScreen(PhoneOrientation orientation, PhonePreferences preferences, List<PhoneApp> apps,
                    List<PhoneTile> widgets, InteractionHand hand) {
        this(orientation, preferences, apps.stream().map(PhoneTile::app).toList(), widgets, false, -1, hand);
    }

    private PhoneHomeScreen(PhoneOrientation orientation, PhonePreferences preferences, List<PhoneTile> apps,
                            List<PhoneTile> widgets, boolean editing, int selected, InteractionHand hand) {
        super(Component.translatable("screen.retroconsole_media.home"), orientation, preferences);
        appHand = hand;
        this.apps = apps;
        this.widgets = widgets;
        this.available = Stream.concat(apps.stream(), widgets.stream())
                .collect(Collectors.toUnmodifiableMap(PhoneTile::key, tile -> tile));
        this.editing = editing;
        this.selected = selected;
    }

    private PhoneHomeScreen copy(boolean edit, int selection) {
        return new PhoneHomeScreen(orientation, preferences, apps, widgets, edit, selection, appHand);
    }

    @Override
    protected void init() {
        super.init();
        boolean landscape = orientation == PhoneOrientation.LANDSCAPE;
        int columns = landscape ? PhoneHomeLayout.ROWS : PhoneHomeLayout.COLUMNS;
        int rows = landscape ? PhoneHomeLayout.COLUMNS : PhoneHomeLayout.ROWS;
        int gridTop = 31;
        int gridWidth = (panelWidth - 24) / columns;
        int gridHeight = Math.min(42, (dockY() - panelY - gridTop - 11) / rows);
        var layout = preferences.layout();
        int[] occupied = layout.occupiedGrid();
        for (int slot = 0; slot < PhoneHomeLayout.GRID_SLOTS; slot++) {
            if (occupied[slot] >= 0 && occupied[slot] != slot) continue;
            int column = slot % PhoneHomeLayout.COLUMNS;
            int row = slot / PhoneHomeLayout.COLUMNS;
            int x = panelX + 12 + (landscape ? row : column) * gridWidth;
            int y = panelY + gridTop + (landscape ? column : row) * gridHeight;
            var size = layout.sizeAt(slot);
            int spanWidth = landscape ? size.rows : size.columns;
            int spanHeight = landscape ? size.columns : size.rows;
            addSlot(slot, layout.pins()[slot], x, y, gridWidth * spanWidth, gridHeight * spanHeight, true, size);
        }

        int dockWidth = (panelWidth - 24) / (PhoneHomeLayout.DOCK_SLOTS + 1);
        for (int i = 0; i < PhoneHomeLayout.DOCK_SLOTS; i++) {
            int slot = PhoneHomeLayout.GRID_SLOTS + i;
            addSlot(slot, layout.pins()[slot], panelX + 12 + i * dockWidth, dockY() + 2, dockWidth, 32, false, WidgetSize.SMALL);
        }
        int drawerX = panelX + 12 + PhoneHomeLayout.DOCK_SLOTS * dockWidth;
        var drawer = new PhoneTileButton(this, drawerX, dockY() + 2, dockWidth, 32,
                Component.translatable("screen.retroconsole_media.home.all"),
                Identifier.fromNamespaceAndPath(RetroConsoleMedia.MOD_ID, "textures/gui/phone/apps.png"),
                () -> minecraft.setScreen(new PhoneScreen(this, apps, widgets, -1)));
        drawer.active = !editing;
        addRenderableWidget(drawer);

        int right = panelX + panelWidth - 28;
        addRenderableWidget(new IconButton(right, panelY + 10, 17, editing ? "home.done" : "home.edit",
                editing ? "done" : "edit", () -> minecraft.setScreen(copy(!editing, -1))));
        if (editing && selected >= 0) {
            addRenderableWidget(new IconButton(right - 21, panelY + 10, 17, "home.remove", "remove", this::remove));
            if (PhoneHomeLayout.isWidget(layout.pins()[selected])) {
                var size = layout.sizeAt(selected);
                int wide = landscape ? size.rows : size.columns;
                int tall = landscape ? size.columns : size.rows;
                var resize = footer(Component.literal(wide + "×" + tall), right - 52, panelY + 9, 27,
                        () -> finishEdit(preferences.cycleWidgetSize(selected), selected));
                resize.setTooltip(Tooltip.create(Component.translatable("screen.retroconsole_media.home.resize")));
                addRenderableWidget(resize);
            }
        }
    }

    private void addSlot(int slot, String key, int x, int y, int width, int height, boolean showLabel,
                         WidgetSize size) {
        var tile = key == null ? null : available.get(key);
        if (tile == null && !editing) return;
        var button = new PhoneTileButton(this, x, y, width, height, tile, editing && selected == slot, showLabel, size,
                () -> pressSlot(slot, tile));
        addRenderableWidget(button);
    }

    private int dockY() {
        return panelY + panelHeight - 47;
    }

    private void pressSlot(int slot, PhoneTile tile) {
        if (!editing) {
            if (tile.app() != null) openApp(tile.app());
            else if (tile.widget().open() != null) {
                minecraft.setScreen(tile.widget().open().apply(appContext(orientation)));
            }
            return;
        }
        if (selected == slot) {
            minecraft.setScreen(copy(true, -1));
        } else if (selected >= 0) {
            var pins = preferences.layout().pins();
            boolean movesWidgetToDock = PhoneHomeLayout.isDockSlot(slot) && PhoneHomeLayout.isWidget(pins[selected]);
            boolean swapsWidgetIntoDock = PhoneHomeLayout.isDockSlot(selected) && PhoneHomeLayout.isWidget(pins[slot]);
            if (movesWidgetToDock || swapsWidgetIntoDock) {
                status = Component.translatable("screen.retroconsole_media.home.dock_apps");
                return;
            }
            finishEdit(preferences.swap(selected, slot), -1);
        } else if (tile != null) {
            minecraft.setScreen(copy(true, slot));
        } else {
            minecraft.setScreen(new PhoneScreen(this, apps, widgets, slot));
        }
    }

    private void remove() {
        finishEdit(preferences.setPin(selected, null), -1);
    }

    void pinFromCatalog(int slot, PhoneTile tile) {
        var edit = copy(true, -1);
        edit.showEditError(preferences.setPin(slot, tile.key()));
        minecraft.setScreen(edit);
    }

    private void finishEdit(EditResult result, int nextSelection) {
        if (result == EditResult.SAVED) minecraft.setScreen(copy(true, nextSelection));
        else showEditError(result);
    }

    private void showEditError(EditResult result) {
        switch (result) {
            case NO_SPACE -> status = Component.translatable("screen.retroconsole_media.home.no_space");
            case WRITE_FAILED -> showSaveFailure();
            case SAVED -> status = null;
        }
    }

    @Override
    public void onClose() {
        if (editing) minecraft.setScreen(copy(false, -1));
        else super.onClose();
    }

    @Override
    protected boolean showTitleBar() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        Component header = editing
                ? Component.translatable("screen.retroconsole_media.home.edit")
                : PhoneTile.clockTime();
        graphics.text(font, header, panelX + 12, panelY + 14, theme().home().text());
        if (!editing) {
            var held = PhoneAppScreen.text("held.current", PhoneHeldDisplay.currentAppLabel());
            float scale = 0.83f;
            int width = (int) ((panelWidth - 24) / scale);
            String label = held.getString();
            if (font.width(label) > width) label = font.plainSubstrByWidth(label, width - font.width("…")) + "…";
            var pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(panelX + 12, panelY + 23);
            pose.scale(scale, scale);
            graphics.text(font, label, 0, 0, theme().home().mutedText(), false);
            pose.popMatrix();
        }
        int y = dockY();
        int left = panelX + 10;
        int right = panelX + panelWidth - 10;
        PhoneTileButton.drawRoundedRect(graphics, left, y, right - left, 36, theme().home().subdued());
        renderStatus(graphics, y - 10);
    }

    private final class IconButton extends Button {
        private final Identifier texture;

        IconButton(int x, int y, int size, String label, String icon, Runnable action) {
            super(x, y, size, size, Component.translatable("screen.retroconsole_media." + label),
                    button -> action.run(), DEFAULT_NARRATION);
            texture = Identifier.fromNamespaceAndPath(RetroConsoleMedia.MOD_ID, "textures/gui/phone/" + icon + ".png");
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            int x = getX();
            int y = getY();
            boolean highlighted = active && isHoveredOrFocused();
            if (highlighted) graphics.fill(x, y, x + width, y + height, theme().home().card());
            int size = 13;
            PhoneDraw.blit(graphics, texture, x + (width - size) / 2, y + (height - size) / 2, size, size, 0, 0, 16, 16, 16, 16);
        }
    }
}
