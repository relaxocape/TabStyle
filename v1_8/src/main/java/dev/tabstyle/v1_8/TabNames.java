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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
            Config.refresh();
            UUID id = info.getProfile().getId();
            String name = info.getProfile().getName();
            boolean spectator = info.getGameMode() == LevelInfo.GameMode.SPECTATOR;
            Names.Plate<String> plate;
            NameStyle style;
            if (isSelf(id)) {
                plate = compose(config, original, name, config.style(), true, spectator);
            } else if ((style = Names.of(id, name)) != null) {
                plate = compose(config, original, name, style, false, spectator);
            } else {
                Names.Wearer wearer = config.findInCustomLists ? Names.inCustomList(Texts.strip(original)) : null;
                plate = wearer == null ? null : compose(config, original, wearer.name, wearer.style, false, false);
            }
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

    private static boolean isSelf(UUID id) {
        MinecraftClient mc = MinecraftClient.getInstance();
        UUID self = mc.player != null ? mc.player.getUuid() : mc.getSession().getProfile().getId();
        return self != null && self.equals(id);
    }

    /** The same for the name above a player's head. */
    static Names.Plate<String> restyleTag(String original, UUID id, String username) {
        Config config = Config.get();
        if (!config.enabled || Names.failed()) {
            return null;
        }
        try {
            Config.refresh();
            boolean mine = isSelf(id);
            NameStyle style = mine ? config.style() : Names.of(id, username);
            return style == null ? null : compose(config, original, username, style, mine, false);
        } catch (RuntimeException | LinkageError e) {
            Names.turnOff(e);
            return null;
        }
    }

    private static Names.Plate<String> compose(Config config, String original, String username, NameStyle design,
                                               boolean mine, boolean spectator) {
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

        NameStyle style = Names.effective(config, design);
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
        int width;
        Quads.begin();
        try {
            width = NameRenderer.draw(canvas, TabStyle.platform().metrics(), plate.glyphs, plate.style, styledX, y, alpha,
                    plate.time, shadow);
        } finally {
            Quads.end();
        }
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

    /** Marks lines without any name in them, which is nearly all of them. */
    private static final List<Object> NOTHING = java.util.Collections.emptyList();
    /** Chat lines cut into pieces: a String as it was, or the letters of a name. Kept, as lines are drawn every frame. */
    private static final Map<String, List<Object>> CHAT = new HashMap<>();
    private static int chatStamp = -1;
    private static int chatWidth;

    /** Draws a chat line with every known name in its design. False when there is none, so the game draws it. */
    public static boolean drawChat(TextRenderer font, String text, float x, float y, int color, int room) {
        Config config = Config.get();
        if (!config.enabled || !config.chat || text == null || text.isEmpty() || Names.failed()) {
            return false;
        }
        drawingOwn = true;
        try {
            if (chatStamp != Config.stamp() || chatWidth != room || CHAT.size() > 400) {
                CHAT.clear();
                chatStamp = Config.stamp();
                chatWidth = room;
            }
            List<Object> pieces = CHAT.get(text);
            if (pieces == null) {
                pieces = cutChat(font, text, room);
                CHAT.put(text, pieces);
            }
            if (pieces.isEmpty()) {
                return false;
            }
            Canvas canvas = Canvas.of(new ScreenGfx(font));
            float at = x;
            for (Object piece : pieces) {
                if (piece instanceof String) {
                    Texts.draw(font, (String) piece, at, y, color, true);
                } else {
                    canvas.text(Canvas.Layer.TEXT, letters(piece), at, y, (color & 0xFF000000) | 0xFFFFFF, true);
                }
                at += width(font, piece);
            }
            return true;
        } catch (RuntimeException | LinkageError e) {
            Names.turnOff(e);
            return false;
        } finally {
            drawingOwn = false;
        }
    }

    private static List<Object> cutChat(TextRenderer font, String text, int room) {
        String visible = Texts.strip(text);
        List<Names.Match> matches = Names.inChat(visible);
        if (matches.isEmpty()) {
            return NOTHING;
        }
        // The game has already broken the message into lines for the real names. A design that makes the line too long
        // is shown without its extra words, and if that is still too long the line stays as it was.
        for (boolean words : new boolean[]{true, false}) {
            List<Object> pieces = new ArrayList<>();
            int done = 0;
            int width = 0;
            for (Names.Match match : matches) {
                addPiece(pieces, text, done, match.start);
                pieces.add(Names.forChat(words ? match.wearer : match.wearer.withoutWords()));
                done = match.end();
            }
            addPiece(pieces, text, done, visible.length());
            for (Object piece : pieces) {
                width += width(font, piece);
            }
            if (width <= room) {
                return pieces;
            }
        }
        return NOTHING;
    }

    private static void addPiece(List<Object> pieces, String text, int from, int to) {
        if (from < to) {
            int start = Texts.rawIndex(text, from);
            int end = Texts.rawIndex(text, to);
            // Each piece is drawn on its own, so it starts with the colours that were in effect at that point.
            pieces.add(Texts.activeCodes(text.substring(0, start)) + text.substring(start, end));
        }
    }

    private static int width(TextRenderer font, Object piece) {
        return piece instanceof String ? font.getStringWidth((String) piece) : ScreenGfx.measureGlyphs(font, letters(piece));
    }

    @SuppressWarnings("unchecked")
    private static List<Glyph> letters(Object piece) {
        return (List<Glyph>) piece;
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
