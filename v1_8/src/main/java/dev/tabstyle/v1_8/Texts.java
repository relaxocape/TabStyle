package dev.tabstyle.v1_8;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.tabstyle.common.VanillaHud;
import dev.tabstyle.core.Glyph;
import dev.tabstyle.v1_8.mixin.TextRendererAccess;
import net.minecraft.client.font.TextRenderer;

import java.util.List;

/**
 * Minecraft 1.8.9 keeps text as strings with § codes and knows only 16 colours. The design is drawn with exact colours
 * by TabStyle itself; the codes are only a fallback for other mods that read the text.
 */
final class Texts {
    private static final int[] CHAT = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
            0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
    private static final String CODES = "0123456789abcdef";
    /** The small capitals TabStyle uses. 1.8.9's font has none of them, it would fall back to its thin unicode font. */
    private static final String SMALL_CAPS = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀᴛᴜᴠᴡʏᴢ";
    private static final String SMALL_CAPS_AS = "ABCDEFGHIJKLMNOPQRTUVWYZ";
    /** A capital shrunk to the height of a lowercase letter: 5 of 7 pixels. */
    static final float SMALL_SCALE = 5f / 7f;

    private Texts() {
    }

    /** Format codes for one glyph, without colour. */
    static String formats(Glyph g) {
        StringBuilder out = new StringBuilder();
        if (g.obfuscated()) {
            out.append("§k");
        }
        if (g.bold()) {
            out.append("§l");
        }
        if (g.strikethrough()) {
            out.append("§m");
        }
        if (g.underline()) {
            out.append("§n");
        }
        if (g.italic()) {
            out.append("§o");
        }
        return out.toString();
    }

    /** The glyphs as one string. With colours, the nearest of the 16 chat colours is used. */
    static String format(List<Glyph> glyphs, boolean colors) {
        StringBuilder out = new StringBuilder();
        Glyph last = null;
        for (Glyph g : glyphs) {
            if (last == null || !g.sameLook(last)) {
                // A colour code resets bold and the like, and so does §r, so the formats are repeated each time.
                out.append(colors ? "§" + nearest(g.rgb()) : "§r").append(formats(g));
                last = g;
            }
            out.append(g.text());
        }
        return plainCaps(out.toString());
    }

    static char nearest(int rgb) {
        int best = 15;
        long bestDistance = Long.MAX_VALUE;
        for (int i = 0; i < CHAT.length; i++) {
            long dr = ((rgb >> 16) & 255) - ((CHAT[i] >> 16) & 255);
            long dg = ((rgb >> 8) & 255) - ((CHAT[i] >> 8) & 255);
            long db = (rgb & 255) - (CHAT[i] & 255);
            long d = dr * dr * 3 + dg * dg * 4 + db * db * 2;
            if (d < bestDistance) {
                bestDistance = d;
                best = i;
            }
        }
        return CODES.charAt(best);
    }

    private static boolean isSmallCap(char c) {
        return c > 127 && SMALL_CAPS.indexOf(c) >= 0;
    }

    /** Small capitals replaced by normal ones, for text that the game draws without TabStyle. */
    static String plainCaps(String text) {
        StringBuilder out = null;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (isSmallCap(c)) {
                if (out == null) {
                    out = new StringBuilder(text.substring(0, i));
                }
                out.append(SMALL_CAPS_AS.charAt(SMALL_CAPS.indexOf(c)));
            } else if (out != null) {
                out.append(c);
            }
        }
        return out == null ? text : out.toString();
    }

    /**
     * Draws text with § codes, or only measures it when {@code draw} is false. Small capitals are drawn as shrunk
     * capitals standing on the same line, since 1.8.9's font has no small capitals of its own.
     */
    static float drawText(TextRenderer font, String text, float x, float y, int color, boolean shadow, boolean draw) {
        float at = x;
        int start = 0;
        int i = 0;
        while (i <= text.length()) {
            boolean end = i == text.length();
            if (!end && !isSmallCap(text.charAt(i))) {
                i += text.charAt(i) == '§' && i + 1 < text.length() ? 2 : 1;
                continue;
            }
            if (i > start) {
                String part = text.substring(start, i);
                if (draw) {
                    draw(font, part, at, y, color, shadow);
                }
                at += font.getStringWidth(part);
            }
            if (end) {
                break;
            }
            int smallEnd = i;
            StringBuilder caps = new StringBuilder(activeCodes(text.substring(0, i)));
            while (smallEnd < text.length() && isSmallCap(text.charAt(smallEnd))) {
                caps.append(SMALL_CAPS_AS.charAt(SMALL_CAPS.indexOf(text.charAt(smallEnd))));
                smallEnd++;
            }
            String small = caps.toString();
            if (draw) {
                GlStateManager.pushMatrix();
                GlStateManager.translate(at, y + 7 * (1 - SMALL_SCALE), 0);
                GlStateManager.scale(SMALL_SCALE, SMALL_SCALE, 1);
                draw(font, small, 0, 0, color, shadow);
                GlStateManager.popMatrix();
            }
            at += font.getStringWidth(small) * SMALL_SCALE;
            // What follows keeps the colour and formats that were in effect before the small capitals.
            String codes = activeCodes(text.substring(0, i));
            text = codes + text.substring(smallEnd);
            i = codes.length();
            start = 0;
        }
        return at - x;
    }

    /**
     * Draws with the game's font. While VanillaHUD records text, the font's own steps are called directly, so the text
     * is drawn right away instead of being recorded (see VanillaHud).
     */
    static void draw(TextRenderer font, String text, float x, float y, int color, boolean shadow) {
        if (!VanillaHud.recordsText()) {
            font.draw(text, x, y, color, shadow);
            return;
        }
        TextRendererAccess direct = (TextRendererAccess) font;
        GlStateManager.enableAlphaTest();
        direct.tabstyle$resetState();
        if (shadow) {
            direct.tabstyle$drawLayer(text, x + 1, y + 1, color, true);
        }
        direct.tabstyle$drawLayer(text, x, y, color, false);
    }

    /** The visible characters only. */
    static String strip(String text) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                i++;
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** Position in the raw text of visible character number {@code visible}, or the end. */
    static int rawIndex(String text, int visible) {
        int seen = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                i++;
                continue;
            }
            if (seen == visible) {
                return i;
            }
            seen++;
        }
        return text.length();
    }

    /** The colour and format codes that are in effect at the end of the text. */
    static String activeCodes(String text) {
        String color = "";
        StringBuilder formats = new StringBuilder();
        for (int i = 0; i + 1 < text.length(); i++) {
            if (text.charAt(i) != '§') {
                continue;
            }
            char code = Character.toLowerCase(text.charAt(i + 1));
            i++;
            if (CODES.indexOf(code) >= 0) {
                color = "§" + code;
                formats.setLength(0);
            } else if (code == 'r') {
                color = "";
                formats.setLength(0);
            } else if ("klmno".indexOf(code) >= 0) {
                formats.append('§').append(code);
            }
        }
        return color + formats;
    }
}
