package dev.tabstyle.v26;

import com.mojang.blaze3d.platform.InputConstants;
import dev.tabstyle.common.gui.Key;
import dev.tabstyle.common.gui.Studio;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Hands the game's screen events to the shared menu. */
public final class MenuScreen extends Screen {
    private final Screen parent;
    private final Studio studio;

    public MenuScreen(Screen parent) {
        super(Component.literal(Studio.title()));
        this.parent = parent;
        this.studio = new Studio(this::onClose);
    }

    public Studio studio() {
        return studio;
    }

    @Override
    protected void init() {
        studio.init(width, height);
    }

    @Override
    public void tick() {
        super.tick();
        studio.tick();
    }

    @Override
    public void removed() {
        studio.removed();
        super.removed();
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    /** The world keeps running, so the tab list can be checked right away. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /*
     * Minecraft 26.3 calls the first of these two methods, 26.4 and later the second one. They carry no @Override on
     * purpose: each version knows only one of them, and this way the same file works for both.
     */
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        studio.render(new ScreenGfx(graphics, font), mouseX, mouseY);
    }

    public void extractRenderState(GuiGraphicsExtractor graphics) {
        studio.render(new ScreenGfx(graphics, font), (int) minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()),
                (int) minecraft.mouseHandler.getScaledYPos(minecraft.getWindow()));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int button = event.button() == InputConstants.MOUSE_BUTTON_LEFT ? 0
                : event.button() == InputConstants.MOUSE_BUTTON_RIGHT ? 1 : 2;
        return studio.mouseClicked((int) Math.floor(event.x()), (int) Math.floor(event.y()), button, event.hasShiftDown());
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return studio.mouseDragged((int) Math.floor(event.x()), (int) Math.floor(event.y()));
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return studio.mouseReleased();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        return studio.mouseScrolled(vertical);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (studio.keyPressed(key(event), event.hasControlDownWithQuirk(), event.hasShiftDown())) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        studio.charTyped(event.codepoint());
        return true;
    }

    private static Key key(KeyEvent event) {
        switch (event.key()) {
            case InputConstants.KEY_ESCAPE:
                return Key.ESCAPE;
            case InputConstants.KEY_RETURN:
            case InputConstants.KEY_NUMPADENTER:
                return Key.ENTER;
            case InputConstants.KEY_TAB:
                return Key.TAB;
            case InputConstants.KEY_BACKSPACE:
                return Key.BACKSPACE;
            case InputConstants.KEY_DELETE:
                return Key.DELETE;
            case InputConstants.KEY_LEFT:
                return Key.LEFT;
            case InputConstants.KEY_RIGHT:
                return Key.RIGHT;
            case InputConstants.KEY_HOME:
                return Key.HOME;
            case InputConstants.KEY_END:
                return Key.END;
            default:
                break;
        }
        // Key codes follow the keyboard layout, so Ctrl+Z is the key labelled Z on QWERTZ keyboards too.
        switch (event.keycode()) {
            case 'a':
                return Key.A;
            case 'c':
                return Key.C;
            case 'v':
                return Key.V;
            case 'x':
                return Key.X;
            case 'y':
                return Key.Y;
            case 'z':
                return Key.Z;
            default:
                return Key.OTHER;
        }
    }
}
