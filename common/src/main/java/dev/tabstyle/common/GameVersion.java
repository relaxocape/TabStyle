package dev.tabstyle.common;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

import java.util.Optional;

/** The Minecraft versions this jar has code for. */
public enum GameVersion {
    /** 1.8.9 with Legacy Fabric. */
    V1_8("dev.tabstyle.v1_8"),
    /**
     * 1.8.9 with Ornithe, as used by OneClient. The same code as {@link #V1_8}, only the game's classes have other
     * names there, so the build copies that part into its own package with the names swapped.
     */
    V1_8_ORNITHE("dev.tabstyle.v1_8o"),
    /** 1.21.11, the last version with obfuscated code. */
    V1_21("dev.tabstyle.v1_21"),
    /** 26.3 and newer. */
    V26("dev.tabstyle.v26");

    public final String packageName;

    GameVersion(String packageName) {
        this.packageName = packageName;
    }

    private static GameVersion current;
    private static boolean known;

    public static GameVersion current() {
        if (!known) {
            known = true;
            current = detect();
        }
        return current;
    }

    private static GameVersion detect() {
        Optional<ModContainer> minecraft = FabricLoader.getInstance().getModContainer("minecraft");
        if (!minecraft.isPresent()) {
            return null;
        }
        GameVersion version = of(minecraft.get().getMetadata().getVersion().getFriendlyString());
        return version == V1_8 && isOrnithe() ? V1_8_ORNITHE : version;
    }

    /**
     * Ornithe calls the game class net.minecraft.client.Minecraft, Legacy Fabric calls it net.minecraft.class_1600
     * (or MinecraftClient in a development setup). Only looks the file up, so nothing gets loaded too early.
     */
    private static boolean isOrnithe() {
        ClassLoader loader = GameVersion.class.getClassLoader();
        return loader != null && loader.getResource("net/minecraft/client/Minecraft.class") != null
                && loader.getResource("net/minecraft/class_1600.class") == null;
    }

    static GameVersion of(String version) {
        if (version.equals("1.8.9") || version.startsWith("1.8.9-") || version.startsWith("1.8.9+")) {
            return V1_8;
        }
        if (version.equals("1.21.11") || version.startsWith("1.21.11-") || version.startsWith("1.21.11+")) {
            return V1_21;
        }
        int dot = version.indexOf('.');
        try {
            int major = Integer.parseInt(dot < 0 ? version : version.substring(0, dot));
            return major >= 26 ? V26 : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
