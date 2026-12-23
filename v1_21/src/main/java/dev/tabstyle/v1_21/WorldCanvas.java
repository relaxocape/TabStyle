package dev.tabstyle.v1_21;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.tabstyle.core.Colors;
import dev.tabstyle.core.Glyph;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** Draws in the world above a head. The pose already faces the camera and is scaled to text pixels. */
record WorldCanvas(OrderedSubmitNodeCollector collector, PoseStack pose, Font.DisplayMode mode, int light, boolean lettersOnly)
        implements ModernCanvas {
    private static final float STEP = 0.03f;

    @Override
    public int grain() {
        return 2;
    }

    /** Letters only is for the faint pass on top of outlines and shadows, which a background would wash out. */
    @Override
    public boolean wants(Layer layer) {
        if (lettersOnly) {
            return layer == Layer.TEXT || layer == Layer.LINE;
        }
        // Stacked see-through letters would only get muddy, so the faint pass leaves them to the main one.
        return mode != Font.DisplayMode.SEE_THROUGH || (layer != Layer.SHADOW && layer != Layer.OUTLINE && layer != Layer.SPARKLE);
    }

    @Override
    public void text(Layer layer, Component text, float x, float y, int argb, boolean shadow) {
        raise(layer);
        collector.submitText(pose, x, y, text.getVisualOrderText(), shadow, mode, light, argb, 0, 0);
        pose.popPose();
    }

    /** An outline is up to 20 copies of the letters. As one piece of geometry they cost about as much as a single text. */
    @Override
    public void copies(Layer layer, List<Glyph> glyphs, float x, float y, float[] offsets, int argb) {
        if (argb >>> 24 != 255) {
            // See-through letters mix with what is behind them, so they stay among the other texts.
            ModernCanvas.super.copies(layer, glyphs, x, y, offsets, argb);
            return;
        }
        Map<RenderType, List<TextRenderable>> parts = new HashMap<>(); // nearly always one
        Minecraft.getInstance().font.prepareText(Texts.toComponent(glyphs).getVisualOrderText(), x, y, argb, false, false, 0)
                .visit(new Font.GlyphVisitor() {
                    @Override
                    public void acceptGlyph(TextRenderable.Styled glyph) {
                        acceptEffect(glyph);
                    }

                    @Override
                    public void acceptEffect(TextRenderable part) {
                        parts.computeIfAbsent(part.renderType(mode), type -> new ArrayList<>()).add(part);
                    }
                });
        raise(layer);
        parts.forEach((type, list) -> collector.submitCustomGeometry(pose, type, (at, buffer) -> {
            Matrix4f moved = new Matrix4f();
            for (int i = 0; i < offsets.length; i += 2) {
                at.pose().translate(offsets[i], offsets[i + 1], 0, moved);
                for (TextRenderable part : list) {
                    part.render(moved, buffer, light, false);
                }
            }
        }));
        pose.popPose();
    }

    @Override
    public void fill(Layer layer, int x0, int y0, int x1, int y1, int argb) {
        raise(layer);
        // Same render type as the game's own name tag background.
        collector.submitCustomGeometry(pose, mode == Font.DisplayMode.SEE_THROUGH
                ? RenderTypes.textBackgroundSeeThrough() : RenderTypes.textBackground(), (at, buffer) -> {
            buffer.addVertex(at, x0, y0, 0).setColor(argb).setLight(light);
            buffer.addVertex(at, x0, y1, 0).setColor(argb).setLight(light);
            buffer.addVertex(at, x1, y1, 0).setColor(argb).setLight(light);
            buffer.addVertex(at, x1, y0, 0).setColor(argb).setLight(light);
        });
        pose.popPose();
    }

    @Override
    public void fillGradient(Layer layer, int x0, int y0, int x1, int y1, int top, int bottom) {
        // Nothing in the world draws gradients for text, so two pixel high bands stand in for one.
        for (int y = y0; y < y1; y += 2) {
            double t = (y - y0 + 1) / (double) (y1 - y0);
            int alpha = (int) Math.round((top >>> 24) + ((bottom >>> 24) - (top >>> 24)) * t);
            fill(layer, x0, y, x1, Math.min(y1, y + 2), (alpha << 24) | Colors.lerp(top & 0xFFFFFF, bottom & 0xFFFFFF, t));
        }
    }

    private void raise(Layer layer) {
        pose.pushPose();
        pose.translate(0f, 0f, (layer.ordinal() + 1) * STEP);
    }
}
