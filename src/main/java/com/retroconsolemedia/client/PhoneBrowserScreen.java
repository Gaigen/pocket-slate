package com.retroconsolemedia.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.retroconsolemedia.api.client.PhoneOrientation;
import com.retroconsoleweb.BrowserSurface;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import org.lwjgl.glfw.GLFW;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.BitSet;
import java.util.concurrent.atomic.AtomicInteger;

final class PhoneBrowserScreen extends Screen implements PhoneOverlayScreen, PhoneSharedScreen {
    private static final AtomicInteger NEXT_LAYOUT = new AtomicInteger();

    private final BrowserSurface surface;
    private final PhoneWebCamera camera;
    private final PhoneOrientation orientation;
    private final InteractionHand hand;
    private final PhoneHeldPointer heldPointer;
    private final BitSet pianoKeys = new BitSet(26);
    private boolean pianoShown;
    private int layoutId;
    private boolean layoutReady;
    private boolean prepared;
    private int canvasLeft;
    private int canvasTop;
    private int canvasWidth;
    private int canvasHeight;
    private boolean mouseDown;
    private CameraType previousCamera;
    private boolean heldCameraShown;
    private int left;
    private int top;
    private int viewWidth;
    private int viewHeight;

    PhoneBrowserScreen(BrowserSurface surface, PhoneWebCamera camera, PhoneOrientation orientation, InteractionHand hand) {
        this(surface, camera, orientation, hand, null);
    }

    PhoneBrowserScreen(BrowserSurface surface, PhoneWebCamera camera, PhoneOrientation orientation, InteractionHand hand,
                       PhoneHeldPointer heldPointer) {
        super(Component.translatable("screen.retroconsole_media.home"));
        this.surface = surface;
        this.camera = camera;
        this.orientation = orientation;
        this.hand = hand;
        this.heldPointer = heldPointer;
    }

    @Override
    protected void init() {
        var geometry = PhoneAppChrome.layout(orientation, width, height);
        var canvas = geometry.canvas();
        canvasWidth = canvas.width();
        canvasHeight = canvas.height();
        canvasLeft = canvas.x();
        canvasTop = canvas.y();
        var handset = geometry.handset();
        viewWidth = handset.width();
        viewHeight = handset.height();
        left = handset.x();
        top = handset.y();

        var layout = prepared ? new JsonObject() : requestLayout();
        layout.addProperty("prepared", prepared);
        prepared = false;
        surface.focus(true);
        surface.sendLocalEvent("phone-opened", layout);
    }

    private JsonObject requestLayout() {
        layoutId = NEXT_LAYOUT.incrementAndGet();
        var layout = new JsonObject();
        layout.addProperty("layoutId", layoutId);
        layout.addProperty("landscape", orientation == PhoneOrientation.LANDSCAPE);
        layout.addProperty("handheld", hasHeldPointer());
        return layout;
    }

    void prepare(Minecraft game) {
        var window = game.getWindow();
        var canvas = PhoneAppChrome.layout(orientation, window.getGuiScaledWidth(), window.getGuiScaledHeight()).canvas();
        PhoneBrowserSession.fitLauncherRaster(surface, canvas.width(), canvas.height());
        surface.sendLocalEvent("phone-prepare-open", requestLayout());
    }

    boolean matchesLayout(int id) {
        return layoutId == id;
    }

    void finishPreparation() {
        layoutReady = true;
        prepared = true;
    }

    boolean hasHeldPointer() {
        return heldPointer != null;
    }

    @Override
    public PhoneHeldPointer heldPointer() {
        return heldPointer;
    }

    @Override
    public boolean hidesHandsAndHud() {
        return !hasHeldPointer();
    }

    @Override
    public void tick() {
        if (hasHeldPointer() && (!PhoneOverlayScreen.canInteractWithHeldPhone(minecraft)
                || !heldPointer.matches(minecraft.player.getMainHandItem())
                || PhoneBrowserSession.orientation(minecraft.player.getMainHandItem()) != orientation)) {
            onClose();
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        if (!hasHeldPointer()) graphics.fill(0, 0, width, height, 0x58000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        if (hasHeldPointer()) return;
        extractBackground(graphics, mouseX, mouseY, delta);
        if (layoutReady) {
            PhoneBrowserSession.fitLauncherRaster(surface, canvasWidth, canvasHeight);
            if (cameraShown()) camera.draw(graphics, canvasLeft, canvasTop, canvasWidth, canvasHeight);
            surface.draw(graphics, canvasLeft, canvasTop, canvasWidth, canvasHeight);
        }
    }

    boolean uses(BrowserSurface candidate) {
        return surface == candidate;
    }

    boolean shows(PhoneWebCamera candidate) {
        return camera == candidate && cameraShown();
    }

    @Override
    public InteractionHand sharedHand() { return hand; }

    @Override
    public com.retroconsolemedia.api.client.PhoneAppWindow.Bounds sharedGlass() {
        if (hasHeldPointer() || !layoutReady) return null;
        var layout = PhoneAppChrome.layout(orientation, width, height);
        return layout.area(13, 23, layout.designWidth() - 13, layout.designHeight() - 14);
    }

    InteractionHand hand() {
        return hand;
    }

    PhoneOrientation orientation() {
        return orientation;
    }

    boolean acceptLayout(int id) {
        if (!matchesLayout(id)) return false;
        layoutReady = true;
        return true;
    }

    void selectView(String view) {
        showCamera(view.equals("camera"));
        pianoShown = view.equals("piano");
        if (!pianoShown) pianoKeys.clear();
    }

    private void showCamera(boolean visible) {
        if (hasHeldPointer()) {
            heldCameraShown = visible;
            return;
        }
        if (visible && previousCamera == null) {
            previousCamera = minecraft.options.getCameraType();
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        } else if (!visible && previousCamera != null) {
            minecraft.options.setCameraType(previousCamera);
            previousCamera = null;
        }
    }

    boolean pianoShown() { return pianoShown; }

    boolean cameraShown() {
        return previousCamera != null || heldCameraShown;
    }

    @Override
    public boolean phoneSelfie() {
        return cameraShown() && minecraft.options.getCameraType() == CameraType.THIRD_PERSON_FRONT;
    }

    boolean aimsSelfie() {
        return hasHeldPointer() ? camera.wantsSelfie() : phoneSelfie();
    }

    void cameraMode(boolean selfie) {
        if (!hasHeldPointer() && cameraShown()) minecraft.options.setCameraType(selfie ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x(), y = event.y();
        int button = event.button();
        var point = point(x, y);
        if (button != 0 || !point.inside()) return super.mouseClicked(event, doubleClick);
        mouseDown = true;
        surface.mouse(MouseEvent.MOUSE_PRESSED, point.x(), point.y(), MouseEvent.BUTTON1, InputEvent.BUTTON1_DOWN_MASK);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        double x = event.x(), y = event.y();
        int button = event.button();
        if (button != 0 || !mouseDown) return super.mouseReleased(event);
        mouseDown = false;
        var point = point(x, y);
        surface.mouse(MouseEvent.MOUSE_RELEASED, point.x(), point.y(), MouseEvent.BUTTON1, 0);
        return true;
    }

    @Override
    public void mouseMoved(double x, double y) {
        // Minecraft also calls mouseDragged for this movement while the left button is held.
        if (!mouseDown) {
            var point = point(x, y);
            surface.mouse(MouseEvent.MOUSE_MOVED, point.x(), point.y(), MouseEvent.NOBUTTON, 0);
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        int button = event.button();
        if (button != 0 || !mouseDown) return super.mouseDragged(event, dx, dy);
        var point = point(event.x(), event.y());
        surface.mouse(MouseEvent.MOUSE_DRAGGED, point.x(), point.y(), MouseEvent.NOBUTTON, InputEvent.BUTTON1_DOWN_MASK);
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        var point = point(x, y);
        if (!point.inside() || horizontal == 0 && vertical == 0) return super.mouseScrolled(x, y, horizontal, vertical);
        var scroll = new JsonObject();
        scroll.addProperty("x", point.x());
        scroll.addProperty("y", point.y());
        scroll.addProperty("dx", -horizontal * 48);
        scroll.addProperty("dy", -vertical * 48);
        surface.sendLocalEvent("phone-scroll", scroll);
        return true;
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        int key = event.key(), modifiers = event.modifiers();
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        int shortcuts = GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_ALT | GLFW.GLFW_MOD_SUPER;
        if (pianoShown && key >= GLFW.GLFW_KEY_A && key <= GLFW.GLFW_KEY_Z && (modifiers & shortcuts) == 0) {
            int index = key - GLFW.GLFW_KEY_A;
            if (!pianoKeys.get(index)) surface.sendLocalEvent("phone-piano-key", new JsonPrimitive(String.valueOf((char) key)));
            pianoKeys.set(index);
            return true;
        }
        int javaModifiers = javaModifiers(modifiers);
        if (!sendNavigationKey(key, javaModifiers, true)) {
            surface.key(KeyEvent.KEY_PRESSED, javaKey(key), KeyEvent.CHAR_UNDEFINED, javaModifiers);
        }
        return true;
    }

    @Override
    public boolean keyReleased(net.minecraft.client.input.KeyEvent event) {
        int key = event.key(), modifiers = event.modifiers();
        if (key >= GLFW.GLFW_KEY_A && key <= GLFW.GLFW_KEY_Z) pianoKeys.clear(key - GLFW.GLFW_KEY_A);
        int javaModifiers = javaModifiers(modifiers);
        if (!sendNavigationKey(key, javaModifiers, false)) {
            surface.key(KeyEvent.KEY_RELEASED, javaKey(key), KeyEvent.CHAR_UNDEFINED, javaModifiers);
        }
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        for (char character : event.codepointAsString().toCharArray()) {
            surface.key(KeyEvent.KEY_TYPED, KeyEvent.VK_UNDEFINED, character, 0);
        }
        return true;
    }

    @Override
    public void removed() {
        if (mouseDown) {
            mouseDown = false;
            surface.mouse(MouseEvent.MOUSE_RELEASED, -1, -1, MouseEvent.BUTTON1, 0);
        }
        showCamera(false);
        surface.sendLocalEvent("phone-closed", new JsonPrimitive(hasHeldPointer()));
        surface.focus(false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private Pointer point(double x, double y) {
        if (!layoutReady) return Pointer.OUTSIDE;
        if (hasHeldPointer()) {
            var point = heldPointer.point(x, y, width, height);
            if (point == null) return Pointer.OUTSIDE;
            var glass = PhoneBrowserSession.glass(orientation);
            return new Pointer((int) Math.floor(glass.x() + point.x() * glass.width()),
                    (int) Math.floor(glass.y() + point.y() * glass.height()), point.inside());
        }
        int webX = (int) Math.floor((x - canvasLeft) * PhoneBrowserSession.WEB_WIDTH / canvasWidth);
        int webY = (int) Math.floor((y - canvasTop) * PhoneBrowserSession.WEB_HEIGHT / canvasHeight);
        return new Pointer(webX, webY, x >= left && x < left + viewWidth && y >= top && y < top + viewHeight);
    }

    record Pointer(int x, int y, boolean inside) {
        static final Pointer OUTSIDE = new Pointer(-1, -1, false);
    }

    private static int javaKey(int key) {
        return switch (key) {
            case GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT -> KeyEvent.VK_SHIFT;
            case GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL -> KeyEvent.VK_CONTROL;
            case GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT -> KeyEvent.VK_ALT;
            default -> key >= 32 && key <= 96 ? key : KeyEvent.VK_UNDEFINED;
        };
    }

    private boolean sendNavigationKey(int key, int modifiers, boolean pressed) {
        var navigation = switch (key) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> Navigation.ENTER;
            case GLFW.GLFW_KEY_TAB -> Navigation.TAB;
            case GLFW.GLFW_KEY_BACKSPACE -> Navigation.BACKSPACE;
            case GLFW.GLFW_KEY_DELETE -> Navigation.DELETE;
            case GLFW.GLFW_KEY_HOME -> Navigation.HOME;
            case GLFW.GLFW_KEY_END -> Navigation.END;
            case GLFW.GLFW_KEY_LEFT -> Navigation.LEFT;
            case GLFW.GLFW_KEY_UP -> Navigation.UP;
            case GLFW.GLFW_KEY_RIGHT -> Navigation.RIGHT;
            case GLFW.GLFW_KEY_DOWN -> Navigation.DOWN;
            default -> null;
        };
        if (navigation == null) return false;
        surface.navigationKey(navigation.key, navigation.virtualKey, modifiers, pressed);
        return true;
    }

    private enum Navigation {
        ENTER("Enter", 0x0D),
        TAB("Tab", KeyEvent.VK_TAB),
        BACKSPACE("Backspace", KeyEvent.VK_BACK_SPACE),
        DELETE("Delete", 0x2E),
        HOME("Home", KeyEvent.VK_HOME),
        END("End", KeyEvent.VK_END),
        LEFT("ArrowLeft", KeyEvent.VK_LEFT),
        UP("ArrowUp", KeyEvent.VK_UP),
        RIGHT("ArrowRight", KeyEvent.VK_RIGHT),
        DOWN("ArrowDown", KeyEvent.VK_DOWN);

        private final String key;
        private final int virtualKey;

        Navigation(String key, int virtualKey) {
            this.key = key;
            this.virtualKey = virtualKey;
        }
    }

    private static int javaModifiers(int mods) {
        int result = 0;
        if ((mods & GLFW.GLFW_MOD_SHIFT) != 0) result |= InputEvent.SHIFT_DOWN_MASK;
        if ((mods & GLFW.GLFW_MOD_CONTROL) != 0) result |= InputEvent.CTRL_DOWN_MASK;
        if ((mods & GLFW.GLFW_MOD_ALT) != 0) result |= InputEvent.ALT_DOWN_MASK;
        if ((mods & GLFW.GLFW_MOD_SUPER) != 0) result |= InputEvent.META_DOWN_MASK;
        return result;
    }
}
