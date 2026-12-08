package example.phoneaddon;

import com.retroconsolemedia.api.client.PhoneApp;
import com.retroconsolemedia.api.client.PhoneAppContext;
import com.retroconsolemedia.api.client.PhoneAppRegistrar;
import com.retroconsolemedia.api.client.PhoneModule;
import com.retroconsolemedia.api.client.PhoneOrientation;
import com.retroconsolemedia.api.client.PhoneWidget;
import com.retroconsolemedia.api.client.PhoneWidgetRegistrar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Set;

public final class ExamplePhoneModule implements PhoneModule {
    private static final String MOD_ID = "phone_addon_example";
    private static final ResourceLocation APP = ResourceLocation.fromNamespaceAndPath(MOD_ID, "world_clock");
    private static final Component APP_TITLE = Component.translatable("phone_addon_example.app.clock");

    @Override
    public void registerApps(PhoneAppRegistrar apps) {
        var icon = ResourceLocation.fromNamespaceAndPath(MOD_ID, "textures/gui/clock.png");
        apps.register(new PhoneApp(APP, APP_TITLE, icon, Set.of(PhoneOrientation.PORTRAIT), ClockScreen::new));
    }

    @Override
    public void registerWidgets(PhoneWidgetRegistrar widgets) {
        widgets.register(new PhoneWidget(
                ResourceLocation.fromNamespaceAndPath(MOD_ID, "world_seconds"),
                Component.translatable("phone_addon_example.widget.world_seconds"), APP,
                () -> new PhoneWidget.Content(seconds(), Component.translatable("phone_addon_example.widget.detail"))));
    }

    private static Component seconds() {
        var level = Minecraft.getInstance().level;
        return level == null ? Component.literal("—") : Component.literal(Long.toString(level.getGameTime() / 20));
    }

    private static final class ClockScreen extends Screen {
        private final PhoneAppContext context;

        private ClockScreen(PhoneAppContext context) {
            super(APP_TITLE);
            this.context = context;
        }

        @Override
        protected void init() {
            addRenderableWidget(Button.builder(Component.translatable("gui.back"), button -> onClose())
                    .bounds(width / 2 - 46, height / 2 + 28, 92, 20).build());
        }

        @Override
        public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            super.renderBackground(graphics, mouseX, mouseY, delta);
            var surface = context.theme().content();
            int x = width / 2, y = height / 2;
            graphics.fill(x - 82, y - 59, x + 82, y + 58, surface.background());
            graphics.fill(x - 68, y - 29, x + 68, y + 18, surface.card());
            graphics.drawCenteredString(font, title, x, y - 46, surface.text());
            graphics.drawCenteredString(font, seconds(), x, y - 19, surface.text());
            graphics.drawCenteredString(font, Component.translatable("phone_addon_example.widget.detail"),
                    x, y - 4, surface.mutedText());
        }

        @Override
        public void onClose() {
            minecraft.setScreen(context.home());
        }
    }
}
