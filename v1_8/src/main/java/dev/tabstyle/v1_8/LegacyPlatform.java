package dev.tabstyle.v1_8;

import dev.tabstyle.common.Platform;
import dev.tabstyle.common.TextMetrics;
import dev.tabstyle.core.Glyph;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.util.Identifier;

import java.util.List;

final class LegacyPlatform implements Platform, TextMetrics {
    @Override
    public String username() {
        return MinecraftClient.getInstance().getSession().getUsername();
    }

    @Override
    public TextMetrics metrics() {
        return this;
    }

    @Override
    public int width(String plain) {
        return Math.round(Texts.drawText(MinecraftClient.getInstance().textRenderer, plain, 0, 0, 0, false, false));
    }

    @Override
    public int width(List<Glyph> glyphs) {
        return ScreenGfx.measureGlyphs(MinecraftClient.getInstance().textRenderer, glyphs);
    }

    @Override
    public void clickSound() {
        MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master(new Identifier("gui.button.press"), 1.0f));
    }

    @Override
    public String clipboard() {
        return Screen.getClipboard();
    }

    @Override
    public void setClipboard(String text) {
        Screen.setClipboard(text);
    }

    @Override
    public String language() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.getLanguageManager() == null || mc.getLanguageManager().getLanguage() == null
                ? "en_us" : mc.getLanguageManager().getLanguage().getCode();
    }
}
