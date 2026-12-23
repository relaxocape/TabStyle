package dev.tabstyle.v1_8;

import com.mojang.authlib.GameProfile;
import dev.tabstyle.common.Config;
import dev.tabstyle.common.Platform;
import dev.tabstyle.common.TextMetrics;
import dev.tabstyle.core.Glyph;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.Session;
import net.minecraft.util.Identifier;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

final class LegacyPlatform implements Platform, TextMetrics {
    private Session accountSession;
    private UUID accountId;

    @Override
    public String username() {
        return MinecraftClient.getInstance().getSession().getUsername();
    }

    @Override
    public UUID accountId() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getSession() != accountSession) {
            accountSession = mc.getSession();
            GameProfile profile = accountSession.getProfile();
            // Without a real login there is no id. The name then stands in for it.
            accountId = profile.getId() != null ? profile.getId()
                    : UUID.nameUUIDFromBytes(accountSession.getUsername().getBytes(StandardCharsets.UTF_8));
        }
        return accountId;
    }

    @Override
    public String server() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) {
            return null;
        }
        if (mc.isIntegratedServerRunning()) {
            return Config.SINGLEPLAYER;
        }
        ServerInfo server = mc.getCurrentServerEntry();
        return server == null ? null : server.address;
    }

    @Override
    public String accessToken() {
        return MinecraftClient.getInstance().getSession().getAccessToken();
    }

    @Override
    public void players(BiConsumer<UUID, String> to) {
        ClientPlayNetworkHandler connection = MinecraftClient.getInstance().getNetworkHandler();
        if (connection != null) {
            for (PlayerListEntry info : connection.getPlayerList()) {
                to.accept(info.getProfile().getId(), info.getProfile().getName());
            }
        }
    }

    /** Nothing to do: on this version chat lines are styled anew whenever they are drawn. */
    @Override
    public void refreshChat() {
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
