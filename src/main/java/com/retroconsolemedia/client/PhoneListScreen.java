package com.retroconsolemedia.client;

import com.retroconsolemedia.api.client.PhoneAppContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import java.util.List;

abstract class PhoneListScreen extends PhoneAppScreen {
    private int page;
    private int pageCount;
    private boolean empty;

    PhoneListScreen(String title, PhoneAppContext context, PhonePreferences preferences) {
        super(title, context, preferences);
    }

    protected abstract List<Row> rows();

    protected Row primaryAction() {
        return null;
    }

    protected abstract String emptyMessage();

    protected int rowsTop() {
        return top();
    }

    protected int rowHeight() {
        return 30;
    }

    protected boolean rowCards() {
        return true;
    }

    @Override
    protected void init() {
        super.init();
        int y = rowsTop();
        var primary = primaryAction();
        var rows = rows();
        empty = rows.isEmpty();
        int limit = primary == null ? bottom() + 18 : bottom() - 7;
        int pageSize = Math.max(1, (limit - y) / rowHeight());
        if (rows.size() > pageSize) pageSize = Math.max(1, (limit - y - 22) / rowHeight());
        pageCount = Math.max(1, (rows.size() + pageSize - 1) / pageSize);
        page = Math.min(page, pageCount - 1);
        for (int i = page * pageSize; i < Math.min(rows.size(), (page + 1) * pageSize); i++) {
            addRenderableWidget(new RowButton(y, rows.get(i)));
            y += rowHeight();
        }

        if (primary != null) action(primary.label(), left(), bottom(), contentWidth(), Tone.PRIMARY, primary.open());
        if (pageCount > 1) {
            int pagerY = limit - 19;
            var prev = action(Component.literal("←"), left(), pagerY, 20, Tone.SOFT, () -> turn(-1));
            var next = action(Component.literal("→"), left() + contentWidth() - 20, pagerY, 20, Tone.SOFT, () -> turn(1));
            prev.active = page > 0;
            next.active = page + 1 < pageCount;
        }
    }

    private boolean turn(int delta) {
        int next = Math.clamp(page + delta, 0, pageCount - 1);
        if (page == next) return false;
        page = next;
        rebuildWidgets();
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        return vertical != 0 && turn(vertical > 0 ? -1 : 1) || super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        if (empty) {
            graphics.textWithWordWrap(font, text(emptyMessage()), left() + 5, rowsTop() + 8, contentWidth() - 10, palette().mutedText());
        }
    }

    record Row(Component label, Component detail, Runnable open) {
        Row(Component label, Runnable open) {
            this(label, null, open);
        }
    }

    private final class RowButton extends Button {
        private final Row row;

        RowButton(int y, Row row) {
            super(left(), y, contentWidth(), rowHeight() - 3, row.label(), button -> row.open().run(), DEFAULT_NARRATION);
            this.row = row;
            active = row.open() != null;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            int x = getX();
            int y = getY();
            boolean highlighted = active && isHoveredOrFocused();
            boolean cards = rowCards();
            if (cards || highlighted) shape(graphics, x, y, width, height, highlighted ? palette().subdued() : palette().card());
            if (highlighted && isFocused()) graphics.fill(x + 3, y + 2, x + 4, y + height - 2, theme().primary().focus());
            int start = x + (cards ? 8 : 4);
            int labelY = y + (row.detail() == null ? (height - 8) / 2 : 4);
            int available = width - (active && cards ? 23 : 12);
            graphics.text(font, fit(row.label(), available), start, labelY, palette().text(), false);
            if (row.detail() != null) {
                graphics.text(font, fit(row.detail(), available), start, labelY + 11, palette().mutedText(), false);
            }
            if (active && cards) graphics.text(font, "›", x + width - 12, y + (height - 8) / 2, palette().mutedText(), false);
        }
    }
}
