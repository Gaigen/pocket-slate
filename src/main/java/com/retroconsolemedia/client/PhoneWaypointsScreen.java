package com.retroconsolemedia.client;

import com.retroconsolemedia.api.client.PhoneAppContext;
import com.retroconsolemedia.client.PhoneJournal.Waypoint;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.UUID;

final class PhoneWaypointsScreen extends PhoneListScreen {
    private final PhoneJournal journal;

    PhoneWaypointsScreen(PhoneAppContext context, PhonePreferences preferences, PhoneJournal journal) {
        super("app.waypoints", context, preferences);
        this.journal = journal;
    }

    @Override
    protected void init() {
        super.init();
        PhoneHeldDisplay.showWaypoints();
    }

    Screen openPinned(String world) {
        var point = journal.pinnedWaypoint(world);
        return point == null ? this : openLinkedPoint(point);
    }

    Screen openLinkedPoint(Waypoint point) {
        return new WaypointView(context, point);
    }

    private Screen openPoint(Waypoint point) {
        return new WaypointView(context.withHome(this), point);
    }

    @Override
    protected Row primaryAction() {
        return new Row(text("waypoints.new"), () -> {
            String world = PhoneJournal.world(minecraft);
            if (world == null || minecraft.player == null || minecraft.level == null) {
                status = text("waypoints.unavailable");
                return;
            }
            var block = minecraft.player.blockPosition();
            var point = new Waypoint(UUID.randomUUID(), world, minecraft.level.dimension().identifier().toString(),
                    "", block.getX(), block.getY(), block.getZ());
            minecraft.setScreen(new WaypointEditor(context.withHome(this), point, false));
        });
    }

    @Override
    protected List<Row> rows() {
        return journal.waypoints(PhoneJournal.world(minecraft)).stream().map(point -> new Row(
                Component.literal(point.title()), point.dimensionName().copy().append(" · ").append(point.coordinates()),
                () -> minecraft.setScreen(openPoint(point)))).toList();
    }

    @Override
    protected String emptyMessage() {
        return "waypoints.empty";
    }

    private final class WaypointView extends PhoneAppScreen {
        private final Waypoint point;

        WaypointView(PhoneAppContext context, Waypoint point) {
            super("app.waypoints", context, PhoneWaypointsScreen.this.preferences);
            this.point = point;
        }

        @Override
        protected void init() {
            super.init();
            PhoneHeldDisplay.showWaypoint(point.id());
            headerAction("records.edit", () -> minecraft.setScreen(new WaypointEditor(
                    context.withHome(this), point, true)));
            boolean tracking = journal.isTracking(point);
            var trackingButton = primary(tracking ? "waypoints.stop" : "waypoints.start", () -> {
                if (!journal.track(point, !tracking)) {
                    showSaveFailure();
                    return;
                }
                status = null;
                if (!tracking) pinWidget(PhoneTile.WAYPOINT_WIDGET);
                rebuildWidgets();
            });
            trackingButton.active = tracking || point.world().equals(PhoneJournal.world(minecraft));
        }

        @Override
        public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            super.extractBackground(graphics, mouseX, mouseY, delta);
            int center = panelX + panelWidth / 2;
            int y = top();
            shape(graphics, left(), y, contentWidth(), 108, palette().card());
            centered(graphics, Component.literal(point.title()), center, y + 11, contentWidth() - 16, 1.4f, palette().text());
            centered(graphics, point.dimensionName(), center, y + 31, contentWidth() - 16, 1f, palette().mutedText());
            centered(graphics, point.coordinates(), center, y + 45, contentWidth() - 16, 1f, palette().text());
            graphics.fill(left() + 14, y + 59, left() + contentWidth() - 14, y + 60, palette().subdued());
            var navigation = PhoneNavigation.toward(point, minecraft, delta);
            PhoneCompass.render(graphics, center - 32, y + 64, 29, navigation, theme().display().text());
            centered(graphics, navigation.label(), center + 22, y + 74, contentWidth() - 62, 1.13f, theme().primary().fill());
            String key = journal.isTracking(point) ? "waypoints.tracking" : "waypoints.preview";
            centered(graphics, text(key), center, y + 97, contentWidth() - 10, 0.8f, palette().mutedText());
        }
    }

    private final class WaypointEditor extends PhoneAppScreen {
        private final Waypoint point;
        private final boolean existing;
        private String name;

        WaypointEditor(PhoneAppContext context, Waypoint point, boolean existing) {
            super(existing ? "records.edit" : "waypoints.new", context, PhoneWaypointsScreen.this.preferences);
            this.point = point;
            this.existing = existing;
            this.name = point.title();
        }

        @Override
        protected void init() {
            super.init();
            var field = input("waypoints.name", top(), 40, name);
            field.setResponder(value -> name = value);
            if (!existing) setInitialFocus(field);
            primary("records.save", this::save);
            if (existing) headerAction("records.delete", () -> confirmDelete(() -> {
                if (journal.deleteWaypoint(point)) minecraft.setScreen(PhoneWaypointsScreen.this);
                else showSaveFailure();
            }));
        }

        private void save() {
            if (name.isBlank()) {
                status = text("records.need_name");
                return;
            }
            var updated = new Waypoint(point.id(), point.world(), point.dimension(), name.strip(), point.x(), point.y(), point.z());
            if (!journal.saveWaypoint(updated)) {
                showSaveFailure();
                return;
            }
            var parent = context.home() instanceof WaypointView view
                    ? new WaypointView(view.context, updated) : openPoint(updated);
            minecraft.setScreen(parent);
        }

        @Override
        public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            super.extractBackground(graphics, mouseX, mouseY, delta);
            int center = panelX + panelWidth / 2;
            shape(graphics, left(), top() + 30, contentWidth(), 38, palette().card());
            centered(graphics, point.dimensionName(), center, top() + 38, contentWidth() - 14, 1f, palette().mutedText());
            centered(graphics, point.coordinates(), center, top() + 53, contentWidth() - 14, 1f, palette().text());
        }
    }
}
