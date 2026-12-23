package dev.tabstyle.v26;

import dev.tabstyle.common.ChatKeys;
import dev.tabstyle.common.Config;
import dev.tabstyle.common.Platform;
import dev.tabstyle.common.TextMetrics;
import dev.tabstyle.core.Glyph;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.world.entity.player.ProfileKeyPair;
import net.minecraft.world.entity.player.ProfilePublicKey;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Function;

final class ModernPlatform implements Platform, TextMetrics {
    @Override
    public String username() {
        return Minecraft.getInstance().getUser().getName();
    }

    @Override
    public UUID accountId() {
        return Minecraft.getInstance().getUser().getProfileId();
    }

    @Override
    public String server() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return null;
        }
        if (mc.hasSingleplayerServer()) {
            return Config.SINGLEPLAYER;
        }
        ServerData server = mc.getCurrentServer();
        return server == null ? null : server.ip;
    }

    @Override
    public String accessToken() {
        return Minecraft.getInstance().getUser().getAccessToken();
    }

    @Override
    public ChatKeys chatKeys() throws Exception {
        Minecraft mc = Minecraft.getInstance();
        ProfileKeyPair pair = mc.submit(() -> mc.getProfileKeyPairManager().prepareKeyPair())
                .thenCompose(Function.identity()).get(20, TimeUnit.SECONDS).orElse(null);
        if (pair == null) {
            return null;
        }
        ProfilePublicKey.Data key = pair.publicKey().data();
        return new ChatKeys(pair.privateKey(), key.key().getEncoded(), key.keySignature(), key.expiresAt().toEpochMilli());
    }

    @Override
    public void players(BiConsumer<UUID, String> to) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection != null) {
            connection.getOnlinePlayers().forEach(info -> to.accept(info.getProfile().id(), info.getProfile().name()));
        }
    }

    @Override
    public void refreshChat() {
        Minecraft.getInstance().gui.hud.getChat().rescaleChat();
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
