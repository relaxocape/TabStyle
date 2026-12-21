package dev.tabstyle.v1_21;

import dev.tabstyle.common.Log;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Small helpers. Minecraft 1.21.11 is obfuscated at run time, so everything of Minecraft is called directly here, never
 * looked up by name.
 */
public final class Compat {
    private static MethodHandle polyHeight;
    private static boolean polyChecked;

    private Compat() {
    }

    /** Walks through all pieces of a text together with their final style. */
    public static void visit(Component component, FormattedText.StyledContentConsumer<Object> consumer) {
        component.visit(consumer, Style.EMPTY);
    }

    /** PolyNametag, part of OneClient, can move name tags up. The design has to move along with the rest of the tag. */
    public static float nameTagHeight(float y) {
        if (!polyChecked) {
            polyChecked = true;
            try {
                polyHeight = MethodHandles.publicLookup().findStatic(
                        Class.forName("org.polyfrost.polynametag.client.NametagRenderer"), "translateY",
                        MethodType.methodType(float.class, float.class));
            } catch (ReflectiveOperationException | LinkageError e) {
                polyHeight = null; // not installed
            }
        }
        if (polyHeight == null) {
            return y;
        }
        try {
            return (float) polyHeight.invokeExact(y);
        } catch (Throwable e) {
            polyHeight = null;
            return y;
        }
    }

    /** The normal button click. Purely cosmetic, so any problem just means silence. */
    public static void clickSound() {
        try {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0f, 0.25f));
        } catch (RuntimeException e) {
            Log.debug("No click sound", e);
        }
    }
}
