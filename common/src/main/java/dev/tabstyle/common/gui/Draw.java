package dev.tabstyle.common.gui;

import dev.tabstyle.common.Gfx;
import dev.tabstyle.common.Lang;
import dev.tabstyle.common.TextMetrics;
import dev.tabstyle.core.Colors;
import dev.tabstyle.core.Text;

import java.util.ArrayList;
import java.util.List;

/** Shared look of the menu: palette, rounded boxes and flat text. */
final class Draw {
    static final int SHADE = 0x99060910;
    static final int PANEL = 0xF7161B26;
    static final int RAIL = 0xFF11151E;
    static final int CARD = 0xFF1F2634;
    static final int FIELD = 0xFF0D1119;
    static final int CONTROL = 0xFF2B3446;
    static final int HOVER = 0xFF3A465D;
    static final int EDGE = 0xFF303A4D;
    static final int TEXT = 0xFFEEF2F9;
    static final int MUTED = 0xFF9DAABF;

    private Draw() {
    }

    static String tr(String key) {
        return Lang.tr("tabstyle." + key);
    }

    static String tr(String key, Object... args) {
        return Lang.tr("tabstyle." + key, args);
    }

    static void box(Gfx g, int x, int y, int w, int h, int color) {
        if (w <= 2 || h <= 2) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        g.fill(x + 1, y, x + w - 1, y + 1, color);
        g.fill(x, y + 1, x + w, y + h - 1, color);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, color);
    }

    static void frame(Gfx g, int x, int y, int w, int h, int color) {
        g.fill(x + 1, y, x + w - 1, y + 1, color);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    static void text(Gfx g, TextMetrics font, String text, int x, int y, int color) {
        g.text(text, x, y, color);
    }

    static void centered(Gfx g, TextMetrics font, String text, int x, int y, int w, int color) {
        text(g, font, text, x + (w - font.width(text) + 1) / 2, y, color);
    }

    /** Cuts a text to a width and marks the cut with dots. */
    static String fit(TextMetrics font, String text, int width) {
        if (font.width(text) <= width) {
            return text;
        }
        int end = text.length();
        while (end > 0 && font.width(text.substring(0, end) + "...") > width) {
            end = text.offsetByCodePoints(end, -1);
        }
        return Text.stripTrailing(text.substring(0, end)) + "...";
    }

    /** Simple word wrap for plain text. */
    static List<String> wrap(TextMetrics font, String text, int width) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String next = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && font.width(next) > width) {
                lines.add(line.toString());
                line.setLength(0);
                line.append(word);
            } else {
                line.setLength(0);
                line.append(next);
            }
        }
        if (line.length() > 0) {
            lines.add(line.toString());
        }
        return lines;
    }

    /** Dark or light text, whichever reads better on the colour. */
    static int on(int background) {
        return Colors.luma(background) > 0.55 ? 0xFF12161F : 0xFFFFFFFF;
    }
}
