package dev.tabstyle.core;

import dev.tabstyle.core.NameStyle.Anim;
import dev.tabstyle.core.NameStyle.Backdrop;
import dev.tabstyle.core.NameStyle.BackdropPaint;
import dev.tabstyle.core.NameStyle.Line;
import dev.tabstyle.core.NameStyle.Motion;
import dev.tabstyle.core.NameStyle.PaintMode;
import dev.tabstyle.core.NameStyle.Shadow;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/** The built-in looks and the "Surprise me" generator. */
public final class Presets {
    public static final class Preset {
        private final String name;
        private final NameStyle style;

        Preset(String name, NameStyle style) {
            this.name = name;
            this.style = style;
        }

        public String name() {
            return name;
        }

        public NameStyle style() {
            return style;
        }
    }

    public static final List<Preset> ALL = Text.listOf(
            preset("Classic", s -> {
            }),
            preset("Sunset", s -> gradient(s, 0xFFD36E, 0xFF7A59, 0xC2478F)),
            preset("Lagoon", s -> {
                gradient(s, 0x5EF2D6, 0x3E8BFF);
                s.anim = Anim.FLOW;
                s.animSpeed = 0.7;
            }),
            preset("Gold Bar", s -> {
                gradient(s, 0xFFF1B0, 0xF2B632, 0xFFE38A);
                s.bold = true;
                s.anim = Anim.SHIMMER;
                s.shadow = Shadow.COLORED;
                s.shadowColor = 0x6B3F05;
            }),
            preset("Neon Sign", s -> {
                s.colors.set(0, 0xFFC2F2);
                s.outline = true;
                s.outlineColor = 0x6A0F5E;
                s.backdrop = Backdrop.GLOW;
                s.backdropColors = stops(0xFF2FB9, 0x7A2E8E);
                s.backdropOpacity = 0.5;
                s.anim = Anim.BREATHE;
                s.animSpeed = 0.6;
            }),
            preset("Name Tag", s -> {
                s.colors.set(0, 0xFFFFFF);
                s.backdrop = Backdrop.ROUNDED;
                s.backdropPaint = BackdropPaint.GRADIENT;
                s.backdropColors = stops(0x2F6BFF, 0x8A3FFC);
                s.backdropOpacity = 0.95;
                s.shadow = Shadow.NONE;
            }),
            preset("Ember", s -> {
                gradient(s, 0xFFE066, 0xFF8A1F, 0xE0301E);
                s.anim = Anim.TWINKLE;
                s.sparkles = true;
                s.sparkleColor = 0xFFB04A;
            }),
            preset("Frost", s -> {
                gradient(s, 0xFFFFFF, 0xA8E4FF);
                s.line = Line.DASHED;
                s.sparkles = true;
                s.sparkleColor = 0xE4F8FF;
            }),
            preset("Arcade", s -> {
                s.paint = PaintMode.RAINBOW;
                s.rainbowSaturation = 0.6;
                s.anim = Anim.FLOW;
                s.motion = Motion.WAVE;
            }),
            preset("Glitch", s -> {
                s.colors.set(0, 0xE8F0FF);
                s.anim = Anim.GLITCH;
                s.shadow = Shadow.COLORED;
                s.shadowColor = 0x8C1746;
            }),
            preset("Matcha", s -> {
                gradient(s, 0xD8F3A0, 0x74B255);
                s.letters = NameStyle.Letters.SMALL_CAPS;
                s.backdrop = Backdrop.BOX;
                s.backdropColors = stops(0x1E3A22, 0x3F6B3A);
                s.backdropOpacity = 0.7;
            }),
            preset("Royal", s -> {
                gradient(s, 0xF6D98B, 0xD9A63A);
                s.backdrop = Backdrop.ROUNDED;
                s.backdropColors = stops(0x3B1358, 0x5A1F86);
                s.backdropOpacity = 0.9;
                s.border = true;
                s.borderMatchesName = false;
                s.borderColor = 0xC9972F;
            }),
            preset("Blueprint", s -> {
                s.colors.set(0, 0xCFE6FF);
                s.line = Line.DOTTED;
                s.backdrop = Backdrop.FADE;
                s.backdropColors = stops(0x1B5FB8, 0x123E7A);
                s.backdropOpacity = 0.9;
            }),
            preset("Stealth", s -> {
                gradient(s, 0xCDD4E0, 0x8E99AB);
                s.italic = true;
                s.shadow = Shadow.NONE;
            })
    );

    private Presets() {
    }

    private static Preset preset(String name, Consumer<NameStyle> edit) {
        NameStyle s = new NameStyle();
        edit.accept(s);
        return new Preset(name, s.sanitize());
    }

    private static void gradient(NameStyle s, Integer... colors) {
        s.paint = PaintMode.GRADIENT;
        s.colors = stops(colors);
    }

    private static List<Integer> stops(Integer... colors) {
        return new ArrayList<>(java.util.Arrays.asList(colors));
    }

    /** A random look with related hues that stay readable on the dark tab list. */
    public static NameStyle random(Random r) {
        NameStyle s = new NameStyle();
        double hue = r.nextDouble();
        double step = (0.06 + r.nextDouble() * 0.16) * (r.nextBoolean() ? 1 : -1);
        int roll = r.nextInt(10);
        if (roll < 7) {
            s.paint = PaintMode.GRADIENT;
            s.colors = new ArrayList<>();
            int n = 2 + r.nextInt(2);
            for (int i = 0; i < n; i++) {
                s.colors.add(Colors.hsv(hue + step * i, 0.35 + r.nextDouble() * 0.35, 1));
            }
        } else if (roll < 9) {
            s.colors.set(0, Colors.hsv(hue, 0.45, 1));
        } else {
            s.paint = PaintMode.RAINBOW;
            s.rainbowSaturation = 0.45 + r.nextDouble() * 0.3;
        }
        s.bold = r.nextInt(3) == 0;
        s.italic = r.nextInt(6) == 0;
        if (r.nextInt(5) == 0) {
            s.letters = NameStyle.Letters.SMALL_CAPS;
        }
        if (r.nextInt(5) < 2) {
            s.backdrop = Backdrop.values()[1 + r.nextInt(Backdrop.values().length - 1)];
            s.backdropPaint = r.nextBoolean() ? BackdropPaint.GRADIENT : BackdropPaint.SOLID;
            s.backdropColors = stops(Colors.hsv(hue + 0.5, 0.65, 0.32), Colors.hsv(hue + 0.5 + step, 0.65, 0.42));
            s.backdropOpacity = 0.6 + r.nextDouble() * 0.35;
            s.border = r.nextInt(4) == 0;
        } else if (r.nextInt(3) == 0) {
            s.line = Line.values()[1 + r.nextInt(Line.values().length - 1)];
        }
        if (r.nextBoolean()) {
            Anim[] calm = {Anim.FLOW, Anim.BREATHE, Anim.SHIMMER, Anim.TWINKLE};
            s.anim = calm[r.nextInt(calm.length)];
            s.animSpeed = 0.6 + r.nextDouble() * 0.7;
        }
        if (r.nextInt(6) == 0) {
            s.motion = Motion.WAVE;
        }
        s.sparkles = r.nextInt(6) == 0;
        return s.sanitize();
    }
}
