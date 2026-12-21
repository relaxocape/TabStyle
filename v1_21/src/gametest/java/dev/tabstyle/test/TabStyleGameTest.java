package dev.tabstyle.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.tabstyle.common.Config;
import dev.tabstyle.common.Lang;
import dev.tabstyle.v1_21.MenuScreen;
import dev.tabstyle.core.NameStyle;
import dev.tabstyle.core.Presets;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.MixinEnvironment;

import java.lang.reflect.Constructor;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Starts the real game, uses the menu with real mouse and keyboard input and looks at the tab list. */
@SuppressWarnings("UnstableApiUsage")
public final class TabStyleGameTest implements FabricClientGameTest {
    private ClientGameTestContext context;
    private int left;
    private int top;
    private int panelW;
    private int panelH;
    private int railW;
    private int previewH;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        context.runOnClient(mc -> {
            Config.get().style = new NameStyle();
            Config.get().looks.clear();
            Config.get().enabled = true;
        });

        // The menu has to work from the title screen too, where no player or world exists.
        context.setScreen(() -> new MenuScreen(null));
        context.waitTicks(3);
        context.takeScreenshot("title_screen_menu");
        context.setScreen(() -> null);

        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getClientWorld().waitForChunksRender();
            MixinEnvironment.getCurrentEnvironment().audit();
            String name = context.computeOnClient(mc -> mc.getUser().getName());
            world.getServer().runCommand("time set noon");
            world.getServer().runCommand("scoreboard objectives add list dummy");
            world.getServer().runCommand("scoreboard objectives setdisplay list list");
            world.getServer().runCommand("team add vip");
            world.getServer().runCommand("team modify vip prefix {\"text\":\"[VIP] \",\"color\":\"gold\"}");
            world.getServer().runCommand("team join vip " + name);
            context.waitTicks(10);

            for (int[] size : new int[][]{{854, 480}, {1280, 720}, {1920, 1080}, {640, 480}}) {
                context.getInput().resizeWindow(size[0], size[1]);
                context.waitTicks(2);
                useMenu(size[0] + "x" + size[1]);
            }

            context.getInput().resizeWindow(1280, 720);
            nameTags(world);
            germanPages();

            context.getInput().resizeWindow(1280, 720);
            showTabList("plain", s -> {
            });
            for (Presets.Preset preset : Presets.ALL) {
                showTabList("preset_" + preset.name().replace(' ', '_'), s -> Config.get().style = preset.style().copy());
            }
            showTabList("everything", s -> {
                s.paint = NameStyle.PaintMode.GRADIENT;
                s.prefix.text = "★";
                s.suffix.text = "PRO";
                s.suffix.bracket = NameStyle.Bracket.SQUARE;
                s.suffix.matchName = false;
                s.bold = true;
                s.line = NameStyle.Line.DASHED;
                s.outline = true;
                s.backdrop = NameStyle.Backdrop.ROUNDED;
                s.border = true;
                s.motion = NameStyle.Motion.WAVE;
                s.sparkles = true;
                s.anim = NameStyle.Anim.FLOW;
            });
        }
        context.getInput().resizeWindow(854, 480);
    }

    /** The name above the own head, seen from the front: standing, sneaking, switched off and with a server's own tag. */
    private void nameTags(TestSingleplayerContext world) {
        world.getServer().runCommand("tp @a ~ ~ ~ 0 0");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        showTag("plain", s -> {
        });
        for (int i : new int[]{1, 3, 4, 5, 7, 8, 11, 12}) {
            showTag(Presets.ALL.get(i).name().replace(' ', '_'), s -> Config.get().style = Presets.ALL.get(i).style().copy());
        }
        Edit everything = s -> {
            s.paint = NameStyle.PaintMode.GRADIENT;
            s.prefix.text = "★";
            s.bold = true;
            s.outline = true;
            s.line = NameStyle.Line.DASHED;
            s.backdrop = NameStyle.Backdrop.ROUNDED;
            s.border = true;
            s.motion = NameStyle.Motion.WAVE;
            s.sparkles = true;
        };
        showTag("everything", everything);
        context.getInput().holdKey(options -> options.keyShift);
        showTag("everything_sneaking", everything);
        context.getInput().releaseKey(options -> options.keyShift);
        world.getServer().runCommand("time set midnight");
        showTag("everything_night", everything);
        world.getServer().runCommand("time set noon");
        context.runOnClient(mc -> Config.get().nameTag = false);
        showTag("switched_off", everything);
        context.runOnClient(mc -> Config.get().nameTag = true);
        world.getServer().runCommand("execute at @p run summon text_display ~ ~2.3 ~ {billboard:\"center\",text:{\"selector\":\"@p\"},Tags:[\"t\"]}");
        context.waitTicks(10);
        showTag("server_has_own", everything);
        world.getServer().runCommand("kill @e[tag=t]");
        // From behind as well, the way most people look at their own tag, with each outline thickness.
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        showTag("everything_back", everything);
        for (NameStyle.OutlineSize size : NameStyle.OutlineSize.values()) {
            showTag("outline_back_" + size.name().toLowerCase(java.util.Locale.ROOT), s -> {
                s.paint = NameStyle.PaintMode.GRADIENT;
                s.outline = true;
                s.outlineSize = size;
            });
        }
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        for (NameStyle.OutlineSize size : NameStyle.OutlineSize.values()) {
            showTag("outline_front_" + size.name().toLowerCase(java.util.Locale.ROOT), s -> {
                s.paint = NameStyle.PaintMode.GRADIENT;
                s.outline = true;
                s.outlineSize = size;
            });
        }
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
    }

    private void showTag(String label, Edit edit) {
        context.runOnClient(mc -> {
            Config.get().style = new NameStyle();
            edit.apply(Config.get().style);
        });
        context.waitTicks(6);
        context.takeScreenshot("tag_" + label);
    }

    private void useMenu(String label) {
        context.runOnClient(mc -> Config.get().style = new NameStyle());
        context.getInput().pressKey(InputConstants.KEY_J);
        context.waitForScreen(MenuScreen.class);
        measure();

        openPage(0);
        context.takeScreenshot(label + "_looks");
        click(left + railW + 9 + 30, top + 22 + previewH + 40); // first tile
        clickTile(1);
        check(style().paint == NameStyle.PaintMode.GRADIENT, "clicking a look applies it");
        shortcut(InputConstants.KEY_Z, 'z');
        check(style().paint == NameStyle.PaintMode.SOLID, "Ctrl+Z undoes it");
        shortcut(InputConstants.KEY_Y, 'y');
        check(style().paint == NameStyle.PaintMode.GRADIENT, "Ctrl+Y brings it back");

        openPage(1);
        click(left + panelW - 40, top + 22 + previewH + 17);
        context.getInput().typeChars("Captain");
        context.waitTicks(2);
        check(style().nickname.equals("Captain"), "typing sets the shown name, got: " + style().nickname);
        context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        context.waitTicks(1);
        check(style().nickname.equals("Captai"), "backspace works, got: " + style().nickname);
        click(left + panelW - 40, top + 22 + previewH + 17 + 23);
        context.getInput().typeChars("VIP");
        context.waitTicks(2);
        check(style().prefix.text.equals("VIP"), "typing sets the prefix, got: " + style().prefix.text);
        check(style().nickname.equals("Captai"), "the other field is untouched");
        context.takeScreenshot(label + "_name");
        context.getInput().scroll(-30);
        context.waitTicks(12);
        context.takeScreenshot(label + "_name_bottom");

        openPage(2);
        click(left + railW + 9 + 12, top + 22 + previewH + 18);
        check(style().bold, "bold button works");
        context.takeScreenshot(label + "_style");

        openPage(3);
        context.takeScreenshot(label + "_color");
        openPage(4);
        context.runOnClient(mc -> {
            style().backdrop = NameStyle.Backdrop.ROUNDED;
            style().border = true;
        });
        openPage(4);
        context.takeScreenshot(label + "_backdrop");
        openPage(5);
        context.takeScreenshot(label + "_effects");
        openPage(6);
        context.takeScreenshot(label + "_options");

        // Colour picker: open it from the gradient row, drag the field, close with Escape.
        openPage(3);
        List<Integer> before = new java.util.ArrayList<>(style().colors);
        boolean wide = contentW() >= 280;
        click(left + railW + 9 + 10, top + 22 + previewH + 7 + (wide ? 16 : 28) + 3 + 25);
        context.waitTicks(2);
        int[] gui = context.computeOnClient(mc -> new int[]{mc.screen.width, mc.screen.height});
        click((gui[0] - 204) / 2 + 8 + 90, Math.min(top + 22 + previewH + 1 + 5, gui[1] - 148 - 3) + 20 + 10);
        context.takeScreenshot(label + "_picker");
        check(!before.equals(style().colors), "the picker changes the color");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(1);
        check(context.computeOnClient(mc -> mc.screen instanceof MenuScreen), "Escape closes the picker first");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(1);
        check(context.computeOnClient(mc -> mc.screen == null), "Escape then closes the menu");
    }

    /** German words are longer, so this is where texts would overflow first. Smallest common window on purpose. */
    private void germanPages() {
        language("de_de");
        context.runOnClient(mc -> Config.get().style = Presets.ALL.get(11).style().copy());
        context.getInput().pressKey(InputConstants.KEY_J);
        context.waitForScreen(MenuScreen.class);
        measure();
        for (int i = 0; i < 7; i++) {
            openPage(i);
            context.takeScreenshot("german_" + i);
        }
        context.getInput().scroll(-30);
        context.waitTicks(12);
        context.takeScreenshot("german_options_bottom");
        context.setScreen(() -> null);
        language("en_us");
    }

    private void language(String code) {
        CompletableFuture<?> reload = context.computeOnClient(mc -> {
            mc.options.languageCode = code;
            mc.getLanguageManager().setSelected(code);
            return mc.reloadResourcePacks();
        });
        context.waitFor(mc -> reload.isDone() && mc.getOverlay() == null, 20 * 120);
    }

    private interface Edit {
        void apply(NameStyle style);
    }

    private void showTabList(String label, Edit edit) {
        context.runOnClient(mc -> {
            Config.get().style = new NameStyle();
            edit.apply(Config.get().style);
        });
        context.getInput().holdKey(options -> options.keyPlayerList);
        context.waitTicks(8);
        context.takeScreenshot("tab_" + label);
        context.getInput().releaseKey(options -> options.keyPlayerList);
        context.waitTicks(1);
    }

    private static NameStyle style() {
        return Config.get().style;
    }

    /** Same layout rules as the menu. */
    private void measure() {
        context.waitTicks(1);
        int[] gui = context.computeOnClient(mc -> new int[]{mc.screen.width, mc.screen.height});
        panelW = Math.min(gui[0] - 12, 480);
        panelH = Math.min(gui[1] - 12, 330);
        left = (gui[0] - panelW) / 2;
        top = (gui[1] - panelH) / 2;
        railW = context.computeOnClient(mc -> {
            int widest = 0;
            for (String page : new String[]{"looks", "name", "style", "color", "backdrop", "effects", "options"}) {
                widest = Math.max(widest, mc.font.width(Lang.tr("tabstyle.page." + page)));
            }
            return Math.min(widest + 23, panelW / 3);
        });
        previewH = panelH >= 290 ? 80 : 46;
    }

    private int contentW() {
        return panelW - railW - 22;
    }

    private void openPage(int index) {
        int step = Math.min(22, (panelH - 22 - previewH - 1 - 24 - 8) / 7);
        click(left + 30, top + 22 + previewH + 1 + 5 + index * step + step / 2);
        context.waitTicks(2);
    }

    private void clickTile(int index) {
        int columns = Math.max(2, (contentW() + 5) / 97);
        int tw = (contentW() - (columns - 1) * 5) / columns;
        click(left + railW + 9 + index * (tw + 5) + tw / 2, top + 22 + previewH + 7 + 16 + 19);
        context.waitTicks(2);
    }

    private void click(int guiX, int guiY) {
        double scale = context.computeOnClient(TabStyleGameTest::scale);
        context.getInput().setCursorPos((guiX + 0.5) * scale, (guiY + 0.5) * scale);
        context.waitTicks(1);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
    }

    private static double scale(Minecraft mc) {
        return mc.getWindow().getScreenWidth() / (double) mc.getWindow().getGuiScaledWidth();
    }

    /** The test tool never reports Ctrl as held, so shortcuts are handed to the screen as finished events. */
    private void shortcut(int key, int keycode) {
        context.runOnClient(mc -> mc.screen.keyPressed(controlKey(key, keycode)));
        context.waitTicks(2);
    }

    private static KeyEvent controlKey(int key, int keycode) {
        int control = InputConstants.MOD_CONTROL;
        try {
            Constructor<?> constructor = KeyEvent.class.getDeclaredConstructors()[0];
            return (KeyEvent) (constructor.getParameterCount() == 3
                    ? constructor.newInstance(key, keycode, control) // 26.3
                    : constructor.newInstance(key, keycode, control, false)); // 26.4
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError("Failed: " + what);
        }
    }
}
