package dev.tabstyle.v1_21;

import dev.tabstyle.common.Canvas;
import dev.tabstyle.core.Glyph;
import net.minecraft.network.chat.Component;

import java.util.List;

/** A canvas that can also draw text the server sent, which keeps its own styles. */
interface ModernCanvas extends Canvas {
    void text(Layer layer, Component text, float x, float y, int argb, boolean shadow);

    @Override
    default void text(Layer layer, List<Glyph> glyphs, float x, float y, int argb, boolean shadow) {
        text(layer, Texts.toComponent(glyphs), x, y, argb, shadow);
    }
}
