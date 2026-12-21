package dev.tabstyle.common;

import net.fabricmc.api.ClientModInitializer;

/**
 * The one entry point for every Minecraft version. It finds out which game it runs in and hands over to the matching
 * part of the jar. The other parts are never loaded, so they cost nothing.
 */
public final class TabStyle implements ClientModInitializer {
    public static final String ID = "tabstyle";

    private static Platform platform;
    private static Entry entry;

    public static Entry entry() {
        return entry;
    }

    public static Platform platform() {
        return platform;
    }

    public static void setPlatform(Platform value) {
        platform = value;
    }

    @Override
    public void onInitializeClient() {
        GameVersion version = GameVersion.current();
        if (version == null) {
            Log.error("This Minecraft version is not supported by TabStyle, so it stays off", null);
            return;
        }
        Config.load();
        try {
            Class<?> start = Class.forName(version.packageName + ".Start");
            entry = (Entry) start.getDeclaredConstructor().newInstance();
            entry.run();
        } catch (ReflectiveOperationException | LinkageError e) {
            Log.error("TabStyle could not start on this Minecraft version", e);
        }
    }
}
