package dev.tabstyle.v26;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import dev.tabstyle.common.Gfx;
import dev.tabstyle.common.TabStyle;
import dev.tabstyle.common.TextMetrics;
import dev.tabstyle.common.VanillaHud;
import dev.tabstyle.core.Glyph;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.List;

/** Draws on the screen: tab list and menu. */
final class ScreenGfx implements Gfx, ModernCanvas {
    private final GuiGraphicsExtractor graphics;
    private final Font font;

    ScreenGfx(GuiGraphicsExtractor graphics, Font font) {
        this.graphics = graphics;
        this.font = font;
    }

    @Override
    public TextMetrics metrics() {
        return TabStyle.platform().metrics();
    }

    @Override
    public void fill(int x0, int y0, int x1, int y1, int argb) {
        graphics.fill(x0, y0, x1, y1, argb);
    }

    @Override
    public void fillGradient(int x0, int y0, int x1, int y1, int top, int bottom) {
        graphics.fillGradient(x0, y0, x1, y1, top, bottom);
    }

    @Override
    public void text(String text, int x, int y, int argb) {
        graphics.text(font, Component.literal(text), x, y, argb, false);
    }

    @Override
    public void glyphs(List<Glyph> glyphs, float x, float y, int argb, boolean shadow) {
        text(Layer.TEXT, Texts.toComponent(glyphs), x, y, argb, shadow);
    }

    @Override
    public void text(Layer layer, Component text, float x, float y, int argb, boolean shadow) {
        if (!shadow && VanillaHud.recordsText()) {
            VanillaHud.withoutShadow(() -> put(text, x, y, argb, false));
        } else {
            put(text, x, y, argb, shadow);
        }
    }

    private void put(Component text, float x, float y, int argb, boolean shadow) {
        int wholeX = (int) Math.floor(x);
        int wholeY = (int) Math.floor(y);
        if (wholeX == x && wholeY == y) {
            graphics.text(font, text.getVisualOrderText(), wholeX, wholeY, argb, shadow);
            return;
        }
        graphics.pose().pushMatrix();
        graphics.pose().translate(x - wholeX, y - wholeY);
        graphics.text(font, text.getVisualOrderText(), wholeX, wholeY, argb, shadow);
        graphics.pose().popMatrix();
    }

    @Override
    public void fill(Layer layer, int x0, int y0, int x1, int y1, int argb) {
        fill(x0, y0, x1, y1, argb);
    }

    @Override
    public void fillGradient(Layer layer, int x0, int y0, int x1, int y1, int top, int bottom) {
        fillGradient(x0, y0, x1, y1, top, bottom);
    }

    @Override
    public void push() {
        graphics.pose().pushMatrix();
    }

    @Override
    public void translate(float x, float y) {
        graphics.pose().translate(x, y);
    }

    @Override
    public void scale(float x, float y) {
        graphics.pose().scale(x, y);
    }

    @Override
    public void pop() {
        graphics.pose().popMatrix();
    }

    @Override
    public void scissor(int x0, int y0, int x1, int y1) {
        graphics.enableScissor(x0, y0, x1, y1);
    }

    @Override
    public void endScissor() {
        graphics.disableScissor();
    }

    @Override
    public void raise() {
        graphics.nextStratum();
    }

    @Override
    public void pointer() {
        graphics.requestCursor(CursorTypes.POINTING_HAND);
    }

    @Override
    public void textCursor() {
        graphics.requestCursor(CursorTypes.IBEAM);
    }

    @Override
    public boolean ownFace(int x, int y, int size) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return false;
        }
        PlayerInfo info = mc.player.connection.getPlayerInfo(mc.player.getUUID());
        if (info == null) {
            return false;
        }
        Identifier skin = info.getSkin().body().texturePath();
        PlayerFaceExtractor.extractRenderState(graphics, skin, x, y, size, true, false, -1);
        return true;
    }
}
