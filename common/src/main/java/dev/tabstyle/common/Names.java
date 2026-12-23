package dev.tabstyle.common;

import dev.tabstyle.core.Composer;
import dev.tabstyle.core.Glyph;
import dev.tabstyle.core.NameFinder;
import dev.tabstyle.core.NameStyle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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

    /**
     * The names made lately, found again by the very text object the game draws. There is room for a full tab list
     * twice over, since a list may ask for all names first and draw them afterwards.
     */
    public static final class Recent<T> {
        private final Object[] plates = new Object[256];
        /** For versions whose text is a plain string: the newest name for each text. */
        private final Map<String, Plate<T>> byText = new HashMap<>();
        private int next;
        private boolean empty = true;

        @SuppressWarnings("unchecked")
        public void add(Plate<T> plate) {
            Plate<T> old = (Plate<T>) plates[next];
            if (old != null && old.full instanceof String) {
                byText.remove((String) old.full, old); // only if no newer one took its place
            }
            plates[next] = plate;
            next = (next + 1) % plates.length;
            empty = false;
            if (plate.full instanceof String) {
                byText.put((String) plate.full, plate);
            }
        }

        public boolean isEmpty() {
            return empty;
        }

        @SuppressWarnings("unchecked")
        public Plate<T> find(Object text) {
            // Newest first, since the same text can stand for several moments of a moving design.
            for (int age = 1; age <= plates.length; age++) {
                Plate<T> plate = (Plate<T>) plates[(next - age + plates.length) % plates.length];
                if (plate == null) {
                    return null;
                }
                if (plate.full == text) {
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
            // Every finished name has a reset in it. This runs for every text drawn, and most have none.
            if (empty || text == null || !text.contains("§r")) {
                return null;
            }
            for (Map.Entry<String, Plate<T>> e : byText.entrySet()) {
                if (text.length() > e.getKey().length() && text.contains(e.getKey())) {
                    return e.getValue();
                }
            }
            return null;
        }

        /** The newest name with an equal text. Only for versions whose text is a plain string. */
        public Plate<T> findEqual(String text) {
            return empty ? null : byText.get(text);
        }
    }

    /** A player whose name gets a design. */
    public static final class Wearer {
        public final String name;
        public final NameStyle style;

        Wearer(String name, NameStyle style) {
            this.name = name;
            this.style = style;
        }

        /** The same design on the plain name, without a different name and text around it. */
        public Wearer withoutWords() {
            return new Wearer(name, style.withWordsOf(new NameStyle()));
        }
    }

    /** Where a wearer's name stands in a text. */
    public static final class Match {
        public final int start;
        public final Wearer wearer;

        Match(int start, Wearer wearer) {
            this.start = start;
            this.wearer = wearer;
        }

        public int end() {
            return start + wearer.name.length();
        }
    }

    private static List<Wearer> wearers = Collections.emptyList();
    private static int wearersStamp = -1;

    /** Everyone with a design, the own name first, then friends, then other TabStyle players. */
    public static List<Wearer> wearers() {
        if (wearersStamp != Config.stamp()) {
            wearersStamp = Config.stamp();
            Config config = Config.get();
            List<Wearer> list = new ArrayList<>();
            list.add(new Wearer(TabStyle.platform().username(), config.style()));
            for (Config.Friend friend : config.friends) {
                list.add(new Wearer(friend.name, friend.style));
            }
            Online.addKnown(list);
            wearers = list;
        }
        return wearers;
    }

    /** The design for somebody else's name, or null. What the player set up for a friend counts more than online. */
    public static NameStyle of(UUID id, String name) {
        Config.Friend friend = Config.get().friend(name);
        return friend != null ? friend.style : Online.of(id);
    }

    /** The first own or friend's name in a text that belongs to no real player, such as a custom tab list. */
    public static Wearer inCustomList(String text) {
        for (Wearer wearer : wearers()) {
            if (NameFinder.find(text, wearer.name) >= 0) {
                return wearer;
            }
        }
        return null;
    }

    /** Every name with a design in a chat message, in reading order. */
    public static List<Match> inChat(String text) {
        List<Match> out = new ArrayList<>();
        for (Wearer wearer : wearers()) {
            for (int at = NameFinder.find(text, wearer.name); at >= 0; ) {
                boolean free = true;
                for (Match m : out) {
                    free &= m.start != at;
                }
                if (free) {
                    out.add(new Match(at, wearer));
                }
                at = NameFinder.find(text, wearer.name, at + wearer.name.length());
            }
        }
        out.sort(Comparator.comparingInt(m -> m.start));
        return out;
    }

    /** The letters of a wearer's name for a chat line. */
    public static List<Glyph> forChat(Wearer wearer) {
        return Composer.compose(wearer.style.forChat(), wearer.name, 0, false);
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
        return effective(config, config.style());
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
