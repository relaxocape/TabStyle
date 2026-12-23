package dev.tabstyle.test;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import dev.tabstyle.common.Config;
import dev.tabstyle.common.Lang;
import dev.tabstyle.common.Names;
import dev.tabstyle.common.Online;
import dev.tabstyle.v1_21.MenuScreen;
import dev.tabstyle.v1_21.TabNames;
import dev.tabstyle.core.NameStyle;
import dev.tabstyle.core.Presets;
import dev.tabstyle.core.StyleCodec;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import org.spongepowered.asm.mixin.MixinEnvironment;

import java.lang.reflect.Constructor;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;

/** Starts the real game, uses the menu with real mouse and keyboard input and looks at the tab list. */
@SuppressWarnings("UnstableApiUsage")
public final class TabStyleGameTest implements FabricClientGameTest {
    /** Set together with service/test/local.js, see there. Without it the online part is left out. */
    private static final String SERVICE = System.getProperty("tabstyle.service", "");
    private static final UUID FOX = UUID.fromString("5a1f0e4c-7b1d-4c55-9a3e-0d8a4b7c6e21");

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
            Config.get().setStyle(new NameStyle());
            Config.get().looks.clear();
            Config.get().enabled = true;
            Config.get().onlineAsked = true;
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

            if (SERVICE.startsWith("http://localhost")) {
                online(world);
            }
            for (int[] size : new int[][]{{854, 480}, {1280, 720}, {1920, 1080}, {640, 480}}) {
                context.getInput().resizeWindow(size[0], size[1]);
                context.waitTicks(2);
                useMenu(size[0] + "x" + size[1]);
            }

            context.getInput().resizeWindow(1280, 720);
            nameTags(world);
            friendsAndChat(world);
            settingsLogic();
            for (String language : new String[]{"de_de", "fr_fr", "es_es", "pl_pl"}) {
                pagesIn(language);
            }
            language("en_us");

            context.getInput().resizeWindow(1280, 720);
            showTabList("plain", s -> {
            });
            for (Presets.Preset preset : Presets.ALL) {
                showTabList("preset_" + preset.name().replace(' ', '_'), s -> Config.get().setStyle(preset.style().copy()));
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
            showTag(Presets.ALL.get(i).name().replace(' ', '_'), s -> Config.get().setStyle(Presets.ALL.get(i).style().copy()));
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
            Config.get().setStyle(new NameStyle());
            edit.apply(Config.get().style());
        });
        context.waitTicks(6);
        context.takeScreenshot("tag_" + label);
    }

    private void useMenu(String label) {
        context.runOnClient(mc -> Config.get().setStyle(new NameStyle()));
        context.getInput().pressKey(InputConstants.KEY_J);
        context.waitForScreen(MenuScreen.class);
        measure();

        openPage(0);
        context.takeScreenshot(label + "_looks");
        clickTile(1);
        check(style().paint == NameStyle.PaintMode.GRADIENT, "clicking a look applies it");
        shortcut(InputConstants.KEY_Z, 'z');
        check(style().paint == NameStyle.PaintMode.SOLID, "Ctrl+Z undoes it");
        shortcut(InputConstants.KEY_Y, 'y');
        check(style().paint == NameStyle.PaintMode.GRADIENT, "Ctrl+Y brings it back");

        openPage(1);
        context.takeScreenshot(label + "_customize");
        togglePart(0);
        click(left + panelW - 40, contentTop() + 6 + PART + 10);
        context.getInput().typeChars("Captain");
        context.waitTicks(2);
        check(style().nickname.equals("Captain"), "typing sets the shown name, got: " + style().nickname);
        context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        context.waitTicks(1);
        check(style().nickname.equals("Captai"), "backspace works, got: " + style().nickname);
        click(left + panelW - 40, contentTop() + 6 + PART + 10 + 23);
        context.getInput().typeChars("VIP");
        context.waitTicks(2);
        check(style().prefix.text.equals("VIP"), "typing goes on when the page gets more rows, got: " + style().prefix.text);
        check(style().nickname.equals("Captai"), "the other field is untouched");
        context.takeScreenshot(label + "_name");
        togglePart(0);

        togglePart(2);
        click(left + railW + 9 + 12, contentTop() + 6 + 2 * PART + PART + 11 - scrolled(2));
        check(style().bold, "bold button works");
        context.takeScreenshot(label + "_letters");
        closePart(2);

        context.runOnClient(mc -> {
            style().backdrop = NameStyle.Backdrop.ROUNDED;
            style().border = true;
        });
        togglePart(3);
        context.takeScreenshot(label + "_background");
        closePart(3);
        togglePart(4);
        context.takeScreenshot(label + "_effects");
        closePart(4);
        context.waitTicks(12);
        context.takeScreenshot(label + "_customize_set");

        // Colour picker: open it from the gradient row, drag the field, close with Escape.
        togglePart(1);
        context.takeScreenshot(label + "_colors");
        List<Integer> before = new java.util.ArrayList<>(style().colors);
        boolean wide = contentW() >= 280;
        click(left + railW + 9 + 10, contentTop() + 6 + PART - scrolled(1) + PART + (wide ? 16 : 28) + 3 + 25);
        context.waitTicks(2);
        int[] gui = context.computeOnClient(mc -> new int[]{mc.screen.width, mc.screen.height});
        click((gui[0] - 204) / 2 + 8 + 90, Math.min(contentTop() + 5, gui[1] - 148 - 3) + 20 + 10);
        context.takeScreenshot(label + "_picker");
        check(!before.equals(style().colors), "the picker changes the color");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(1);
        check(context.computeOnClient(mc -> mc.screen instanceof MenuScreen), "Escape closes the picker first");
        closePart(1);

        openPage(2);
        context.takeScreenshot(label + "_friends");
        openPage(3);
        context.takeScreenshot(label + "_settings");
        context.getInput().scroll(-30);
        context.waitTicks(12);
        context.takeScreenshot(label + "_settings_bottom");
        openPage(0);

        // This server only: the usual design has to survive.
        NameStyle usual = context.computeOnClient(mc -> style());
        click(left + railW / 2, contentTop() + contentH() - 31 + 19);
        context.waitTicks(2);
        check(context.computeOnClient(mc -> Config.get().hasServerLook() && style() != usual), "the button on the left gives this world its own look");
        clickTile(2);
        context.takeScreenshot(label + "_scope");
        check(style().colors.equals(Presets.ALL.get(2).style().colors), "changes go to this world's look");
        check(!usual.colors.equals(style().colors), "and not to the usual one");
        click(left + railW / 2, contentTop() + contentH() - 31 + 19);
        context.waitTicks(2);
        check(context.computeOnClient(mc -> style() == usual), "clicking again brings the usual look back");
        context.runOnClient(mc -> Config.get().removeServerLook(Config.get().account().servers.get(0)));
        context.waitTicks(2);

        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(1);
        check(context.computeOnClient(mc -> mc.screen == null), "Escape then closes the menu");
    }

    /** Friends with the menu, then names in chat: the own one, a friend's and the parts around them. */
    private void friendsAndChat(TestSingleplayerContext world) {
        String self = context.computeOnClient(mc -> mc.getUser().getName());
        context.runOnClient(mc -> {
            Config.get().friends.clear();
            Config.get().setStyle(Presets.ALL.get(1).style().copy());
            style().prefix.text = "★";
            mc.keyboardHandler.setClipboard(StyleCodec.toCode(Presets.ALL.get(2).style(), "Sunny_Fox"));
        });
        context.getInput().pressKey(InputConstants.KEY_J);
        context.waitForScreen(MenuScreen.class);
        measure();
        openPage(2);
        int how = context.computeOnClient(mc -> mc.font.split(Component.literal(Lang.tr("tabstyle.friends.how")), contentW()).size());
        click(left + railW + 9 + 40, contentTop() + 6 + 16 + how * 10 + 5 + 23 + 10);
        context.waitTicks(3);
        context.takeScreenshot("friend_added");
        check(context.computeOnClient(mc -> Config.get().friend("sunny_fox") != null), "a copied code adds its owner as a friend");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(2);
        world.getServer().runCommand("tellraw @a [{\"text\":\"<\"},{\"text\":\"" + self + "\",\"click_event\":{\"action\":\"suggest_command\",\"command\":\"/msg \"}},{\"text\":\"> hello \"},{\"text\":\"Sunny_Fox\",\"color\":\"red\"},{\"text\":\", not Sunny_Fox2\"}]");
        world.getServer().runCommand("tellraw @a {\"text\":\"" + self + " " + "joined the game and wrote a long line that has to wrap around in the chat ".repeat(2) + self + "\",\"color\":\"yellow\"}");
        context.waitTicks(5);
        context.takeScreenshot("chat");
        context.runOnClient(mc -> {
            String shown = TabNames.restyleChat(Component.literal("<" + self + "> hi Sunny_Fox")).getString();
            check(shown.equals("<★ " + self + "> hi Sunny_Fox"), "only the look changes in chat, got: " + shown);
            Config.get().chat = false;
            Config.touch();
            mc.gui.getChat().rescaleChat();
        });
        context.waitTicks(2);
        context.takeScreenshot("chat_off");
        context.runOnClient(mc -> {
            Config.get().chat = true;
            Config.get().friends.clear();
            Config.touch();
        });
    }

    /** The whole way: turning it on in the menu, sending the own look, and another player who joins, changes and leaves. */
    private void online(TestSingleplayerContext world) {
        UUID self = context.computeOnClient(mc -> mc.getUser().getProfileId());
        NameStyle fox = Presets.ALL.get(5).style().copy();
        fox.nickname = "Fox King";
        fox.prefix.text = "✦";
        service("POST", "/test/player?id=" + self, "");
        service("POST", "/test/look?id=" + FOX, StyleCodec.toJson(fox));
        context.runOnClient(mc -> {
            Config.get().onlineAsked = false;
            Config.get().setStyle(Presets.ALL.get(1).style().copy());
            style().nickname = "Captain";
        });
        context.getInput().pressKey(InputConstants.KEY_J);
        context.waitForScreen(MenuScreen.class);
        measure();
        openPage(0);
        context.takeScreenshot("online_ask");
        int ask = context.computeOnClient(mc -> mc.font.split(Component.literal(Lang.tr("tabstyle.online.ask")), contentW()).size());
        click(left + railW + 9 + 40, contentTop() + 6 + 16 + ask * 10 + 5 + 10);
        waitUntil("the own look is sent", () -> Online.state() == Online.State.SHARED);
        check(service("GET", "/test/look?id=" + self, "").contains("Captain"), "the service has the own look");
        openPage(2);
        context.takeScreenshot("online_on");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);

        fox(world, true);
        waitUntil("the look of a player who joined arrives", () -> shown().equals("Fox King"));
        context.getInput().holdKey(options -> options.keyPlayerList);
        context.waitTicks(8);
        context.takeScreenshot("online_tab");
        context.getInput().releaseKey(options -> options.keyPlayerList);
        context.waitTicks(4);
        context.takeScreenshot("online_tag");

        fox.nickname = "Fox Queen";
        service("POST", "/test/look?id=" + FOX, StyleCodec.toJson(fox));
        fox(world, false);
        context.waitTicks(45);
        fox(world, true);
        waitUntil("a changed look arrives when the player joins again", () -> shown().equals("Fox Queen"));

        service("POST", "/test/down?on=1", "");
        context.runOnClient(mc -> {
            style().nickname = "Pirate";
            Online.sync();
        });
        waitUntil("a missing service is noticed", () -> Online.state() == Online.State.UNREACHABLE);
        context.runOnClient(mc -> check(shown().equals("Fox Queen") && TabNames.restyleChat(Component.literal(mc.getUser().getName()))
                .getString().equals("Pirate"), "without the service everything stays as it was"));
        service("POST", "/test/down?on=0", "");
        context.runOnClient(mc -> Online.sync());
        waitUntil("the look is sent once the service is back", () -> Online.state() == Online.State.SHARED);

        context.runOnClient(mc -> {
            Config.get().online = false;
            Online.sync();
        });
        waitUntil("switching off removes the look", () -> service("GET", "/test/look?id=" + self, "").equals("{}"));
        check(shown().isEmpty(), "switched off, others look normal again");
        fox(world, false);
        context.runOnClient(mc -> Config.get().setStyle(new NameStyle()));
    }

    private static String shown() {
        NameStyle style = Names.of(FOX, "Sunny_Fox");
        return style == null ? "" : style.nickname;
    }

    /** Another player joins or leaves. */
    private void fox(TestSingleplayerContext world, boolean joins) {
        world.getServer().runOnServer(server -> {
            var level = server.overworld();
            var me = server.getPlayerList().getPlayers().get(0);
            var fox = FakePlayer.get(level, new GameProfile(FOX, "Sunny_Fox"));
            if (joins) {
                server.getPlayerList().broadcastAll(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(fox)));
                fox.setPos(me.position().add(me.getLookAngle().multiply(1, 0, 1).scale(3)));
                level.addNewPlayer(fox);
            } else {
                level.removePlayerImmediately(fox, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                server.getPlayerList().broadcastAll(new ClientboundPlayerInfoRemovePacket(List.of(FOX)));
            }
        });
        context.waitTicks(3);
    }

    /** By the clock and not in ticks, since tests run faster than the game but the network does not. */
    private void waitUntil(String what, BooleanSupplier done) {
        for (long end = System.currentTimeMillis() + 45_000; !context.computeOnClient(mc -> done.getAsBoolean()); ) {
            check(System.currentTimeMillis() < end, what);
            context.waitTicks(5);
        }
    }

    private static String service(String method, String path, String body) {
        try (HttpClient http = HttpClient.newHttpClient()) {
            return http.send(HttpRequest.newBuilder(URI.create(SERVICE + path))
                    .method(method, HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString()).body();
        } catch (java.io.IOException | InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    /** What "Surprise me" keeps, the old settings file and other accounts. No screen needed. */
    private void settingsLogic() {
        context.runOnClient(mc -> {
            NameStyle old = Presets.ALL.get(7).style().copy();
            NameStyle next = Presets.random(new java.util.Random(4));
            next.takeColors(old);
            next.takeEffects(old);
            check(next.colors.equals(old.colors) && next.sparkles == old.sparkles, "locked parts are kept");
            NameStyle newer = StyleCodec.fromJson("{\"backdrop\":\"HEXAGON\",\"bold\":true,\"hat\":3}");
            check(newer.backdrop == NameStyle.Backdrop.NONE && newer.bold, "looks from newer versions still work");
            check("Sunny_Fox".equals(StyleCodec.ownerOf(StyleCodec.toCode(old, "Sunny_Fox"))), "codes know their owner");
            check(StyleCodec.fromCode("TABSTYLE1-nonsense") == null && StyleCodec.ownerOf("x") == null, "broken codes are refused");
        });
    }

    /** Other languages have longer words, so this is where texts would overflow first. */
    private void pagesIn(String code) {
        language(code);
        context.runOnClient(mc -> Config.get().setStyle(Presets.ALL.get(11).style().copy()));
        context.getInput().pressKey(InputConstants.KEY_J);
        context.waitForScreen(MenuScreen.class);
        measure();
        for (int i = 0; i < 4; i++) {
            openPage(i);
            context.takeScreenshot(code + "_" + i);
        }
        openPage(1);
        for (int i = 0; i < 5; i++) {
            togglePart(i);
            context.takeScreenshot(code + "_part_" + i);
            closePart(i);
        }
        context.setScreen(() -> null);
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
            Config.get().setStyle(new NameStyle());
            edit.apply(Config.get().style());
        });
        context.getInput().holdKey(options -> options.keyPlayerList);
        context.waitTicks(8);
        context.takeScreenshot("tab_" + label);
        context.getInput().releaseKey(options -> options.keyPlayerList);
        context.waitTicks(1);
    }

    private static NameStyle style() {
        return Config.get().style();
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
            for (String page : new String[]{"looks", "customize", "friends", "settings"}) {
                widest = Math.max(widest, mc.font.width(Lang.tr("tabstyle.page." + page)));
            }
            widest = Math.max(widest, mc.font.width(Lang.tr("tabstyle.scope.label")) - 6);
            widest = Math.max(widest, mc.font.width(Lang.tr("tabstyle.scope.everywhere")));
            return Math.min(widest + 23, panelW / 3);
        });
        previewH = panelH >= 290 ? 80 : 46;
    }

    private int contentW() {
        return panelW - railW - 22;
    }

    /** Height of a closed part on the Customize page with the gap below it. */
    private static final int PART = 24;

    private int contentTop() {
        return top + 22 + previewH + 1;
    }

    private int contentH() {
        return panelH - 24 - 22 - previewH - 1;
    }

    private void openPage(int index) {
        click(left + 30, contentTop() + 5 + index * 22 + 11);
        context.waitTicks(2);
    }

    /** Opens part number {@code index} while all are closed. */
    private void togglePart(int index) {
        context.getInput().scroll(30);
        context.waitTicks(12);
        click(left + railW + 60, contentTop() + 6 + index * PART + 10 - scrolledToSee(index));
        context.waitTicks(12);
    }

    /** Low windows cannot show all five closed parts at once. */
    private int scrolledToSee(int index) {
        int hidden = 6 + index * PART + 21 - contentH();
        if (hidden <= 0) {
            return 0;
        }
        context.getInput().scroll(-30);
        context.waitTicks(12);
        return 5 * PART + 10 - contentH();
    }

    /** How far the page is scrolled after opening a part: its title bar goes to the top if there is enough below it. */
    private int scrolled(int index) {
        return context.computeOnClient(mc -> mc.screen instanceof MenuScreen menu ? menu.studio().scrolled() : 0);
    }

    private void closePart(int index) {
        click(left + railW + 60, contentTop() + 6 + index * PART + 10 - scrolled(index));
        context.waitTicks(12);
    }

    private void clickTile(int index) {
        int columns = Math.max(2, (contentW() + 5) / 97);
        int tw = (contentW() - (columns - 1) * 5) / columns;
        click(left + railW + 9 + index % columns * (tw + 5) + tw / 2, top + 22 + previewH + 7 + 16 + 19 + index / columns * 43);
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
