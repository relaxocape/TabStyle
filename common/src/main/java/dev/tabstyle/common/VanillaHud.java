package dev.tabstyle.common;

import java.lang.reflect.Method;

/**
 * VanillaHUD (part of OneClient) records what the tab list draws and draws it again itself. Text it cannot read is lost,
 * and on 1.8.9 a name whose colours change every frame would switch between two fonts. So while VanillaHUD records,
 * names are drawn in a way that it understands or does not see at all.
 */
public final class VanillaHud {
    private static Method canDeferText;
    private static boolean looked;

    private VanillaHud() {
    }

    /** True while VanillaHUD records text instead of letting the game draw it. */
    public static boolean recordsText() {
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

    private static Object shadowHook;
    private static Method getShadow;
    private static Method setShadow;
    private static boolean lookedForShadow;

    /**
     * Draws a text that must not have the usual shadow. VanillaHUD otherwise gives every text in the tab list one, also
     * the letters of an outline or of a coloured shadow, which then look black.
     */
    public static void withoutShadow(Runnable draw) {
        if (!lookedForShadow) {
            lookedForShadow = true;
            try {
                Class<?> hook = Class.forName("org.polyfrost.vanillahud.hook.TextShadowHook");
                getShadow = hook.getMethod("getDropShadow");
                setShadow = hook.getMethod("setDropShadow", boolean.class);
                shadowHook = hook.getField("INSTANCE").get(null);
            } catch (ReflectiveOperationException | LinkageError e) {
                shadowHook = null;
            }
        }
        Object before = shadow(getShadow);
        if (!Boolean.TRUE.equals(before)) {
            draw.run();
            return;
        }
        shadow(setShadow, false);
        try {
            draw.run();
        } finally {
            shadow(setShadow, true);
        }
    }

    private static Object shadow(Method method, Object... args) {
        if (shadowHook == null) {
            return null;
        }
        try {
            return method.invoke(shadowHook, args);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            shadowHook = null;
            return null;
        }
    }
}
