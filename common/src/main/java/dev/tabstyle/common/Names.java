package dev.tabstyle.common;

import dev.tabstyle.core.Glyph;
import dev.tabstyle.core.NameStyle;

import java.util.List;

/** What the tab list and the name tag share on every version: the current look, the finished names and the off switch. */
public final class Names {
    /** A finished name: untouched server text, the styled part, untouched server text. T is the game's text type. */
    public static final class Plate<T> {
        public final T full;
        public final T before;
        public final List<Glyph> glyphs;
        public final T after;
        public final NameStyle style;
        public final double time;

        public Plate(T full, T before, List<Glyph> glyphs, T after, NameStyle style, double time) {
            this.full = full;
            this.before = before;
            this.glyphs = glyphs;
            this.after = after;
            this.style = style;
            this.time = time;
        }
    }

    /** The names made lately, found again by the very text object the game draws. */
    public static final class Recent<T> {
        private final Object[] plates = new Object[32];
        private int next;
        private boolean empty = true;

        public void add(Plate<T> plate) {
            plates[next] = plate;
            next = (next + 1) % plates.length;
            empty = false;
        }

        public boolean isEmpty() {
            return empty;
        }

        /** Newest first, since the same text can stand for several moments of a moving design. */
        @SuppressWarnings("unchecked")
        private Plate<T> at(int age) {
            return (Plate<T>) plates[(next - 1 - age + plates.length * 2) % plates.length];
        }

        public Plate<T> find(Object text) {
            for (int age = 0; age < plates.length; age++) {
                Plate<T> plate = at(age);
                if (plate != null && plate.full == text) {
                    return plate;
                }
            }
            return null;
        }

        /**
         * A name that another mod put inside a longer text, for example stats in front of it, which such mods add
         * without changing the name itself. Only for versions whose text is a plain string.
         */
        public Plate<T> findInside(String text) {
            if (empty || text == null) {
                return null;
            }
            // Only the newest name: the text the game gets stays the same from frame to frame, so older ones are
            // equal to it. This runs for every text drawn, so it stays one length check and one search.
            Plate<T> plate = at(0);
            if (plate != null && plate.full instanceof String) {
                String full = (String) plate.full;
                if (text.length() > full.length() && text.contains(full)) {
                    return plate;
                }
            }
            return null;
        }

        /** The same, also accepting an equal text that is a different object. */
        public Plate<T> findEqual(Object text) {
            Plate<T> same = find(text);
            if (same != null || text == null) {
                return same;
            }
            for (int age = 0; age < plates.length; age++) {
                Plate<T> plate = at(age);
                if (plate != null && text.equals(plate.full)) {
                    return plate;
                }
            }
            return null;
        }
    }

    private static boolean failed;

    private Names() {
    }

    public static boolean failed() {
        return failed;
    }

    /** Never take the game down over a decoration, not even when a new Minecraft version lacks something we use. */
    public static void turnOff(Throwable reason) {
        failed = true;
        Log.error("Styling the tab name failed, turning it off until the next start", reason);
    }

    /** The current style, without anything that moves when the user turned movement off. */
    public static NameStyle effective(Config config) {
        return effective(config, config.style);
    }

    public static NameStyle effective(Config config, NameStyle style) {
        if (!config.reduceMotion) {
            return style;
        }
        NameStyle still = style.copy();
        still.anim = NameStyle.Anim.NONE;
        still.motion = NameStyle.Motion.NONE;
        still.backdropFlow = false;
        still.sparkles = false;
        return still;
    }
}
