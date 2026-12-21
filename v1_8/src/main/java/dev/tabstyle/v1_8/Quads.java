package dev.tabstyle.v1_8;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import org.lwjgl.opengl.GL11;

/** Coloured rectangles in the current matrix, on screen and above heads alike. */
final class Quads {
    private Quads() {
    }

    static void fill(float x0, float y0, float x1, float y1, int argb) {
        gradient(x0, y0, x1, y1, argb, argb);
    }

    static void gradient(float x0, float y0, float x1, float y1, int top, int bottom) {
        if (((top | bottom) >>> 24) == 0 || x0 >= x1 || y0 >= y1) {
            return;
        }
        GlStateManager.enableBlend();
        GlStateManager.disableTexture();
        GlStateManager.disableAlphaTest(); // faint colours would be thrown away otherwise
        GlStateManager.blendFuncSeparate(770, 771, 1, 0);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR);
        vertex(buffer, x1, y0, top);
        vertex(buffer, x0, y0, top);
        vertex(buffer, x0, y1, bottom);
        vertex(buffer, x1, y1, bottom);
        tessellator.draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableAlphaTest();
        GlStateManager.enableTexture();
    }

    private static void vertex(BufferBuilder buffer, float x, float y, int argb) {
        buffer.vertex(x, y, 0).color((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, (argb >>> 24) & 255).next();
    }
}
