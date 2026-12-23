package dev.tabstyle.v1_8;

import dev.tabstyle.common.Config;
import dev.tabstyle.common.Entry;
import dev.tabstyle.common.Online;
import dev.tabstyle.common.TabStyle;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import org.lwjgl.input.Keyboard;

/**
 * Minecraft 1.8.9 with Legacy Fabric. Works without Legacy Fabric API: the key, the command and the texts are hooked
 * in with a few small mixins instead.
 */
public final class Start implements Entry {
    public static final KeyBinding OPEN = new KeyBinding("key.tabstyle.open", Keyboard.KEY_J, "key.category.tabstyle.main");
    private static boolean openRequested;

    @Override
    public void run() {
        TabStyle.setPlatform(new LegacyPlatform());
    }

    @Override
    public Object menuScreen(Object parent) {
        return new MenuScreen((Screen) parent);
    }

    /** The chat closes itself right after a command, so the menu opens on the next tick instead. */
    public static void requestOpen() {
        openRequested = true;
    }

    public static void tick(MinecraftClient client) {
        Config.refresh();
        Online.tick();
        while (OPEN.wasPressed()) {
            openRequested = true;
        }
        if (openRequested && TabStyle.platform() != null) {
            openRequested = false;
            client.setScreen(new MenuScreen(null));
        }
    }
}
