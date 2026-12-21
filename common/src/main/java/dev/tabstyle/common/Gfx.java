package dev.tabstyle.common;

import dev.tabstyle.core.Glyph;

import java.util.List;

/** The drawing operations the menu and the tab list need, on top of whatever the game version offers. */
public interface Gfx {
    TextMetrics metrics();

    void fill(int x0, int y0, int x1, int y1, int argb);

    void fillGradient(int x0, int y0, int x1, int y1, int top, int bottom);

    /** Plain text without a shadow, as the menu uses it. */
    void text(String text, int x, int y, int argb);

    /** Styled characters. Positions may be fractions of a pixel. */
    void glyphs(List<Glyph> glyphs, float x, float y, int argb, boolean shadow);

    void push();

    void translate(float x, float y);

    void scale(float x, float y);

    void pop();

    /** Limits drawing to a rectangle in GUI coordinates. Calls are not nested. */
    void scissor(int x0, int y0, int x1, int y1);

    void endScissor();

    /** Makes what follows cover everything drawn so far. Only some versions need this. */
    default void raise() {
    }

    /** Hand cursor over something clickable, where the game version can change the cursor. */
    default void pointer() {
    }

    /** Text cursor over a text field, where the game version can change the cursor. */
    default void textCursor() {
    }

    /** Draws the own player's face from the skin. Returns false when no skin is at hand. */
    default boolean ownFace(int x, int y, int size) {
        return false;
    }
}
