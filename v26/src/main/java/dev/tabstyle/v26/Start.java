package dev.tabstyle.v26;

import com.mojang.blaze3d.platform.InputConstants;
import dev.tabstyle.common.Config;
import dev.tabstyle.common.Entry;
import dev.tabstyle.common.Log;
import dev.tabstyle.common.Online;
import dev.tabstyle.common.TabStyle;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

/** Minecraft 26.3 and newer. */
public final class Start implements Entry {
    private static boolean openRequested;

    @Override
    public void run() {
        TabStyle.setPlatform(new ModernPlatform());
        if (!FabricLoader.getInstance().isModLoaded("fabric-api")) {
            Log.error("Fabric API is missing. The tab list works, but the J key and /tabstyle need Fabric API", null);
            return;
        }
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(TabStyle.ID, "main"));
        KeyMapping open = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.tabstyle.open", InputConstants.KEY_J, category));

        // The chat closes itself right after a command ran, so the menu opens on the next tick instead.
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) ->
                dispatcher.register(ClientCommands.literal("tabstyle").executes(c -> {
                    openRequested = true;
                    return 1;
                })));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Config.refresh();
            Online.tick();
            while (open.consumeClick()) {
                openRequested = true;
            }
            if (openRequested) {
                openRequested = false;
                client.gui.setScreen(new MenuScreen(null));
            }
        });
    }

    @Override
    public Object menuScreen(Object parent) {
        return new MenuScreen((Screen) parent);
    }
}
