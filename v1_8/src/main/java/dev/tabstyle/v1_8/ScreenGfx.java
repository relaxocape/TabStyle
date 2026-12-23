package dev.tabstyle.v1_8;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.tabstyle.common.Gfx;
import dev.tabstyle.common.TabStyle;
import dev.tabstyle.common.TextMetrics;
import dev.tabstyle.core.Glyph;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.Window;
import org.lwjgl.opengl.GL11;

import java.util.List;

/** Draws on the screen: tab list and menu. */
final class ScreenGfx implements Gfx {
    private final TextRenderer font;

    ScreenGfx(TextRenderer font) {
        this.font = font;
    }

    @Override
    public TextMetrics metrics() {
        return TabStyle.platform().metrics();
    }

    @Override
    public void fill(int x0, int y0, int x1, int y1, int argb) {
        Quads.fill(x0, y0, x1, y1, argb);
    }

    @Override
    public void fillGradient(int x0, int y0, int x1, int y1, int top, int bottom) {
        Quads.gradient(x0, y0, x1, y1, 0, top, bottom);
    }

    @Override
    public void text(String text, int x, int y, int argb) {
        if ((argb >>> 24) >= 4) {
            Texts.drawText(font, text, x, y, argb, false, true);
        }
    }

    @Override
    public void glyphs(List<Glyph> glyphs, float x, float y, int argb, boolean shadow) {
        Quads.flush();
        drawGlyphs(font, glyphs, x, y, argb, shadow);
    }

    /** Each run of the same look is drawn in its exact colour, which § codes could not do. */
    static int drawGlyphs(TextRenderer font, List<Glyph> glyphs, float x, float y, int argb, boolean shadow) {
        return Math.round(glyphs(font, glyphs, x, y, argb, shadow, true));
    }

    /** The width the glyphs take when drawn. */
    static int measureGlyphs(TextRenderer font, List<Glyph> glyphs) {
        return Math.round(glyphs(font, glyphs, 0, 0, 0, false, false));
    }

    private static float glyphs(TextRenderer font, List<Glyph> glyphs, float x, float y, int argb, boolean shadow,
                                boolean draw) {
        int alpha = argb >>> 24;
        draw &= alpha >= 4; // lower alpha counts as fully opaque in 1.8.9
        float at = x;
        int i = 0;
        while (i < glyphs.size()) {
            Glyph first = glyphs.get(i);
            StringBuilder text = new StringBuilder(Texts.formats(first));
            while (i < glyphs.size() && glyphs.get(i).sameLook(first)) {
                text.append(glyphs.get(i).text());
                i++;
            }
            at += Texts.drawText(font, text.toString(), at, y, (alpha << 24) | first.rgb(), shadow, draw);
        }
        if (draw) {
            GlStateManager.color(1, 1, 1, 1);
        }
        return at - x;
    }

    @Override
    public void push() {
        GlStateManager.pushMatrix();
    }

    @Override
    public void translate(float x, float y) {
        GlStateManager.translate(x, y, 0);
    }

    @Override
    public void scale(float x, float y) {
        GlStateManager.scale(x, y, 1);
    }

    @Override
    public void pop() {
        GlStateManager.popMatrix();
    }

    @Override
    public void scissor(int x0, int y0, int x1, int y1) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int f = new Window(mc).getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x0 * f, mc.height - y1 * f, Math.max(0, (x1 - x0) * f), Math.max(0, (y1 - y0) * f));
    }

    @Override
    public void endScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    @Override
    public boolean ownFace(int x, int y, int size) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.getNetworkHandler() == null) {
            return false;
        }
        PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        if (entry == null) {
            return false;
        }
        mc.getTextureManager().bindTexture(entry.getSkinTexture());
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableBlend();
        DrawableHelper.drawTexture(x, y, 8, 8, 8, 8, size, size, 64, 64); // face
        DrawableHelper.drawTexture(x, y, 40, 8, 8, 8, size, size, 64, 64); // hat layer
        return true;
    }
}
