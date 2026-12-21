package dev.tabstyle.v1_21;

import dev.tabstyle.common.Platform;
import dev.tabstyle.common.TextMetrics;
import dev.tabstyle.core.Glyph;
import net.minecraft.client.Minecraft;

import java.util.List;

final class ModernPlatform implements Platform, TextMetrics {
    @Override
    public String username() {
        return Minecraft.getInstance().getUser().getName();
    }

    @Override
    public TextMetrics metrics() {
        return this;
    }

    @Override
    public int width(String plain) {
        return Minecraft.getInstance().font.width(plain);
    }

    @Override
    public int width(List<Glyph> glyphs) {
        return Minecraft.getInstance().font.width(Texts.toComponent(glyphs));
    }

    @Override
    public void clickSound() {
        Compat.clickSound();
    }

    @Override
    public String clipboard() {
        return Minecraft.getInstance().keyboardHandler.getClipboard();
    }

    @Override
    public void setClipboard(String text) {
        Minecraft.getInstance().keyboardHandler.setClipboard(text);
    }

    @Override
    public String language() {
        return Minecraft.getInstance().getLanguageManager().getSelected();
    }
}
