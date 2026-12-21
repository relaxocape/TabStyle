package dev.tabstyle.common;

import dev.tabstyle.core.NameStyle;
import dev.tabstyle.core.StyleCodec;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/** The saved settings. Lives in config/tabstyle.json. */
public final class Config {
    public static final int MAX_LOOKS = 48;
    public static final int MAX_RECENT = 8;

    public static final class Look {
        public String name = "";
        public NameStyle style = new NameStyle();
    }

    public boolean enabled = true;
    /** Keep ranks, clan tags and other text the server puts around the name. */
    public boolean keepServerText = true;
    /** Also restyle the name inside entries that are not the real player entry, such as custom tab lists. */
    public boolean findInCustomLists = true;
    /** Show the design above the own head too, which Minecraft normally leaves empty. */
    public boolean nameTag = true;
    public boolean reduceMotion = false;
    public NameStyle style = new NameStyle();
    public List<Look> looks = new ArrayList<>();
    public List<Integer> recentColors = new ArrayList<>();

    private static Config instance = new Config();

    public static Config get() {
        return instance;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("tabstyle.json");
    }

    public static void load() {
        Path file = path();
        if (!Files.exists(file)) {
            return;
        }
        try {
            Config read = StyleCodec.GSON.fromJson(new String(Files.readAllBytes(file), StandardCharsets.UTF_8), Config.class);
            if (read != null) {
                instance = read.sanitize();
            }
        } catch (IOException | RuntimeException e) {
            Log.warn("Could not read " + file + ", starting with default settings", e);
            try {
                Files.move(file, file.resolveSibling("tabstyle.broken.json"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                // The default settings still work; the old file is simply overwritten on the next save.
            }
        }
    }

    private Config sanitize() {
        style = (style == null ? new NameStyle() : style).sanitize();
        List<Look> cleanLooks = new ArrayList<>();
        if (looks != null) {
            for (Look look : looks) {
                if (look != null && look.style != null && cleanLooks.size() < MAX_LOOKS) {
                    look.name = NameStyle.clean(look.name, 24);
                    look.style.sanitize();
                    cleanLooks.add(look);
                }
            }
        }
        looks = cleanLooks;
        List<Integer> cleanColors = new ArrayList<>();
        if (recentColors != null) {
            for (Integer c : recentColors) {
                if (c != null && cleanColors.size() < MAX_RECENT) {
                    cleanColors.add(c & 0xFFFFFF);
                }
            }
        }
        recentColors = cleanColors;
        return this;
    }

    public void save() {
        Path file = path();
        Path temp = file.resolveSibling("tabstyle.json.tmp");
        try {
            Files.createDirectories(file.getParent());
            Files.write(temp, StyleCodec.GSON.toJson(this).getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            Log.error("Could not save " + file, e);
        }
    }

    public void rememberColor(int rgb) {
        recentColors.remove(Integer.valueOf(rgb));
        recentColors.add(0, rgb);
        while (recentColors.size() > MAX_RECENT) {
            recentColors.remove(recentColors.size() - 1);
        }
    }
}
