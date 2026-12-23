package dev.tabstyle.common;

import dev.tabstyle.core.Glyph;

import java.util.List;

/** Where a name is drawn. One version exists for the screen and one for the world, so both look the same. */
public interface Canvas {
    /** What lies on top of what. Only the world needs to know, because things at the same depth flicker there. */
    enum Layer { BACKDROP, BORDER, SHADOW, OUTLINE, TEXT, LINE, SPARKLE }

    /** Width of the smallest colour step in a gradient. Larger means fewer pieces to draw. */
    default int grain() {
        return 1;
    }

    /** False for layers this canvas leaves out, so that nobody prepares them for nothing. */
    default boolean wants(Layer layer) {
        return true;
    }

    void text(Layer layer, List<Glyph> glyphs, float x, float y, int argb, boolean shadow);

    /** The same text several times, moved by pairs of x and y. */
    default void copies(Layer layer, List<Glyph> glyphs, float x, float y, float[] offsets, int argb) {
        for (int i = 0; i < offsets.length; i += 2) {
            text(layer, glyphs, x + offsets[i], y + offsets[i + 1], argb, false);
        }
    }

    void fill(Layer layer, int x0, int y0, int x1, int y1, int argb);

    void fillGradient(Layer layer, int x0, int y0, int x1, int y1, int top, int bottom);

    /** A canvas on the screen. */
    static Canvas of(final Gfx g) {
        return new Canvas() {
            @Override
            public void text(Layer layer, List<Glyph> glyphs, float x, float y, int argb, boolean shadow) {
                g.glyphs(glyphs, x, y, argb, shadow);
            }

            @Override
            public void fill(Layer layer, int x0, int y0, int x1, int y1, int argb) {
                g.fill(x0, y0, x1, y1, argb);
            }

            @Override
            public void fillGradient(Layer layer, int x0, int y0, int x1, int y1, int top, int bottom) {
                g.fillGradient(x0, y0, x1, y1, top, bottom);
            }
        };
    }
}
