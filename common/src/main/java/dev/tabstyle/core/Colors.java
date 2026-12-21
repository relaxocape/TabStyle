package dev.tabstyle.core;

import java.util.List;
import java.util.Locale;

/** Small colour toolbox. Colours are plain 0xRRGGBB integers unless a method says otherwise. */
public final class Colors {
    private Colors() {
    }

    public static int lerp(int a, int b, double t) {
        t = clamp01(t);
        int r = (int) Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = (int) Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int l = (int) Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return (r << 16) | (g << 8) | l;
    }

    public static int scale(int rgb, double factor) {
        int r = (int) Math.round(Math.min(255, ((rgb >> 16) & 255) * factor));
        int g = (int) Math.round(Math.min(255, ((rgb >> 8) & 255) * factor));
        int b = (int) Math.round(Math.min(255, (rgb & 255) * factor));
        return (r << 16) | (g << 8) | b;
    }

    /** Hue, saturation and value are all 0..1. Hue wraps around. */
    public static int hsv(double h, double s, double v) {
        h = frac(h) * 6;
        s = clamp01(s);
        v = clamp01(v);
        int sector = (int) Math.floor(h) % 6;
        double f = h - Math.floor(h);
        double p = v * (1 - s);
        double q = v * (1 - f * s);
        double t = v * (1 - (1 - f) * s);
        double r;
        double g;
        double b;
        switch (sector) {
            case 0: r = v; g = t; b = p; break;
            case 1: r = q; g = v; b = p; break;
            case 2: r = p; g = v; b = t; break;
            case 3: r = p; g = q; b = v; break;
            case 4: r = t; g = p; b = v; break;
            default: r = v; g = p; b = q; break;
        }
        return ((int) Math.round(r * 255) << 16) | ((int) Math.round(g * 255) << 8) | (int) Math.round(b * 255);
    }

    public static float[] toHsv(int rgb) {
        double r = ((rgb >> 16) & 255) / 255.0;
        double g = ((rgb >> 8) & 255) / 255.0;
        double b = (rgb & 255) / 255.0;
        double max = Math.max(r, Math.max(g, b));
        double min = Math.min(r, Math.min(g, b));
        double delta = max - min;
        double h = 0;
        if (delta > 0) {
            if (max == r) {
                h = (g - b) / delta / 6;
            } else if (max == g) {
                h = ((b - r) / delta + 2) / 6;
            } else {
                h = ((r - g) / delta + 4) / 6;
            }
        }
        return new float[]{(float) frac(h), (float) (max == 0 ? 0 : delta / max), (float) max};
    }

    /** Samples evenly spaced stops at 0..1. */
    public static int sample(List<Integer> stops, double t) {
        if (stops.isEmpty()) {
            return 0xFFFFFF;
        }
        if (stops.size() == 1) {
            return stops.get(0);
        }
        double pos = clamp01(t) * (stops.size() - 1);
        int i = Math.min((int) pos, stops.size() - 2);
        return lerp(stops.get(i), stops.get(i + 1), pos - i);
    }

    /** Samples the stops as a closed loop, so the colour at 1 is the colour at 0 and scrolling has no seam. */
    public static int sampleLoop(List<Integer> stops, double t) {
        int n = stops.size();
        if (n == 0) {
            return 0xFFFFFF;
        }
        if (n == 1) {
            return stops.get(0);
        }
        double pos = frac(t) * n;
        int i = (int) pos % n;
        return lerp(stops.get(i), stops.get((i + 1) % n), pos - Math.floor(pos));
    }

    /** Accepts "#RRGGBB", "RRGGBB" and the short "RGB" form. Returns null when the text is not a colour. */
    public static Integer parseHex(String text) {
        if (text == null) {
            return null;
        }
        String s = text.trim();
        if (s.startsWith("#")) {
            s = s.substring(1);
        }
        if (!s.matches("[0-9a-fA-F]{3}|[0-9a-fA-F]{6}")) {
            return null;
        }
        if (s.length() == 3) {
            s = "" + s.charAt(0) + s.charAt(0) + s.charAt(1) + s.charAt(1) + s.charAt(2) + s.charAt(2);
        }
        return Integer.parseInt(s, 16);
    }

    public static String toHex(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    public static int argb(double alpha, int rgb) {
        return ((int) Math.round(clamp01(alpha) * 255) << 24) | (rgb & 0xFFFFFF);
    }

    /** Perceived brightness, 0..1. */
    public static double luma(int rgb) {
        return (0.299 * ((rgb >> 16) & 255) + 0.587 * ((rgb >> 8) & 255) + 0.114 * (rgb & 255)) / 255.0;
    }

    public static double clamp01(double v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }

    public static double frac(double v) {
        return v - Math.floor(v);
    }
}
