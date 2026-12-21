package dev.tabstyle.common;

import dev.tabstyle.core.Glyph;

import java.util.List;

/** Text widths in GUI pixels, measured with the game's own font. */
public interface TextMetrics {
    int width(String plain);

    int width(List<Glyph> glyphs);
}
