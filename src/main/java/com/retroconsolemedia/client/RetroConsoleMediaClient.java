package com.retroconsolemedia.client;

import com.retroconsolemedia.PhoneItem;
import com.retroconsolemedia.RetroConsoleMedia;
import com.retroconsolemedia.api.client.PhoneHeldApp;
import com.retroconsolemedia.api.client.PhoneModule;
import com.retroconsolemedia.api.client.PhoneOrientation;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Supplier;

public final class RetroConsoleMediaClient {
    public static final ResourceLocation VIEWFINDER_SHADER = ResourceLocation.fromNamespaceAndPath(RetroConsoleMedia.MOD_ID, "phone_viewfinder");
    public static final KeyMapping HELD_POINTER = new KeyMapping("key.retroconsole_media.held_pointer",
            GLFW.GLFW_KEY_G, "key.categories.retroconsole_media");
    private static RetroConsoleMediaClient active;

    private final PhonePreferences preferences = new PhonePreferences();
    private final PhoneJournal journal = new PhoneJournal();
    private final PhoneTimer timer = new PhoneTimer();
    private final PhonePhotos photos;
    private final PhoneApps.Registry registry;
    private final List<PhoneTile> widgets;
    private final PhoneBrowserSession browser;

    public RetroConsoleMediaClient(boolean webAvailable, Iterable<Module> modules) {
        var gameDirectory = Minecraft.getInstance().gameDirectory.toPath();
        photos = new PhonePhotos(PhoneStorage.location(gameDirectory, "screenshots/pocket-slate", "screenshots/retroconsole-media"));
        PhoneHeldDisplay.initialize(preferences, journal, timer, photos);
        registry = PhoneApps.load(preferences, journal, timer, photos, modules);
        widgets = PhoneTile.widgets(preferences, journal, timer, photos, registry);
        browser = webAvailable
                ? new PhoneBrowserSession(preferences, journal, timer, photos, registry) : null;
        if (browser != null) {
            PhoneHeldDisplay.useBrowser(browser);
            PhoneSelfieRender.attach(browser);
        }
        active = this;
    }

    public static void setViewfinderShader(ShaderInstance shader) {
        PhoneWebCamera.setShader(shader);
    }

    public static void captureWorld(Minecraft minecraft) {
        if (active == null) return;
        if (PhoneSelfieRender.activeTarget() == null) active.photos.captureFrame(minecraft);
        if (active.browser != null) active.browser.captureWorld(minecraft);
    }

    public static void renderHeldApps(Minecraft minecraft) {
        if (active == null || minecraft.screen != null || minecraft.player == null || minecraft.options.hideGui) return;
        active.registry.heldApps().forEach(app -> app.renderDisplay(minecraft));
    }

    public void tick(Minecraft minecraft) {
        registry.heldApps().forEach(app -> app.tick(minecraft));
        timer.tick(minecraft);
        PhoneScreenShareClient.tick(minecraft);
        if (browser != null) {
            PhoneSelfieRender.tick(minecraft);
            browser.tick(minecraft);
            while (HELD_POINTER.consumeClick()) browser.openHeldPointer(minecraft);
        }
    }

    public void close(Minecraft minecraft) {
        active = null;
        PhoneScreenShareClient.disconnect();
        registry.heldApps().forEach(app -> app.close(minecraft));
        photos.close(minecraft);
        if (browser != null) {
            PhoneSelfieRender.close();
            browser.close();
        }
    }

    public InteractionResultHolder<ItemStack> use(Player player, Level level, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!level.isClientSide() || player.isSpectator() || player.isShiftKeyDown()
                || !(stack.getItem() instanceof PhoneItem)) {
            return InteractionResultHolder.pass(stack);
        }
        var orientation = PhoneItem.isLandscape(stack) ? PhoneOrientation.LANDSCAPE : PhoneOrientation.PORTRAIT;
        var home = new PhoneHomeScreen(orientation, preferences, registry.apps(), widgets, hand);
        if (browser != null) {
            browser.open(Minecraft.getInstance(), hand, home);
            return InteractionResultHolder.consume(stack);
        }
        registry.open(Minecraft.getInstance(), home.appContext(orientation));
        return InteractionResultHolder.success(stack);
    }

    static boolean sharesDisplay(Minecraft minecraft, ItemStack handset) {
        var owner = active == null ? null : active.registry.displayOwner(minecraft, handset);
        return owner == null || owner.sharesDisplay(minecraft, handset);
    }

    static PhoneHeldApp.Frame heldFrame(Minecraft minecraft, ItemStack handset) {
        return active == null ? null : active.registry.heldFrame(minecraft, handset);
    }

    public record Module(String provider, Supplier<? extends PhoneModule> entrypoint) {}
}
