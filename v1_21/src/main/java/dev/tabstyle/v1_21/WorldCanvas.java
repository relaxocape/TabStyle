package dev.tabstyle.v1_21;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.tabstyle.core.Colors;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.network.chat.Component;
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
