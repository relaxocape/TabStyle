package dev.tabstyle.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything that describes how the name looks. Plain data: it is what gets saved, shared and undone.
 * Always call {@link #sanitize()} on an instance that came from a file or a share code.
 */
public final class NameStyle {
    public static final int MAX_NAME = 32;
    public static final int MAX_AFFIX = 24;
    public static final int MAX_STOPS = 6;

    public enum PaintMode { SOLID, GRADIENT, RAINBOW }

    public enum Letters { NORMAL, UPPER, LOWER, SMALL_CAPS, WIDE, SPACED }

    public enum Typeface { DEFAULT, THIN, ENCHANTED, ILLAGER }

    public enum Shadow { NORMAL, NONE, COLORED }

    public enum Line { NONE, SOLID, DASHED, DOTTED, WAVY, RAILS }

    /** How far the outline reaches out from the letters, in font pixels. */
    public enum OutlineSize {
        THIN(0.5f), NORMAL(1f), THICK(1.5f), HEAVY(2f);

        public final float pixels;

        OutlineSize(float pixels) {
            this.pixels = pixels;
        }
    }

    public enum Bracket {
        NONE("", ""), SQUARE("[", "]"), ROUND("(", ")"), CURLY("{", "}"), ANGLE("<", ">"), GUILLEMET("«", "»"), CORNER("「", "」");

        public final String open;
        public final String close;

        Bracket(String open, String close) {
            this.open = open;
            this.close = close;
        }
    }

    public enum Backdrop { NONE, BOX, ROUNDED, GLOW, FADE }

    public enum BackdropPaint { SOLID, GRADIENT, RAINBOW, NAME }

    public enum Anim { NONE, FLOW, BREATHE, SHIMMER, TWINKLE, GLITCH }

    public enum Motion { NONE, WAVE, BOUNCE, SHAKE }

    /** Text placed before or after the name. */
    public static final class Affix {
        public String text = "";
        public Bracket bracket = Bracket.NONE;
        public boolean matchName = true;
        public int color = 0xFFD24A;
        public boolean bold;
        public boolean space = true;

        public boolean isEmpty() {
            return Text.isBlank(text);
        }

        void sanitize() {
            text = clean(text, MAX_AFFIX);
            if (bracket == null) {
                bracket = Bracket.NONE;
            }
            color &= 0xFFFFFF;
        }
    }

    // Name
    public String nickname = "";
    public Letters letters = Letters.NORMAL;
    public Affix prefix = new Affix();
    public Affix suffix = new Affix();

    // Style
    public boolean bold;
    public boolean italic;
    public boolean underline;
    public boolean strikethrough;
    public boolean obfuscated;
    public Typeface typeface = Typeface.DEFAULT;
    public Shadow shadow = Shadow.NORMAL;
    public int shadowColor = 0x3A1D6E;
    public boolean outline;
    public int outlineColor = 0x14161C;
    public OutlineSize outlineSize = OutlineSize.NORMAL;
    public Line line = Line.NONE;
    public boolean lineMatchesName = true;
    public int lineColor = 0xFFFFFF;

    // Colour
    public PaintMode paint = PaintMode.SOLID;
    public List<Integer> colors = new ArrayList<>(Text.listOf(0xFFFFFF, 0x7FD1FF));
    public double rainbowSpread = 1.0;
    public double rainbowSaturation = 0.65;

    // Background
    public Backdrop backdrop = Backdrop.NONE;
    public BackdropPaint backdropPaint = BackdropPaint.SOLID;
    public List<Integer> backdropColors = new ArrayList<>(Text.listOf(0x2B2F77, 0x7A2E8E));
    public double backdropOpacity = 0.75;
    public boolean backdropFlow;
    public boolean border;
    public boolean borderMatchesName = true;
    public int borderColor = 0xFFFFFF;

    // Effects
    public Anim anim = Anim.NONE;
    public double animSpeed = 1.0;
    public Motion motion = Motion.NONE;
    public double motionSize = 1.0;
    public boolean sparkles;
    public int sparkleColor = 0xFFF6C8;

    public NameStyle copy() {
        NameStyle c = new NameStyle();
        c.nickname = nickname;
        c.letters = letters;
        c.prefix = copy(prefix);
        c.suffix = copy(suffix);
        c.bold = bold;
        c.italic = italic;
        c.underline = underline;
        c.strikethrough = strikethrough;
        c.obfuscated = obfuscated;
        c.typeface = typeface;
        c.shadow = shadow;
        c.shadowColor = shadowColor;
        c.outline = outline;
        c.outlineColor = outlineColor;
        c.outlineSize = outlineSize;
        c.line = line;
        c.lineMatchesName = lineMatchesName;
        c.lineColor = lineColor;
        c.paint = paint;
        c.colors = new ArrayList<>(colors);
        c.rainbowSpread = rainbowSpread;
        c.rainbowSaturation = rainbowSaturation;
        c.backdrop = backdrop;
        c.backdropPaint = backdropPaint;
        c.backdropColors = new ArrayList<>(backdropColors);
        c.backdropOpacity = backdropOpacity;
        c.backdropFlow = backdropFlow;
        c.border = border;
        c.borderMatchesName = borderMatchesName;
        c.borderColor = borderColor;
        c.anim = anim;
        c.animSpeed = animSpeed;
        c.motion = motion;
        c.motionSize = motionSize;
        c.sparkles = sparkles;
        c.sparkleColor = sparkleColor;
        return c;
    }

    private static Affix copy(Affix a) {
        Affix c = new Affix();
        c.text = a.text;
        c.bracket = a.bracket;
        c.matchName = a.matchName;
        c.color = a.color;
        c.bold = a.bold;
        c.space = a.space;
        return c;
    }

    /** This style's look with the wording (nickname, prefix, suffix) of another one. */
    public NameStyle withWordsOf(NameStyle other) {
        NameStyle c = copy();
        c.nickname = other.nickname;
        c.prefix = copy(other.prefix);
        c.suffix = copy(other.suffix);
        return c;
    }

    /**
     * What a chat line can show: colours, letters and formats. Everything that needs drawing or moves is left out, so
     * that lines keep their height and stay easy to read.
     */
    public NameStyle forChat() {
        NameStyle c = copy();
        c.anim = Anim.NONE;
        c.motion = Motion.NONE;
        c.sparkles = false;
        c.backdrop = Backdrop.NONE;
        c.border = false;
        c.outline = false;
        c.shadow = Shadow.NORMAL;
        c.line = Line.NONE;
        return c;
    }

    public void takeColors(NameStyle from) {
        paint = from.paint;
        colors = new ArrayList<>(from.colors);
        rainbowSpread = from.rainbowSpread;
        rainbowSaturation = from.rainbowSaturation;
    }

    public void takeLetters(NameStyle from) {
        letters = from.letters;
        bold = from.bold;
        italic = from.italic;
        underline = from.underline;
        strikethrough = from.strikethrough;
        obfuscated = from.obfuscated;
        typeface = from.typeface;
        shadow = from.shadow;
        shadowColor = from.shadowColor;
        outline = from.outline;
        outlineColor = from.outlineColor;
        outlineSize = from.outlineSize;
        line = from.line;
        lineMatchesName = from.lineMatchesName;
        lineColor = from.lineColor;
    }

    public void takeBackground(NameStyle from) {
        backdrop = from.backdrop;
        backdropPaint = from.backdropPaint;
        backdropColors = new ArrayList<>(from.backdropColors);
        backdropOpacity = from.backdropOpacity;
        backdropFlow = from.backdropFlow;
        border = from.border;
        borderMatchesName = from.borderMatchesName;
        borderColor = from.borderColor;
    }

    public void takeEffects(NameStyle from) {
        anim = from.anim;
        animSpeed = from.animSpeed;
        motion = from.motion;
        motionSize = from.motionSize;
        sparkles = from.sparkles;
        sparkleColor = from.sparkleColor;
    }

    /** Repairs missing, out of range or hostile values so that no later code has to worry about them. */
    public NameStyle sanitize() {
        nickname = clean(nickname, MAX_NAME);
        letters = letters == null ? Letters.NORMAL : letters;
        prefix = prefix == null ? new Affix() : prefix;
        suffix = suffix == null ? new Affix() : suffix;
        prefix.sanitize();
        suffix.sanitize();
        typeface = typeface == null ? Typeface.DEFAULT : typeface;
        shadow = shadow == null ? Shadow.NORMAL : shadow;
        shadowColor &= 0xFFFFFF;
        outlineColor &= 0xFFFFFF;
        outlineSize = outlineSize == null ? OutlineSize.NORMAL : outlineSize;
        line = line == null ? Line.NONE : line;
        lineColor &= 0xFFFFFF;
        paint = paint == null ? PaintMode.SOLID : paint;
        colors = cleanStops(colors, 0xFFFFFF, 0x7FD1FF);
        rainbowSpread = range(rainbowSpread, 0.2, 3, 1);
        rainbowSaturation = range(rainbowSaturation, 0.1, 1, 0.65);
        backdrop = backdrop == null ? Backdrop.NONE : backdrop;
        backdropPaint = backdropPaint == null ? BackdropPaint.SOLID : backdropPaint;
        backdropColors = cleanStops(backdropColors, 0x2B2F77, 0x7A2E8E);
        backdropOpacity = range(backdropOpacity, 0.05, 1, 0.75);
        borderColor &= 0xFFFFFF;
        anim = anim == null ? Anim.NONE : anim;
        animSpeed = range(animSpeed, 0.1, 3, 1);
        motion = motion == null ? Motion.NONE : motion;
        motionSize = range(motionSize, 0.25, 2, 1);
        sparkleColor &= 0xFFFFFF;
        return this;
    }

    private static List<Integer> cleanStops(List<Integer> in, int first, int second) {
        List<Integer> out = new ArrayList<>();
        if (in != null) {
            for (Integer c : in) {
                if (c != null && out.size() < MAX_STOPS) {
                    out.add(c & 0xFFFFFF);
                }
            }
        }
        if (out.isEmpty()) {
            out.add(first);
        }
        if (out.size() == 1) {
            out.add(second);
        }
        return out;
    }

    private static double range(double v, double min, double max, double fallback) {
        return Double.isFinite(v) ? Math.max(min, Math.min(max, v)) : fallback;
    }

    /** Drops line breaks, control characters and the section sign, and cuts to a length in code points. */
    public static String clean(String text, int max) {
        if (text == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        int count = 0;
        for (int i = 0; i < text.length() && count < max; ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            int type = Character.getType(cp);
            if (cp == '§' || type == Character.CONTROL || type == Character.LINE_SEPARATOR
                    || type == Character.PARAGRAPH_SEPARATOR || type == Character.SURROGATE || type == Character.FORMAT) {
                continue;
            }
            out.appendCodePoint(cp);
            count++;
        }
        return out.toString();
    }

    /** True when the plain Minecraft text renderer cannot show this look on its own. */
    public boolean needsCustomDrawing() {
        return backdrop != Backdrop.NONE || border || outline || shadow != Shadow.NORMAL || line != Line.NONE
                || motion != Motion.NONE || sparkles;
    }
}
