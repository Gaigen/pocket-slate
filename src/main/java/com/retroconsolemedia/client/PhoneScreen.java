package com.retroconsolemedia.client;

import com.retroconsolemedia.api.client.PhoneOrientation;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class PhoneScreen extends PhonePanelScreen {
    private final PhoneHomeScreen home;
    private final List<PhoneTile> apps;
    private final List<PhoneTile> widgets;
    private final int slot;
    private final boolean showingWidgets;
    private final int page;
    private int pageCount;
    private int activePage;

    PhoneScreen(PhoneHomeScreen home, List<PhoneTile> apps, List<PhoneTile> widgets, int slot) {
        this(home, apps, widgets, slot, false, 0);
    }

    private PhoneScreen(PhoneHomeScreen home, List<PhoneTile> apps, List<PhoneTile> widgets, int slot,
                        boolean showingWidgets, int page) {
        super(Component.translatable(showingWidgets
                        ? "screen.retroconsole_media.widgets" : "screen.retroconsole_media.phone"),
                home.orientation, home.preferences);
        this.home = home;
        appHand = home.appHand;
        this.apps = apps;
        this.widgets = widgets;
        this.slot = slot;
        this.showingWidgets = showingWidgets;
        this.page = page;
    }

    private boolean picking() {
        return slot >= 0;
    }

    @Override
    protected void init() {
        super.init();
        int columns = orientation == PhoneOrientation.LANDSCAPE ? 6 : PhoneHomeLayout.COLUMNS;
        int rows = orientation == PhoneOrientation.LANDSCAPE || panelHeight < 205 ? 2 : 3;
        int pageSize = columns * rows;
        List<PhoneTile> tiles = showingWidgets ? widgets : apps;
        pageCount = Math.max(1, (tiles.size() + pageSize - 1) / pageSize);

        int gap = 3;
        int tileWidth = (panelWidth - 24 - (columns - 1) * gap) / columns;
        int remaining = panelHeight - (pageCount > 1 ? 98 : 76);
        int tileHeight = Math.min(60, (remaining - (rows - 1) * gap) / rows);
        activePage = Math.min(page, pageCount - 1);
        int offset = activePage * pageSize;
        for (int i = 0; i < pageSize && offset + i < tiles.size(); i++) {
            int x = panelX + 12 + i % columns * (tileWidth + gap);
            int y = panelY + 36 + i / columns * (tileHeight + gap);
            var tile = tiles.get(offset + i);
            addRenderableWidget(new PhoneTileButton(this, x, y, tileWidth, tileHeight, tile, false, true, () -> {
                if (picking()) home.pinFromCatalog(slot, tile);
                else openApp(tile.app());
            }));
        }

        int footer = panelY + panelHeight - 31;
        if (pageCount > 1) {
            int y = footer - 22;
            var previous = navigation(panelX + 14, y, -1, "←", "previous");
            var next = navigation(panelX + panelWidth - 39, y, 1, "→", "next");
            previous.active = activePage > 0;
            next.active = activePage + 1 < pageCount;
            addRenderableWidget(previous);
            addRenderableWidget(next);
        }
        if (picking() && !PhoneHomeLayout.isDockSlot(slot)) {
            int half = (panelWidth - 34) / 2;
            addRenderableWidget(footer(showingWidgets ? "home.apps" : "widgets", panelX + 14, footer, half,
                    () -> minecraft.setScreen(new PhoneScreen(home, apps, widgets, slot, !showingWidgets, 0))));
            addRenderableWidget(footer("back", panelX + 20 + half, footer, half, this::onClose));
        } else {
            addRenderableWidget(footer("back", width / 2 - 47, footer, 94, this::onClose));
        }
    }

    private Button navigation(int x, int y, int step, String arrow, String key) {
        return Button.builder(Component.literal(arrow),
                        button -> minecraft.setScreen(new PhoneScreen(home, apps, widgets, slot, showingWidgets, activePage + step)))
                .bounds(x, y, 25, 16)
                .tooltip(Tooltip.create(Component.translatable("screen.retroconsole_media.page." + key)))
                .build();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        if (pageCount > 1) {
            graphics.centeredText(font, (activePage + 1) + " / " + pageCount, width / 2,
                    panelY + panelHeight - 49, theme().home().mutedText());
        }
        renderStatus(graphics, panelY + panelHeight - (pageCount > 1 ? 65 : 43));
    }

    @Override
    public void onClose() {
        minecraft.setScreen(home);
    }
}
