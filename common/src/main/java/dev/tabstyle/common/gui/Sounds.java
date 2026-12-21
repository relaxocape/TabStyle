package dev.tabstyle.common.gui;

import dev.tabstyle.common.Log;
import dev.tabstyle.common.TabStyle;

final class Sounds {
    private Sounds() {
    }

    static void click() {
        try {
            TabStyle.platform().clickSound();
        } catch (RuntimeException | LinkageError e) {
            Log.debug("No click sound", e);
        }
    }
}
