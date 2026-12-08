package com.retroconsolemedia.client;

import com.retroconsolemedia.api.client.PhoneAppContext;
import com.retroconsolemedia.client.PhoneJournal.Note;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

final class PhoneNotesScreen extends PhoneListScreen {
    private static final String TODO = "[ ] ";
    private static final String DONE = "[x] ";
    private final PhoneJournal journal;

    PhoneNotesScreen(PhoneAppContext context, PhonePreferences preferences, PhoneJournal journal) {
        super("app.notes", context, preferences);
        this.journal = journal;
    }

    @Override
    protected void init() {
        super.init();
        PhoneHeldDisplay.showNotes();
    }

    Screen openPinned() {
        var note = journal.pinnedNote();
        return note == null ? this : new NoteReader(context, note);
    }

    private NoteReader view(Note note) {
        return new NoteReader(context.withHome(this), note);
    }

    @Override
    protected Row primaryAction() {
        return new Row(text("notes.new"), () -> minecraft.setScreen(new NoteEditor(
                context.withHome(this), new Note(UUID.randomUUID(), "", "", null), false)));
    }

    @Override
    protected List<Row> rows() {
        return journal.notes().stream().map(note -> new Row(Component.literal(note.title()), preview(note),
                () -> minecraft.setScreen(view(note)))).toList();
    }

    private Component preview(Note note) {
        return note.body().lines().filter(line -> !line.isBlank()).findFirst()
                .map(PhoneNotesScreen::plainLine).map(Component::literal).orElse(null);
    }

    private static String plainLine(String line) {
        return line.startsWith(TODO) || line.startsWith(DONE) ? line.substring(4) : line;
    }

    @Override
    protected String emptyMessage() {
        return "notes.empty";
    }

    private final class NoteReader extends PhoneListScreen {
        private Note note;

        NoteReader(PhoneAppContext context, Note note) {
            super("app.notes", context, PhoneNotesScreen.this.preferences);
            this.note = note;
        }

        @Override
        protected void init() {
            super.init();
            PhoneHeldDisplay.showNote(note.id());
            headerAction("records.edit", () -> minecraft.setScreen(new NoteEditor(
                    context.withHome(this), note, true)));
            var linked = journal.waypoint(note.waypoint());
            if (linked != null) {
                var label = text("notes.attached_point", linked.title());
                action(label, left(), top() + 24, contentWidth(), Tone.SOFT, () -> {
                    var app = new PhoneWaypointsScreen(context.withHome(this), preferences, journal);
                    minecraft.setScreen(app.openLinkedPoint(linked));
                });
            }
        }

        @Override
        protected int rowsTop() {
            return top() + (journal.waypoint(note.waypoint()) == null ? 23 : 69);
        }

        @Override
        protected int rowHeight() {
            return 15;
        }

        @Override
        protected boolean rowCards() {
            return false;
        }

        @Override
        protected Row primaryAction() {
            return new Row(text("records.pin"), () -> {
                if (journal.saveNote(note, true)) pinWidget(PhoneTile.NOTE_WIDGET);
                else showSaveFailure();
            });
        }

        @Override
        protected List<Row> rows() {
            var rows = new ArrayList<Row>();
            String[] lines = note.body().split("\\n", -1);
            for (int i = 0; i < lines.length; i++) {
                String line = lines[i];
                boolean done = line.startsWith(DONE);
                boolean task = done || line.startsWith(TODO);
                if (line.isBlank() && i == lines.length - 1) continue;
                String prefix = task ? (done ? "✓ " : "○ ") : "";
                var wrapped = font.getSplitter().splitLines(plainLine(line), contentWidth() - 13 - font.width(prefix), Style.EMPTY);
                int index = i;
                if (wrapped.isEmpty()) {
                    if (task) rows.add(new Row(Component.literal(prefix), () -> toggle(index)));
                    else rows.add(new Row(Component.empty(), null));
                }
                for (int part = 0; part < wrapped.size(); part++) {
                    var label = Component.literal((part == 0 ? prefix : task ? "  " : "") + wrapped.get(part).getString());
                    rows.add(new Row(label, part == 0 && task ? () -> toggle(index) : null));
                }
            }
            return rows;
        }

        private void toggle(int lineIndex) {
            String[] lines = note.body().split("\\n", -1);
            String line = lines[lineIndex];
            lines[lineIndex] = (line.startsWith(DONE) ? TODO : DONE) + plainLine(line);
            var updated = new Note(note.id(), note.title(), String.join("\n", lines), note.waypoint());
            if (journal.saveNote(updated, false)) {
                note = updated;
                status = null;
                rebuildWidgets();
            } else {
                showSaveFailure();
            }
        }

        @Override
        protected String emptyMessage() {
            return "notes.body_empty";
        }

        @Override
        public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            super.renderBackground(graphics, mouseX, mouseY, delta);
            String title = fit(Component.literal(note.title()), (int) (contentWidth() / 1.38f));
            var pose = graphics.pose();
            pose.pushPose();
            pose.translate(left() + 3, top() + 4, 0);
            pose.scale(1.38f, 1.38f, 1);
            graphics.drawString(font, title, 0, 0, palette().text(), false);
            pose.popPose();

            var linked = journal.waypoint(note.waypoint());
            if (linked != null) {
                int guideY = top() + 46;
                if (journal.isTracking(linked)) {
                    var route = PhoneNavigation.toward(linked, minecraft, delta);
                    PhoneCompass.render(graphics, left() + 4, guideY, 17, route, theme().display().text());
                    var label = route.arrived() ? route.label() : text("notes.active_route", route.label());
                    graphics.drawString(font, fit(label, contentWidth() - 30),
                            left() + 25, guideY + 5, theme().primary().fill(), false);
                } else {
                    graphics.drawString(font, fit(text("notes.inactive_route"), contentWidth() - 8),
                            left() + 5, guideY + 5, palette().mutedText(), false);
                }
            }
        }
    }

    private final class NoteEditor extends PhoneAppScreen {
        private static final int BODY_LIMIT = 4000;
        private final UUID id;
        private final boolean existing;
        private String name;
        private String body;
        private UUID waypoint;
        private MultiLineEditBox bodyField;

        NoteEditor(PhoneAppContext context, Note note, boolean existing) {
            super(existing ? "records.edit" : "notes.new", context, PhoneNotesScreen.this.preferences);
            this.id = note.id();
            this.name = note.title();
            this.body = note.body();
            this.waypoint = note.waypoint();
            this.existing = existing;
        }

        @Override
        protected void init() {
            super.init();
            var nameField = input("notes.name", top(), 48, name);
            nameField.setResponder(value -> name = value);
            var prompt = text("notes.body");
            int bodyY = top() + 29;
            bodyField = new MultiLineEditBox(font, left(), bodyY, contentWidth(),
                    Math.max(24, bottom() - 39 - bodyY), prompt, prompt) {
                @Override
                protected void renderBackground(GuiGraphics graphics) {
                    int surface = theme().display().card();
                    if (isFocused()) {
                        shape(graphics, getX(), getY(), getWidth(), getHeight(), theme().primary().focus());
                        shape(graphics, getX() + 1, getY() + 1, getWidth() - 2, getHeight() - 2, surface);
                    } else {
                        shape(graphics, getX(), getY(), getWidth(), getHeight(), surface);
                    }
                }

                @Override
                protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
                    PhoneTextRenderer.withoutShadow(() -> super.renderContents(graphics, mouseX, mouseY, delta));
                }

                @Override
                protected void renderDecorations(GuiGraphics graphics) {
                    PhoneTextRenderer.withoutShadow(() -> super.renderDecorations(graphics));
                }
            };
            bodyField.setCharacterLimit(BODY_LIMIT);
            bodyField.setValue(body);
            bodyField.setValueListener(value -> body = value);
            addRenderableWidget(bodyField);
            if (!existing) setInitialFocus(nameField);
            int half = (contentWidth() - 5) / 2;
            action("notes.add_item", left(), bottom() - 25, half, Tone.TEXT, this::addChecklistItem);
            var point = journal.waypoint(waypoint);
            var marker = point == null ? text("notes.link") : text("notes.attached_point", point.title());
            action(marker, left() + half + 5, bottom() - 25, half, Tone.SOFT, this::chooseWaypoint);
            primary("records.save", this::save);
            if (existing) headerAction("records.delete", () -> confirmDelete(() -> {
                if (journal.deleteNote(id)) minecraft.setScreen(PhoneNotesScreen.this);
                else showSaveFailure();
            }));
        }

        private void addChecklistItem() {
            String prefix = body.isEmpty() || body.endsWith("\n") ? TODO : "\n" + TODO;
            if (body.length() + prefix.length() > BODY_LIMIT) return;
            body += prefix;
            bodyField.setValue(body);
            setInitialFocus(bodyField);
        }

        private void save() {
            if (name.isBlank()) {
                status = text("records.need_name");
                return;
            }
            var note = new Note(id, name.strip(), body, waypoint);
            if (!journal.saveNote(note, false)) {
                showSaveFailure();
                return;
            }
            var parent = context.home() instanceof NoteReader reader
                    ? new NoteReader(reader.context, note) : view(note);
            minecraft.setScreen(parent);
        }

        private void chooseWaypoint() {
            var choices = journal.waypoints(PhoneJournal.world(minecraft));
            minecraft.setScreen(new PhoneListScreen("notes.link", context.withHome(this), preferences) {
                @Override
                protected Row primaryAction() {
                    return new Row(text("notes.unlink"), () -> select(null));
                }

                @Override
                protected List<Row> rows() {
                    return choices.stream().map(point -> new Row(Component.literal(point.title()), point.coordinates(),
                            () -> select(point.id()))).toList();
                }

                @Override
                protected String emptyMessage() {
                    return "waypoints.empty";
                }

                private void select(UUID selected) {
                    waypoint = selected;
                    onClose();
                }
            });
        }
    }
}
