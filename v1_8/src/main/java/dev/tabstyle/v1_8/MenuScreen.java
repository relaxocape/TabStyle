package dev.tabstyle.v1_8;

import dev.tabstyle.common.gui.Key;
import dev.tabstyle.common.gui.Studio;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** Hands the game's screen events to the shared menu. */
public final class MenuScreen extends Screen {
    private final Screen parent;
    private final Studio studio;

    public MenuScreen(Screen parent) {
        this.parent = parent;
        this.studio = new Studio(this::close);
    }

    private void close() {
        client.setScreen(parent);
    }

    @Override
    public void init() {
        Keyboard.enableRepeatEvents(true);
        studio.init(width, height);
    }

    @Override
    public void tick() {
        studio.tick();
    }

    @Override
    public void removed() {
        Keyboard.enableRepeatEvents(false);
        studio.removed();
    }

    /** The world keeps running, so the tab list can be checked right away. */
    @Override
    public boolean shouldPauseGame() {
        return false;
    }

    @Override
    public void render(int mouseX, int mouseY, float delta) {
        renderBackground();
        studio.render(new ScreenGfx(textRenderer), mouseX, mouseY);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        studio.mouseClicked(mouseX, mouseY, button, hasShiftDown());
    }

    @Override
    protected void mouseDragged(int mouseX, int mouseY, int button, long time) {
        studio.mouseDragged(mouseX, mouseY);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int button) {
        studio.mouseReleased();
    }

    @Override
    public void handleMouse() {
        super.handleMouse();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            studio.mouseScrolled(Math.signum(wheel));
        }
    }

    @Override
    protected void keyPressed(char character, int code) {
        boolean ctrl = hasControlDown();
        if (!studio.keyPressed(key(character, code, ctrl), ctrl, hasShiftDown()) && code == Keyboard.KEY_ESCAPE) {
            close();
            return;
        }
        if (!ctrl && character >= ' ' && character != 127) {
            studio.charTyped(character);
        }
    }

    private static Key key(char character, int code, boolean ctrl) {
        switch (code) {
            case Keyboard.KEY_ESCAPE:
                return Key.ESCAPE;
            case Keyboard.KEY_RETURN:
            case Keyboard.KEY_NUMPADENTER:
                return Key.ENTER;
            case Keyboard.KEY_TAB:
                return Key.TAB;
            case Keyboard.KEY_BACK:
                return Key.BACKSPACE;
            case Keyboard.KEY_DELETE:
                return Key.DELETE;
            case Keyboard.KEY_LEFT:
                return Key.LEFT;
            case Keyboard.KEY_RIGHT:
                return Key.RIGHT;
            case Keyboard.KEY_HOME:
                return Key.HOME;
            case Keyboard.KEY_END:
                return Key.END;
            default:
                break;
        }
        if (!ctrl) {
            return Key.OTHER;
        }
        // The typed character follows the keyboard layout, so Ctrl+Z is the key labelled Z on QWERTZ keyboards too.
        // With Ctrl held it arrives as a control character from 1 (A) to 26 (Z).
        char letter = character >= 1 && character <= 26 ? (char) ('a' + character - 1) : Character.toLowerCase(character);
        if (letter < 'a' || letter > 'z') {
            letter = code == Keyboard.KEY_A ? 'a' : code == Keyboard.KEY_C ? 'c' : code == Keyboard.KEY_V ? 'v'
                    : code == Keyboard.KEY_X ? 'x' : code == Keyboard.KEY_Y ? 'y' : code == Keyboard.KEY_Z ? 'z' : 0;
        }
        switch (letter) {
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
