package dev.tabstyle.v1_8;

import dev.tabstyle.common.Canvas;
import dev.tabstyle.common.Clock;
import dev.tabstyle.common.Config;
import dev.tabstyle.common.NameRenderer;
import dev.tabstyle.common.Names;
import dev.tabstyle.common.TabStyle;
import dev.tabstyle.core.Composer;
import dev.tabstyle.core.Glyph;
import dev.tabstyle.core.NameFinder;
import dev.tabstyle.core.NameStyle;
import dev.tabstyle.core.Text;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.world.level.LevelInfo;

import java.util.List;
import java.util.UUID;

/**
 * Connects the style to the tab list. The name's text is replaced where the list asks for it, and the design itself is
 * drawn when exactly that text is drawn. Player data itself is never changed, so mods that read the tab list still see
 * the real names.
 */
public final class TabNames {
    private static final Names.Recent<String> RECENT = new Names.Recent<>();

    private TabNames() {
    }

    public static String restyle(String original, PlayerListEntry info) {
        Config config = Config.get();
        if (!config.enabled || original == null || info == null || Names.failed()) {
            return original;
        }
        try {
            MinecraftClient mc = MinecraftClient.getInstance();
            UUID self = mc.player != null ? mc.player.getUuid() : mc.getSession().getProfile().getId();
            boolean mine = self != null && self.equals(info.getProfile().getId());
            Names.Plate<String> plate = compose(config, original,
                    mine ? info.getProfile().getName() : mc.getSession().getUsername(), mine,
                    mine && info.getGameMode() == LevelInfo.GameMode.SPECTATOR);
            if (plate == null) {
                return original;
            }
            RECENT.add(plate);
            return plate.full;
        } catch (RuntimeException | LinkageError e) {
            Names.turnOff(e);
            return original;
        }
    }

    /** The same for the name above the own head. */
    static Names.Plate<String> restyleOwnTag(String original, String username) {
        Config config = Config.get();
        if (!config.enabled || Names.failed()) {
            return null;
        }
        try {
            return compose(config, original, username, true, false);
        } catch (RuntimeException | LinkageError e) {
            Names.turnOff(e);
            return null;
        }
    }

    private static Names.Plate<String> compose(Config config, String original, String username, boolean mine,
                                               boolean spectator) {
        if (original == null || (!mine && !config.findInCustomLists)) {
            return null;
        }
        String before = "";
        String after = "";
        if (!mine || config.keepServerText) {
            String visible = Texts.strip(original);
            int at = NameFinder.find(visible, username);
            if (at < 0) {
                if (!mine || Text.isBlank(visible)) {
                    return null;
                }
                // The server shows something else entirely, such as a nickname. Style the whole entry then.
            } else {
                int start = Texts.rawIndex(original, at);
                int end = Texts.rawIndex(original, at + username.length());
                before = original.substring(0, start);
                // The rest keeps the colour it had, which the name in between would otherwise reset.
                after = end >= original.length() ? "" : Texts.activeCodes(original.substring(0, end)) + original.substring(end);
            }
        }

        NameStyle style = Names.effective(config);
        double time = Clock.now();
        List<Glyph> glyphs = Composer.compose(style, username, time, spectator);
        // The text the game gets keeps the same colours from frame to frame, even for moving designs. It only shows
        // when something draws it without TabStyle, and then nearest-colour codes that jump around would flicker.
        List<Glyph> still = Composer.compose(style, username, 0, spectator);
        // A new string object every time, so that it can be told apart from any other text that is drawn.
        String full = new String(before + Texts.format(still, true) + "§r" + after);
        // 1.8.9 has no exact colours in text, so TabStyle always draws its names itself.
        return new Names.Plate<>(full, before, glyphs, after, style, time);
    }

    private static boolean drawingOwn;

    /**
     * Called for every text the game's font draws, so the common case must be nearly free. Hooking the font instead of
     * the tab list also finds the name when another mod draws the tab list its own way, or records it for later.
     */
    public static boolean draw(TextRenderer font, String text, float x, float y, int color, boolean shadow) {
        // Only names made for the tab list are looked for here, the name tag above the head is handled on its own.
        // (Asking whether a name tag is being drawn is not reliable: name tag mods such as PolyNametag cancel the game's
        // label drawing half way, so its end is never seen.)
        if (drawingOwn || text == null || RECENT.isEmpty()) {
            return false;
        }
        Names.Plate<String> plate = find(text);
        if (plate == null && text != null && text.startsWith("§o")) {
            // Spectators: the game puts italics in front of the name it got. The glyphs are italic already.
            plate = find(text.substring(2));
        }
        String around = null;
        if (plate == null) {
            // Some mods take the finished name and put more text around it, such as HyInfo with Hypixel stats.
            plate = RECENT.findInside(text);
            if (plate == null) {
                return false;
            }
            around = text;
        }
        drawingOwn = true;
        try {
            if (around == null) {
                draw(Canvas.of(new ScreenGfx(font)), font, plate, Math.round(x), Math.round(y), color, shadow);
            } else {
                drawInside(font, around, plate, Math.round(x), Math.round(y), color, shadow);
            }
            return true;
        } catch (RuntimeException | LinkageError e) {
            Names.turnOff(e);
            return false;
        } finally {
            drawingOwn = false;
        }
    }

    static void draw(Canvas canvas, TextRenderer font, Names.Plate<String> plate, int x, int y, int color, boolean shadow) {
        int alpha = (color >>> 24) == 0 ? 255 : color >>> 24;
        int base = (alpha << 24) | 0xFFFFFF;
        int styledX = x + (plate.before.isEmpty() ? 0 : font.getStringWidth(plate.before));
        int width = NameRenderer.draw(canvas, TabStyle.platform().metrics(), plate.glyphs, plate.style, styledX, y, alpha,
                plate.time, shadow);
        if (!plate.before.isEmpty() && alpha >= 4) {
            Texts.draw(font, plate.before, x, y, base, shadow);
        }
        if (!plate.after.isEmpty() && alpha >= 4) {
            Texts.draw(font, plate.after, styledX + width, y, base, shadow);
        }
    }

    /** Draws a text that holds the finished name somewhere inside: the text around it as it is, the name styled. */
    private static void drawInside(TextRenderer font, String text, Names.Plate<String> plate, int x, int y, int color,
                                   boolean shadow) {
        int start = text.indexOf(plate.full);
        int end = start + plate.full.length();
        String head = text.substring(0, start);
        String tail = text.substring(end);
        int alpha = (color >>> 24) == 0 ? 255 : color >>> 24;
        if (!head.isEmpty() && alpha >= 4) {
            Texts.draw(font, head, x, y, color, shadow);
        }
        int at = x + (head.isEmpty() ? 0 : font.getStringWidth(head));
        draw(Canvas.of(new ScreenGfx(font)), font, plate, at, y, color, shadow);
        if (!tail.isEmpty() && alpha >= 4) {
            // The stand-in ends with a reset, so the rest starts out plain just like it would have.
            Texts.draw(font, tail, at + width(font, plate), y, color, shadow);
        }
    }

    /** The finished name behind a text, or null when the text is not ours. */
    static Names.Plate<String> find(String text) {
        if (Names.failed() || text == null) {
            return null;
        }
        return RECENT.findEqual(text);
    }

    /** Width as the game would measure it. */
    static int width(TextRenderer font, Names.Plate<String> plate) {
        return font.getStringWidth(plate.before) + ScreenGfx.measureGlyphs(font, plate.glyphs)
                + font.getStringWidth(plate.after);
    }
}
