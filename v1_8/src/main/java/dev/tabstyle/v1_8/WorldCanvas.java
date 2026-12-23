package dev.tabstyle.v1_8;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.tabstyle.common.Canvas;
import dev.tabstyle.core.Glyph;
import net.minecraft.client.font.TextRenderer;

import java.util.List;

/**
 * Draws above a head. The game has already turned the matrix towards the camera and scaled it to text pixels. All
 * layers would lie in the same plane, and there rounding decides which one is in front, so an outline can cover a
 * letter in some frames. Argentum makes that likely: it collects name tags and draws them together later. So each
 * layer gets its own depth:
 * the ones that belong behind the letters move a tiny bit away from the camera, the ones on top a bit towards it.
 * This is part of the matrix, so it also holds when the drawing is collected and done later.
 */
final class WorldCanvas implements Canvas {
    private final TextRenderer font;
    private final boolean faint;
    private final boolean lettersOnly;

    /** Faint is the pass that shows through walls. Letters only is for that pass on top of outlines and shadows. */
    WorldCanvas(TextRenderer font, boolean faint, boolean lettersOnly) {
        this.font = font;
        this.faint = faint;
        this.lettersOnly = lettersOnly;
    }

    @Override
    public int grain() {
        return 2;
    }

    @Override
    public boolean wants(Layer layer) {
        if (lettersOnly) {
            return layer == Layer.TEXT || layer == Layer.LINE;
        }
        return !faint || (layer != Layer.SHADOW && layer != Layer.OUTLINE && layer != Layer.SPARKLE);
    }

    @Override
    public void text(Layer layer, List<Glyph> glyphs, float x, float y, int argb, boolean shadow) {
        Quads.flush(); // before the matrix changes
        boolean moved = move(layer);
        ScreenGfx.drawGlyphs(font, glyphs, x, y, argb, shadow);
        restore(moved);
    }

    @Override
    public void fill(Layer layer, int x0, int y0, int x1, int y1, int argb) {
        Quads.gradient(x0, y0, x1, y1, depth(layer), argb, argb);
    }

    @Override
    public void fillGradient(Layer layer, int x0, int y0, int x1, int y1, int top, int bottom) {
        Quads.gradient(x0, y0, x1, y1, depth(layer), top, bottom);
    }

    /** In text pixels: 1/40 of a block each, so a step is far too small to see but plenty for the depth test. */
    private static final float STEP = 0.05f;

    /** Here the camera looks along +z, so layers before the letters move to +z and later ones to -z. */
    private static float depth(Layer layer) {
        return (Layer.TEXT.ordinal() - layer.ordinal()) * STEP;
    }

    private static boolean move(Layer layer) {
        if (layer == Layer.TEXT) {
            return false;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(0f, 0f, depth(layer));
        return true;
    }

    private static void restore(boolean moved) {
        if (moved) {
            GlStateManager.popMatrix();
        }
    }
}
