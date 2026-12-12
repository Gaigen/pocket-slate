package example.phoneaddon;

import com.retroconsolemedia.api.client.PhoneApp;
import com.retroconsolemedia.api.client.PhoneAppCanvas;
import com.retroconsolemedia.api.client.PhoneAppContext;
import com.retroconsolemedia.api.client.PhoneAppRegistrar;
import com.retroconsolemedia.api.client.PhoneAppView;
import com.retroconsolemedia.api.client.PhoneAppWindow.Bounds;
import com.retroconsolemedia.api.client.PhoneModule;
import com.retroconsolemedia.api.client.PhoneOrientation;
import com.retroconsolemedia.api.client.PhoneWidget;
import com.retroconsolemedia.api.client.PhoneWidgetRegistrar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;

import java.util.Locale;
import java.util.function.Supplier;

public final class ExamplePhoneModule implements PhoneModule {
    private static final String MOD_ID = "phone_addon_example";
    private static final Identifier APP = Identifier.fromNamespaceAndPath(MOD_ID, "world_clock");
    private static final Component APP_TITLE = Component.translatable("phone_addon_example.app.clock");

    @Override
    public void registerApps(PhoneAppRegistrar apps) {
        var icon = Identifier.fromNamespaceAndPath(MOD_ID, "textures/gui/clock.png");
        apps.register(new PhoneApp(APP, APP_TITLE, icon, ClockScreen::new));
    }

    @Override
    public void registerWidgets(PhoneWidgetRegistrar widgets) {
        widgets.register(new PhoneWidget(
                Identifier.fromNamespaceAndPath(MOD_ID, "world_seconds"),
                Component.translatable("phone_addon_example.widget.world_seconds"), APP,
                () -> {
                    var level = Minecraft.getInstance().level;
                    return new PhoneWidget.Content(
                            level == null ? Component.literal("—") : time(level.getDefaultClockTime()),
                            Component.translatable("phone_addon_example.widget.detail"));
                }));
    }

    private static Component time(long dayTime) {
        int minutes = Math.floorMod(dayTime + 6000, 24000) * 1440 / 24000;
        return Component.literal(String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60));
    }

    private static final class ClockScreen extends Screen implements PhoneAppView, PhoneAppView.Glass {
        private final PhoneAppContext context;
        private final Pointer pointer;
        private final PhoneAppCanvas canvas;
        private Bounds glass;

        private ClockScreen(PhoneAppContext context) {
            super(APP_TITLE);
            this.context = context;
            pointer = context.handheld() && context.home() instanceof PhoneAppView view ? view.heldPointer() : null;
            canvas = pointer == null ? null : new PhoneAppCanvas();
        }

        @Override
        protected void init() {
            boolean wide = context.orientation() == PhoneOrientation.LANDSCAPE;
            if (pointer != null) {
                glass = new Bounds(0, 0, wide ? 258 : 150, wide ? 143 : 250);
                pointer.reset();
            } else if (context.window() != null) {
                glass = context.window().glass(width, height);
            } else {
                int panelWidth = Math.min(width - 16, wide ? 258 : 150);
                int panelHeight = Math.min(height - 16, wide ? 143 : 250);
                glass = new Bounds((width - panelWidth) / 2, (height - panelHeight) / 2, panelWidth, panelHeight);
            }
            addRenderableWidget(new Button(glass.x() + 6, glass.y() + 6, 18, 18,
                    Component.translatable("gui.back"), button -> onClose(), Supplier::get) {
                @Override
                protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
                    var theme = context.theme();
                    graphics.fill(getX(), getY(), getRight(), getBottom(),
                            isHoveredOrFocused() ? theme.content().subdued() : theme.content().card());
                    if (isFocused()) {
                        graphics.outline(getX(), getY(), getWidth(), getHeight(), theme.primary().focus());
                    }
                    for (int step = 0; step < 4; step++) {
                        int x = getX() + 7 + step;
                        graphics.fill(x, getY() + 8 - step, x + 1, getY() + 10 - step, theme.content().text());
                        graphics.fill(x, getY() + 8 + step, x + 1, getY() + 10 + step, theme.content().text());
                    }
                }
            });
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            if (pointer == null) {
                super.extractRenderState(graphics, mouseX, mouseY, delta);
                return;
            }
            var point = pointer.point(mouseX, mouseY, width, height);
            int panelX = point == null ? -1 : (int) Math.floor(point.x() * glass.width());
            int panelY = point == null ? -1 : (int) Math.floor(point.y() * glass.height());
            canvas.render(minecraft, graphics, glass.width(), glass.height(), target -> {
                drawClock(target);
                super.extractRenderState(target, panelX, panelY, delta);
            });
        }

        @Override
        public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            if (pointer != null) return;
            var window = context.window();
            if (window == null) super.extractBackground(graphics, mouseX, mouseY, delta);
            else if (!window.drawLauncher(graphics, width, height)) window.draw(graphics, width, height);
            drawClock(graphics);
        }

        private void drawClock(GuiGraphicsExtractor graphics) {

            var theme = context.theme();
            var surface = theme.content();
            int left = glass.x(), right = glass.right(), top = glass.y(), bottom = glass.bottom();
            int center = left + glass.width() / 2;
            graphics.fill(left, top, right, bottom, surface.background());
            int titleLeft = left + 29;
            float titleScale = Math.min(1, (right - titleLeft - 6f) / font.width(title));
            graphics.pose().pushMatrix();
            graphics.pose().translate(titleLeft, top + 11);
            graphics.pose().scale(titleScale, titleScale);
            graphics.text(font, title, 0, 0, surface.text(), false);
            graphics.pose().popMatrix();
            graphics.fill(left + 6, top + 29, right - 6, top + 30, surface.subdued());

            int cardWidth = Math.min(glass.width() - 12, 144);
            int cardHeight = Math.min(72, bottom - top - 48);
            int cardTop = (top + 31 + bottom - 12 - cardHeight) / 2;
            int cardLeft = center - cardWidth / 2;
            graphics.fill(cardLeft, cardTop, cardLeft + cardWidth, cardTop + cardHeight, surface.card());

            var level = minecraft.level;
            var time = level == null ? Component.literal("—") : time(level.getDefaultClockTime());
            var day = level == null ? Component.translatable("phone_addon_example.app.no_world")
                    : Component.translatable("phone_addon_example.app.day", Math.floorDiv(level.getDefaultClockTime(), 24000) + 1);
            float clockScale = Math.min(2.7f, Math.min((cardWidth - 10f) / font.width(time), cardHeight / 21f));
            int timeBottom = cardTop + (cardHeight - 14) / 2;
            graphics.pose().pushMatrix();
            graphics.pose().translate(center - font.width(time) * clockScale / 2, timeBottom - 4 * clockScale);
            graphics.pose().scale(clockScale, clockScale);
            graphics.text(font, time, 0, 0, surface.text(), false);
            graphics.pose().popMatrix();
            if (cardHeight >= 34) {
                graphics.text(font, day, center - font.width(day) / 2, cardTop + cardHeight - 18,
                        surface.mutedText(), false);
                int trackWidth = cardWidth - 16;
                int trackX = center - trackWidth / 2;
                int trackY = cardTop + cardHeight - 6;
                int filled = level == null ? 0
                        : Math.floorMod(level.getDefaultClockTime() + 6000, 24000) * trackWidth / 24000;
                graphics.fill(trackX, trackY, trackX + trackWidth, trackY + 2, surface.subdued());
                graphics.fill(trackX, trackY, trackX + filled, trackY + 2, theme.primary().fill());
            }
            int homeWidth = Math.min(28, glass.width() / 3);
            graphics.fill(center - homeWidth / 2, bottom - 6, center + homeWidth / 2, bottom - 4, surface.mutedText());
        }

        @Override
        public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
            double x = event.x(), y = event.y();
            if (pointer != null) {
                var point = pointer.point(event.x(), event.y(), width, height);
                if (event.button() != 0 || point == null || !point.inside()) return false;
                x = point.x() * glass.width();
                y = point.y() * glass.height();
                if (x >= 6 && x < 24 && y >= 6 && y < 24) {
                    onClose();
                    return true;
                }
            }
            double center = glass.x() + glass.width() / 2.0;
            if (event.button() == 0 && y >= glass.bottom() - 10 && y < glass.bottom() && Math.abs(x - center) < 23) {
                onClose();
                return true;
            }
            return pointer == null && super.mouseClicked(event, doubleClick);
        }

        @Override public boolean isPauseScreen() { return false; }
        @Override public InteractionHand sharedHand() { return context.hand(); }
        @Override public Bounds sharedGlass() { return pointer == null ? glass : null; }
        @Override public boolean hidesHandsAndHud() { return pointer == null; }
        @Override public Pointer heldPointer() { return pointer; }
        @Override public boolean drawsHeldPanel() { return pointer != null; }
        @Override public Identifier heldPanelTexture() { return canvas == null ? null : canvas.texture(); }

        @Override
        public void tick() {
            if (pointer != null && (minecraft.player == null || !minecraft.player.isAlive()
                    || !pointer.matches(minecraft.player.getMainHandItem()))) {
                minecraft.setScreen(null);
            }
        }

        @Override
        public void removed() {
            if (pointer != null) {
                pointer.reset();
                canvas.close(minecraft);
            }
            super.removed();
        }

        @Override
        public void onClose() {
            minecraft.setScreen(context.home());
        }
    }
}
