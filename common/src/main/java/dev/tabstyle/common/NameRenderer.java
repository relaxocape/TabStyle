package dev.tabstyle.common;

import dev.tabstyle.common.Canvas.Layer;
import dev.tabstyle.core.Colors;
import dev.tabstyle.core.Composer;
import dev.tabstyle.core.Glyph;
import dev.tabstyle.core.NameStyle;
import dev.tabstyle.core.NameStyle.Backdrop;
import dev.tabstyle.core.NameStyle.BackdropPaint;
import dev.tabstyle.core.NameStyle.Line;
import dev.tabstyle.core.NameStyle.Motion;
import dev.tabstyle.core.NameStyle.Shadow;
import dev.tabstyle.core.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntUnaryOperator;

/** Draws a composed name with all its decorations. Tab list, menu preview and name tag share this exact code. */
public final class NameRenderer {
    private static final Measured[] MEASURED = new Measured[192]; // enough for a full tab list and every tile of the menu
    private static int nextMeasured;

    private NameRenderer() {
    }

    /** Draws the name on the screen with its top left corner at x, y and returns its width. Alpha is 0..255. */
    public static int draw(Gfx g, List<Glyph> glyphs, NameStyle s, int x, int y, int alpha, double time, boolean allowShadow) {
        return draw(Canvas.of(g), g.metrics(), glyphs, s, x, y, alpha, time, allowShadow);
    }

    public static int draw(Canvas g, TextMetrics font, List<Glyph> glyphs, NameStyle s, int x, int y, int alpha, double time,
                           boolean allowShadow) {
        if (glyphs.isEmpty()) {
            return 0;
        }
        final int[] starts = positions(font, glyphs);
        int width = starts[glyphs.size()];
        double a = alpha / 255.0;
        IntUnaryOperator nameColor = px -> glyphs.get(glyphAt(starts, px)).rgb();

        if (g.wants(Layer.BACKDROP)) {
            drawBackdrop(g, s, x, y, width, a, time, nameColor);
        }

        float[][] moves = null;
        if (s.motion != Motion.NONE) {
            moves = new float[glyphs.size()][];
            for (int i = 0; i < moves.length; i++) {
                moves[i] = Composer.motionAt(s, i, time);
            }
        }
        int color = (alpha << 24) | 0xFFFFFF;
        boolean vanillaShadow = allowShadow && s.shadow == Shadow.NORMAL && !s.outline;
        if (s.shadow == Shadow.COLORED && g.wants(Layer.SHADOW)) {
            drawText(g, Layer.SHADOW, pieces(glyphs, moves, s.shadowColor), starts, moves, x + 1, y + 1, color, false);
        }
        if (s.outline && g.wants(Layer.OUTLINE)) {
            List<List<Glyph>> outline = pieces(glyphs, moves, s.outlineColor);
            float[] offsets = outlineOffsets(s.outlineSize);
            for (int i = 0; i < outline.size(); i++) {
                if (outline.get(i) != null) {
                    g.copies(Layer.OUTLINE, outline.get(i), x + (moves == null ? 0 : starts[i] + moves[i][0]),
                            y + (moves == null ? 0 : moves[i][1]), offsets, color);
                }
            }
        }
        drawText(g, Layer.TEXT, pieces(glyphs, moves, -1), starts, moves, x, y, color, vanillaShadow);
        drawLine(g, s, x, y, width, a, nameColor);
        if (s.sparkles && g.wants(Layer.SPARKLE)) {
            drawSparkles(g, s, x, y, width, a, time);
        }
        return width;
    }

    private static final float[][] OUTLINE_OFFSETS = new float[NameStyle.OutlineSize.values().length][];

    /**
     * Where the outline copies of the text go, as x, y pairs. One pixel or less needs the eight directions. Thicker
     * outlines also need the steps in between, or thin strokes like the i would show gaps, and leave out the far
     * corners so the outline stays round. That is 20 copies for the thickest, made once and kept.
     */
    private static float[] outlineOffsets(NameStyle.OutlineSize size) {
        float[] known = OUTLINE_OFFSETS[size.ordinal()];
        if (known != null) {
            return known;
        }
        int steps = (int) Math.ceil(size.pixels);
        float step = size.pixels / steps;
        List<Float> list = new ArrayList<>();
        for (int j = -steps; j <= steps; j++) {
            for (int i = -steps; i <= steps; i++) {
                if ((i == 0 && j == 0) || (steps > 1 && i * i + j * j > steps * steps + steps)) {
                    continue;
                }
                list.add(i * step);
                list.add(j * step);
            }
        }
        float[] offsets = new float[list.size()];
        for (int k = 0; k < offsets.length; k++) {
            offsets[k] = list.get(k);
        }
        OUTLINE_OFFSETS[size.ordinal()] = offsets;
        return offsets;
    }

    /** Start of every character plus the end. Colours change each frame but widths do not, so the result is kept. */
    private static int[] positions(TextMetrics font, List<Glyph> glyphs) {
        int key = 1;
        for (Glyph g : glyphs) {
            key = ((key * 31 + g.text().hashCode()) * 31 + g.typeface().ordinal()) * 31 + (g.bold() ? 1 : 0);
        }
        for (Measured m : MEASURED) {
            if (m != null && m.key == key && m.fits(font, glyphs)) {
                return m.starts;
            }
        }
        int n = glyphs.size();
        int[] starts = new int[n + 1];
        for (int i = 1; i <= n; i++) {
            // Measured as growing pieces because fallback glyphs can have half pixel widths that only round at the end.
            starts[i] = font.width(glyphs.subList(0, i));
        }
        MEASURED[nextMeasured] = new Measured(key, font, new ArrayList<>(glyphs), starts, System.currentTimeMillis());
        nextMeasured = (nextMeasured + 1) % MEASURED.length;
        return starts;
    }

    private static final class Measured {
        final int key;
        final TextMetrics font;
        final List<Glyph> glyphs;
        final int[] starts;
        final long time;

        Measured(int key, TextMetrics font, List<Glyph> glyphs, int[] starts, long time) {
            this.key = key;
            this.font = font;
            this.glyphs = glyphs;
            this.starts = starts;
            this.time = time;
        }

        boolean fits(TextMetrics font, List<Glyph> other) {
            // Measured again now and then, because a resource pack can swap the font.
            if (this.font != font || other.size() != glyphs.size() || System.currentTimeMillis() - time > 2000) {
                return false;
            }
            for (int i = 0; i < glyphs.size(); i++) {
                Glyph a = glyphs.get(i);
                Glyph b = other.get(i);
                if (a.bold() != b.bold() || a.typeface() != b.typeface() || !a.text().equals(b.text())) {
                    return false;
                }
            }
            return true;
        }
    }

    private static int glyphAt(int[] starts, int px) {
        int last = starts.length - 2;
        for (int i = 0; i < last; i++) {
            if (px < starts[i + 1]) {
                return i;
            }
        }
        return last;
    }

    /** The whole name as one piece, or one piece per character when they move apart. A tint below 0 keeps the colours. */
    private static List<List<Glyph>> pieces(List<Glyph> glyphs, float[][] moves, int tint) {
        List<Glyph> shown = glyphs;
        if (tint >= 0) {
            shown = new ArrayList<>(glyphs.size());
            for (Glyph c : glyphs) {
                shown.add(c.withColor(tint));
            }
        }
        if (moves == null) {
            return Collections.singletonList(shown);
        }
        List<List<Glyph>> out = new ArrayList<>(shown.size());
        for (Glyph glyph : shown) {
            out.add(Text.isBlank(glyph.text()) ? null : Collections.singletonList(glyph));
        }
        return out;
    }

    private static void drawText(Canvas g, Layer layer, List<List<Glyph>> pieces, int[] starts, float[][] moves, float x, float y,
                                 int color, boolean shadow) {
        if (moves == null) {
            g.text(layer, pieces.get(0), x, y, color, shadow);
            return;
        }
        for (int i = 0; i < pieces.size(); i++) {
            if (pieces.get(i) != null) {
                g.text(layer, pieces.get(i), x + starts[i] + moves[i][0], y + moves[i][1], color, shadow);
            }
        }
    }

    private static void drawBackdrop(Canvas g, NameStyle s, int x, int y, int width, double a, double time,
                                     IntUnaryOperator nameColor) {
        // One pixel around the text. Above and below that is the gap between two rows, so the neighbours stay untouched.
        int x0 = x - 1;
        int x1 = x + width + 1;
        int y0 = y - 1;
        int y1 = y + 9;
        int w = x1 - x0;
        double opacity = s.backdropOpacity * a;
        IntUnaryOperator color = px -> s.backdropPaint == BackdropPaint.NAME
                ? Colors.scale(nameColor.applyAsInt(px - 1), 0.45)
                : Composer.backdropAt(s, w <= 1 ? 0 : px / (double) (w - 1), w, time);
        boolean round = s.backdrop == Backdrop.ROUNDED;
        switch (s.backdrop) {
            case BOX:
                columns(g, Layer.BACKDROP, x0, 0, w, y0, y1, px -> Colors.argb(opacity, color.applyAsInt(px)));
                break;
            case ROUNDED: {
                IntUnaryOperator c = px -> Colors.argb(opacity, color.applyAsInt(px));
                columns(g, Layer.BACKDROP, x0, 1, w - 1, y0, y0 + 1, c);
                columns(g, Layer.BACKDROP, x0, 0, w, y0 + 1, y1 - 1, c);
                columns(g, Layer.BACKDROP, x0, 1, w - 1, y1 - 1, y1, c);
                break;
            }
            case FADE:
                columns(g, Layer.BACKDROP, x0, 0, w, y0, y1,
                        px -> Colors.argb(opacity * (1 - px / (double) w), color.applyAsInt(px)));
                break;
            case GLOW: {
                int step = 2 * g.grain();
                for (int px = 0; px < w; px += step) {
                    int end = Math.min(w, px + step);
                    // Softer towards both ends so the light has no hard edge.
                    double edge = Math.min(1, Math.min(px + 2, w - px) / 8.0);
                    int c = color.applyAsInt(px);
                    g.fillGradient(Layer.BACKDROP, x0 + px, y0, x0 + end, y1, Colors.argb(0, c), Colors.argb(opacity * edge, c));
                }
                break;
            }
            default:
                break;
        }
        if (s.border) {
            IntUnaryOperator c = px -> Colors.argb(a, s.borderMatchesName ? nameColor.applyAsInt(px - 1) : s.borderColor);
            int inset = round ? 1 : 0;
            columns(g, Layer.BORDER, x0, inset, w - inset, y0, y0 + 1, c);
            columns(g, Layer.BORDER, x0, inset, w - inset, y1 - 1, y1, c);
            g.fill(Layer.BORDER, x0, y0 + 1, x0 + 1, y1 - 1, c.applyAsInt(0));
            g.fill(Layer.BORDER, x1 - 1, y0 + 1, x1, y1 - 1, c.applyAsInt(w - 1));
        }
    }

    /** Fills columns from..to (relative to x0) and joins neighbours of the same colour into one rectangle. */
    private static void columns(Canvas g, Layer layer, int x0, int from, int to, int y0, int y1, IntUnaryOperator argb) {
        // Lines have patterns that need every pixel. Colour runs do not.
        int step = layer == Layer.LINE ? 1 : g.grain();
        int start = from;
        int color = from < to ? argb.applyAsInt(from) : 0;
        while (start < to) {
            int end = start + step;
            int next = 0;
            while (end < to && (next = argb.applyAsInt(end)) == color) {
                end += step;
            }
            if ((color >>> 24) != 0) {
                g.fill(layer, x0 + start, y0, x0 + Math.min(end, to), y1, color);
            }
            start = end;
            color = next;
        }
    }

    private static void drawLine(Canvas g, NameStyle s, int x, int y, int width, double a, IntUnaryOperator nameColor) {
        if (s.line == Line.NONE) {
            return;
        }
        int end = width - 1; // the last pixel is the gap after the final character
        IntUnaryOperator color = px -> Colors.argb(a, s.lineMatchesName ? nameColor.applyAsInt(px) : s.lineColor);
        IntUnaryOperator pattern;
        switch (s.line) {
            case DASHED:
                pattern = px -> px % 6 < 4 ? color.applyAsInt(px) : 0;
                break;
            case DOTTED:
                pattern = px -> px % 3 == 0 ? color.applyAsInt(px) : 0;
                break;
            default:
                pattern = color;
                break;
        }
        if (s.line == Line.WAVY) {
            columns(g, Layer.LINE, x, 0, end, y + 7, y + 8, px -> px % 4 < 2 ? color.applyAsInt(px) : 0);
            columns(g, Layer.LINE, x, 0, end, y + 8, y + 9, px -> px % 4 >= 2 ? color.applyAsInt(px) : 0);
            return;
        }
        columns(g, Layer.LINE, x, 0, end, y + 8, y + 9, pattern);
        if (s.line == Line.RAILS) {
            columns(g, Layer.LINE, x, 0, end, y - 1, y, pattern);
        }
    }

    private static void drawSparkles(Canvas g, NameStyle s, int x, int y, int width, double a, double time) {
        int count = Math.max(3, width / 12);
        for (int i = 0; i < count; i++) {
            double phase = time * 0.8 * s.animSpeed + Composer.hash(i, 11);
            int round = (int) Math.floor(phase);
            double life = Colors.frac(phase);
            int px = x + (int) (Composer.hash(i, round * 2) * width);
            int py = y - 1 + (int) (Composer.hash(i, round * 2 + 1) * 10);
            double glow = Math.sin(life * Math.PI) * a;
            g.fill(Layer.SPARKLE, px, py, px + 1, py + 1, Colors.argb(glow, s.sparkleColor));
            if (life > 0.3 && life < 0.7) {
                int soft = Colors.argb(glow * 0.45, s.sparkleColor);
                g.fill(Layer.SPARKLE, px - 1, py, px, py + 1, soft);
                g.fill(Layer.SPARKLE, px + 1, py, px + 2, py + 1, soft);
                g.fill(Layer.SPARKLE, px, py - 1, px + 1, py, soft);
                g.fill(Layer.SPARKLE, px, py + 1, px + 1, py + 2, soft);
            }
        }
    }
}
