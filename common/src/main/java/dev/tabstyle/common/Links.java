package dev.tabstyle.common;

import java.io.IOException;
import java.util.Locale;

/** Opens a web page in the system browser. The same on every Minecraft version, since it needs nothing from the game. */
public final class Links {
    public static final String SUPPORT = "https://buymeacoffee.com/tabstyle";

    private Links() {
    }

    /** False when no browser could be started, so the caller can say so. */
    public static boolean open(String url) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String[] command;
        if (os.contains("win")) {
            command = new String[]{"rundll32", "url.dll,FileProtocolHandler", url};
        } else if (os.contains("mac")) {
            command = new String[]{"open", url};
        } else {
            command = new String[]{"xdg-open", url};
        }
        try {
            Runtime.getRuntime().exec(command);
            return true;
        } catch (IOException | SecurityException e) {
            Log.warn("Could not open " + url, e);
            return false;
        }
    }
}
