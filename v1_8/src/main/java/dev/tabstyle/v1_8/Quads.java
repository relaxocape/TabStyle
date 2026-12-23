package dev.tabstyle.v1_8;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import org.lwjgl.opengl.GL11;

import java.util.Arrays;

/** Coloured rectangles in the current matrix, on screen and above heads alike. */
final class Quads {
    private Quads() {
    }

    private static float[] places = new float[5 * 64];
    private static int[] colors = new int[2 * 64];
    private static int waiting;
    private static boolean collecting;

    static void fill(float x0, float y0, float x1, float y1, int argb) {
        gradient(x0, y0, x1, y1, 0, argb, argb);
    }

    static void gradient(float x0, float y0, float x1, float y1, float z, int top, int bottom) {
        if (((top | bottom) >>> 24) == 0 || x0 >= x1 || y0 >= y1) {
            return;
        }
        if (waiting * 2 == colors.length) {
            places = Arrays.copyOf(places, places.length * 2);
            colors = Arrays.copyOf(colors, colors.length * 2);
        }
        int at = waiting * 5;
        places[at] = x0;
        places[at + 1] = y0;
        places[at + 2] = x1;
        places[at + 3] = y1;
        places[at + 4] = z;
        colors[waiting * 2] = top;
        colors[waiting * 2 + 1] = bottom;
        waiting++;
        if (!collecting) {
            flush();
        }
    }

    /**
     * From here on, rectangles are drawn together where that is possible. The background of one name can have hundreds,
     * and each one drawn on its own costs as much as a whole text. Always followed by {@link #end}.
     */
    static void begin() {
        collecting = true;
    }

    static void end() {
        collecting = false;
        flush();
    }

    /** Draws what is waiting. Has to come before texts and before changes to the matrix. */
    static void flush() {
        if (waiting == 0) {
            return;
        }
        int count = waiting;
        waiting = 0;
        GlStateManager.enableBlend();
        GlStateManager.disableTexture();
        GlStateManager.disableAlphaTest(); // faint colours would be thrown away otherwise
        GlStateManager.blendFuncSeparate(770, 771, 1, 0);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR);
        for (int i = 0; i < count; i++) {
            int at = i * 5;
            float x0 = places[at];
            float y0 = places[at + 1];
            float x1 = places[at + 2];
            float y1 = places[at + 3];
            float z = places[at + 4];
            int top = colors[i * 2];
            int bottom = colors[i * 2 + 1];
            vertex(buffer, x1, y0, z, top);
            vertex(buffer, x0, y0, z, top);
            vertex(buffer, x0, y1, z, bottom);
            vertex(buffer, x1, y1, z, bottom);
        }
        tessellator.draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableAlphaTest();
        GlStateManager.enableTexture();
    }

    private static void vertex(BufferBuilder buffer, float x, float y, float z, int argb) {
        buffer.vertex(x, y, z).color((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, (argb >>> 24) & 255).next();
    }
}
