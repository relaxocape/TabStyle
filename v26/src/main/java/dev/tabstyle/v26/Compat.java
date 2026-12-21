package dev.tabstyle.v26;

import dev.tabstyle.common.Log;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.Optional;

/**
 * The few places where Minecraft 26.3 and 26.4 disagree while one jar has to serve both. Minecraft is not obfuscated
 * since 26.1, so looking methods up by name is safe.
 */
public final class Compat {
    private static MethodHandle visit;
    private static MethodHandle polyHeight;
    private static boolean polyChecked;
    private static boolean soundReady;
    private static Method soundFactory;
    private static Object[] soundArgs;

    static {
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        MethodType visitType = MethodType.methodType(Optional.class, FormattedText.StyledContentConsumer.class, Style.class);
        try {
            visit = lookup.findVirtual(Component.class, "visitUnbounded", visitType); // 26.4
        } catch (ReflectiveOperationException e) {
            try {
                visit = lookup.findVirtual(Component.class, "visit", visitType); // 26.3
            } catch (ReflectiveOperationException e2) {
                Log.error("Server text cannot be read on this Minecraft version", e2);
            }
        }
    }

    private Compat() {
    }

    /** Walks through all pieces of a text together with their final style. */
    public static void visit(Component component, FormattedText.StyledContentConsumer<Object> consumer) {
        if (visit == null) {
            throw new IllegalStateException("No way to read texts on this Minecraft version");
        }
        try {
            Optional<?> ignored = (Optional<?>) visit.invoke(component, consumer, Style.EMPTY);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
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
            if (!soundReady) {
                soundReady = true;
                findSound();
            }
            if (soundFactory != null) {
                Object sound = soundFactory.invoke(null, soundArgs);
                Minecraft.getInstance().getSoundManager().play((net.minecraft.client.resources.sounds.SoundInstance) sound);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            soundFactory = null;
            Log.debug("No click sound", e);
        }
    }

    private static void findSound() throws ReflectiveOperationException {
        Object holder = Class.forName("net.minecraft.sounds.SoundEvents").getField("UI_BUTTON_CLICK").get(null);
        Class<?> holderType = Class.forName("net.minecraft.core.Holder");
        Class<?> eventType = Class.forName("net.minecraft.sounds.SoundEvent");
        Object event = holderType.isInstance(holder) ? holderType.getMethod("value").invoke(holder) : holder;
        Object[] best = null;
        Method bestMethod = null;
        for (Method m : Class.forName("net.minecraft.client.resources.sounds.SimpleSoundInstance").getMethods()) {
            if (!m.getName().equals("forUI")) {
                continue;
            }
            Class<?>[] p = m.getParameterTypes();
            Object[] args = new Object[p.length];
            boolean ok = p.length > 0;
            for (int i = 0; i < p.length && ok; i++) {
                if (i == 0 && p[0].isAssignableFrom(eventType)) {
                    args[0] = event;
                } else if (i == 0 && holderType.isAssignableFrom(p[0]) && p[0].isInstance(holder)) {
                    args[0] = holder;
                } else if (i > 0 && p[i] == float.class) {
                    args[i] = i == 1 ? 1.0f : 0.25f; // pitch, volume
                } else {
                    ok = false;
                }
            }
            if (ok && (best == null || args.length < best.length)) {
                best = args;
                bestMethod = m;
            }
        }
        soundFactory = bestMethod;
        soundArgs = best;
    }
}
