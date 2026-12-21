package dev.tabstyle.core;

import dev.tabstyle.core.NameStyle.Affix;
import dev.tabstyle.core.NameStyle.Anim;

import java.util.ArrayList;
import java.util.List;

/** Turns a style, a username and a point in time into coloured characters. No Minecraft code in here. */
public final class Composer {
    private static final String SMALL_CAPS = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀsᴛᴜᴠᴡxʏᴢ";

    private Composer() {
    }

    private static final class Unit {
        final String text;
        final boolean matched;
        final int color;
        final boolean affix;
        final boolean bold;

        Unit(String text, boolean matched, int color, boolean affix, boolean bold) {
            this.text = text;
            this.matched = matched;
            this.color = color;
            this.affix = affix;
            this.bold = bold;
        }
    }

    public static List<Glyph> compose(NameStyle s, String username, double time, boolean forceItalic) {
        String name = Text.isBlank(s.nickname) ? username : Text.strip(s.nickname);
        List<Unit> units = new ArrayList<>();
        addPrefix(units, s.prefix);
        for (String ch : letters(name, s.letters)) {
            units.add(new Unit(ch, true, 0, false, s.bold));
        }
        addSuffix(units, s.suffix);

        int matched = 0;
        for (Unit u : units) {
            if (u.matched) {
                matched++;
            }
        }
        List<Glyph> out = new ArrayList<>(units.size());
        int index = 0;
        for (Unit u : units) {
            int color = u.color;
            boolean obfuscated = s.obfuscated && !u.affix;
            if (u.matched) {
                color = colorAt(s, index, matched, time);
                if (s.anim == Anim.GLITCH && glitching(index, time, s.animSpeed) && !Text.isBlank(u.text)) {
                    obfuscated = true;
                }
                index++;
            }
            boolean plain = u.affix;
            out.add(new Glyph(u.text, color, u.bold, (!plain && s.italic) || forceItalic, !plain && s.underline,
                    !plain && s.strikethrough, obfuscated, plain ? NameStyle.Typeface.DEFAULT : s.typeface));
        }
        return out;
    }

    private static void addPrefix(List<Unit> units, Affix a) {
        if (!a.isEmpty()) {
            addAffix(units, a, a.bracket.open + Text.strip(a.text) + a.bracket.close + (a.space ? " " : ""));
        }
    }

    private static void addSuffix(List<Unit> units, Affix a) {
        if (!a.isEmpty()) {
            addAffix(units, a, (a.space ? " " : "") + a.bracket.open + Text.strip(a.text) + a.bracket.close);
        }
    }

    private static void addAffix(List<Unit> units, Affix a, String text) {
        for (String ch : split(text)) {
            units.add(new Unit(ch, a.matchName, a.color, true, a.bold));
        }
    }

    /** The colour of character {@code index} of {@code count}, including the colour animation. */
    public static int colorAt(NameStyle s, int index, int count, double time) {
        double f = count <= 1 ? 0 : index / (double) (count - 1);
        int color = base(s, f, count, time);
        double speed = s.animSpeed;
        switch (s.anim) {
            case BREATHE:
                color = Colors.scale(color, 0.86 + 0.14 * Math.sin(time * speed * 2.6));
                break;
            case SHIMMER: {
                double center = Colors.frac(time * speed * 0.35) * 2.0 - 0.5;
                double near = 1 - Math.abs(f - center) / 0.22;
                color = Colors.lerp(color, 0xFFFFFF, Math.max(0, near) * 0.9);
                break;
            }
            case TWINKLE: {
                double phase = time * speed * 1.6 + hash(index, 7);
                double on = hash(index, (int) Math.floor(phase) + 31);
                if (on > 0.6) {
                    color = Colors.lerp(color, 0xFFFFFF, Math.sin(Colors.frac(phase) * Math.PI) * 0.9);
                }
                break;
            }
            case GLITCH:
                if (glitching(index, time, speed)) {
                    color = hash(index, (int) (time * speed * 8) + 5) > 0.5 ? 0x39F3FF : 0xFF3D81;
                }
                break;
            default:
                break;
        }
        return color;
    }

    /** Colour at a horizontal position 0..1 across the name. Used for lines, borders and name coloured backgrounds. */
    public static int colorAcross(NameStyle s, double f, int count, double time) {
        return base(s, Colors.clamp01(f), count, time);
    }

    private static int base(NameStyle s, double f, int count, double time) {
        boolean flow = s.anim == Anim.FLOW;
        double shift = flow ? time * s.animSpeed * 0.3 : 0;
        switch (s.paint) {
            case GRADIENT:
                return flow
                        ? Colors.sampleLoop(s.colors, f * loopShare(s.colors.size()) - shift)
                        : Colors.sample(s.colors, f);
            case RAINBOW:
                return Colors.hsv(f * s.rainbowSpread * (count <= 1 ? 1 : (count - 1.0) / count) - shift,
                        s.rainbowSaturation, 1);
            default: {
                int c = s.colors.get(0);
                if (!flow) {
                    return c;
                }
                // A single colour has nothing to scroll, so it travels to a related tone and back.
                int other = Colors.luma(c) > 0.6 ? Colors.scale(c, 0.55) : Colors.lerp(c, 0xFFFFFF, 0.6);
                return Colors.sampleLoop(Text.listOf(c, other), f * 0.9 - shift);
            }
        }
    }

    /** A still gradient spans first to last stop; in a loop that is (n-1)/n of the way round. */
    private static double loopShare(int stops) {
        return (stops - 1.0) / stops;
    }

    /** Background colour at 0..1 across the background. */
    public static int backdropAt(NameStyle s, double f, int count, double time) {
        double shift = s.backdropFlow ? time * s.animSpeed * 0.2 : 0;
        switch (s.backdropPaint) {
            case GRADIENT:
                return s.backdropFlow
                        ? Colors.sampleLoop(s.backdropColors, f * loopShare(s.backdropColors.size()) - shift)
                        : Colors.sample(s.backdropColors, f);
            case RAINBOW:
                return Colors.hsv(f * 0.85 - shift, 0.7, 0.85);
            case NAME:
                return Colors.scale(colorAcross(s, f, count, time), 0.45);
            default:
                return s.backdropColors.get(0);
        }
    }

    /** Offset of a character in GUI pixels: {x, y}. */
    public static float[] motionAt(NameStyle s, int index, double time) {
        double t = time * s.animSpeed;
        double size = s.motionSize;
        switch (s.motion) {
            case WAVE:
                return new float[]{0, (float) (Math.sin(t * 5 - index * 0.65) * size)};
            case BOUNCE:
                return new float[]{0, (float) (-Math.abs(Math.sin(t * 4 - index * 0.4)) * 1.6 * size)};
            case SHAKE: {
                int step = (int) Math.floor(t * 18);
                return new float[]{(float) ((hash(index, step) - 0.5) * 1.4 * size),
                        (float) ((hash(index + 97, step) - 0.5) * 1.4 * size)};
            }
            default:
                return new float[]{0, 0};
        }
    }

    private static boolean glitching(int index, double time, double speed) {
        // Short bursts with calm gaps, so the name stays readable.
        double burst = Colors.frac(time * speed * 0.45);
        return burst < 0.3 && hash(index, (int) Math.floor(time * speed * 12)) > 0.72;
    }

    /** Repeatable noise in 0..1. */
    public static double hash(int a, int b) {
        int h = a * 0x27D4EB2D ^ b * 0x165667B1;
        h ^= h >>> 15;
        h *= 0x85EBCA6B;
        h ^= h >>> 13;
        h *= 0xC2B2AE35;
        h ^= h >>> 16;
        return (h & 0x7FFFFFFF) / (double) 0x7FFFFFFF;
    }

    static List<String> split(String text) {
        List<String> out = new ArrayList<>();
        text.codePoints().forEach(cp -> out.add(Text.of(cp)));
        return out;
    }

    static List<String> letters(String name, NameStyle.Letters mode) {
        List<String> out = new ArrayList<>();
        int[] cps = name.codePoints().toArray();
        for (int i = 0; i < cps.length; i++) {
            int cp = cps[i];
            switch (mode) {
                case UPPER:
                    cp = Character.toUpperCase(cp);
                    break;
                case LOWER:
                    cp = Character.toLowerCase(cp);
                    break;
                case SMALL_CAPS: {
                    int low = Character.toLowerCase(cp);
                    if (low >= 'a' && low <= 'z') {
                        cp = SMALL_CAPS.codePointAt(low - 'a');
                    }
                    break;
                }
                case WIDE:
                    if (cp > ' ' && cp <= '~') {
                        cp = cp - '!' + 0xFF01;
                    }
                    break;
                default:
                    break;
            }
            out.add(Text.of(cp));
            if (mode == NameStyle.Letters.SPACED && i < cps.length - 1) {
                out.add(" ");
            }
        }
        return out;
    }
}
