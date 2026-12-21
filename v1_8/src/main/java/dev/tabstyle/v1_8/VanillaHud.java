package dev.tabstyle.v1_8;

import java.lang.reflect.Method;

/**
 * VanillaHUD (part of OneClient) records the tab list's text and draws it again itself, sometimes with its own font
 * and sometimes with the game's. For a name whose colours change every frame that switches back and forth, so while
 * VanillaHUD records, TabStyle draws the name straight with the game's font instead of letting it be recorded.
 */
final class VanillaHud {
    private static Method canDeferText;
    private static boolean looked;

    private VanillaHud() {
    }

    /** True while VanillaHUD records text instead of letting the game draw it. */
    static boolean recordsText() {
        if (!looked) {
            looked = true;
            try {
                canDeferText = Class.forName("org.polyfrost.vanillahud.render.HudCapture").getMethod("canDeferText");
            } catch (ReflectiveOperationException | LinkageError e) {
                canDeferText = null;
            }
        }
        if (canDeferText == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(canDeferText.invoke(null));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            canDeferText = null;
            return false;
        }
    }
}
