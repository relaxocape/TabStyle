package dev.tabstyle.common.gui;

import dev.tabstyle.common.Config;
import dev.tabstyle.common.Gfx;
import dev.tabstyle.common.Names;
import dev.tabstyle.common.TextMetrics;
import dev.tabstyle.core.Colors;
import dev.tabstyle.core.Text;

import java.util.List;
import java.util.function.IntConsumer;

/** Pop-up with a saturation and brightness field, a hue bar, a hex field, the 16 Minecraft colours and recent picks. */
final class ColorPicker {
    static final int W = 204;
    static final int H = 148;
    private static final int FIELD_W = 100;
    private static final int FIELD_H = 88;
    private static final int[] CHAT = {0xFFFFFF, 0xAAAAAA, 0x555555, 0x000000, 0xFF5555, 0xAA0000, 0xFFAA00, 0xFFFF55,
            0x55FF55, 0x00AA00, 0x55FFFF, 0x00AAAA, 0x5555FF, 0x0000AA, 0xFF55FF, 0xAA00AA};

    private enum Grab { NONE, FIELD, HUE }

    private final Studio host;
    private final String title;
    private final int original;
    private final IntConsumer set;
    final TextBox hex;
    private float hue;
    private float saturation;
    private float value;
    private Grab grab = Grab.NONE;
    private boolean writing;
    private int x;
    private int y;

    ColorPicker(Studio host, String title, int color, IntConsumer set) {
        this.host = host;
        this.title = title;
        this.original = color & 0xFFFFFF;
        this.set = set;
        this.hex = new TextBox(host.font());
        hex.setMaxLength(7);
        hex.setTextColor(Draw.TEXT);
        load(original);
        hex.setResponder(text -> {
            Integer parsed = writing ? null : Colors.parseHex(text);
            if (parsed != null) {
                readHsv(parsed);
                apply();
            }
        });
    }

    private void readHsv(int rgb) {
        float[] hsv = Colors.toHsv(rgb);
        // Grey has no hue and black no saturation. Keeping the old ones stops the handles from jumping.
        if (hsv[1] > 0 && hsv[2] > 0) {
            hue = hsv[0];
        }
        if (hsv[2] > 0) {
            saturation = hsv[1];
        }
        value = hsv[2];
    }

    private void load(int rgb) {
        readHsv(rgb);
        writeHex(rgb);
    }

    private void writeHex(int rgb) {
        writing = true;
        hex.setValue(Colors.toHex(rgb));
        writing = false;
    }

    private int color() {
        return Colors.hsv(hue, saturation, value);
    }

    private void apply() {
        set.accept(color());
        host.changed();
    }

    private void choose(int rgb) {
        load(rgb);
        set.accept(rgb);
        host.changed();
    }

    void place(int x, int y) {
        this.x = x;
        this.y = y;
        hex.x = x + 139;
        hex.y = y + 42;
        hex.width = 54;
    }

    private int hueX() {
        return x + 8 + FIELD_W + 6;
    }

    private int top() {
        return y + 20;
    }

    void draw(Gfx g, int mx, int my) {
        Draw.box(g, x - 1, y - 1, W + 2, H + 2, Draw.HOVER);
        Draw.box(g, x, y, W, H, 0xFF1A2130);
        Draw.text(g, host.font(), title, x + 8, y + 7, Draw.TEXT);

        int fx = x + 8;
        int fy = top();
        Draw.box(g, fx - 1, fy - 1, FIELD_W + 2, FIELD_H + 2, 0xFF000000);
        for (int px = 0; px < FIELD_W; px += 2) {
            int bright = 0xFF000000 | Colors.hsv(hue, px / (double) (FIELD_W - 2), 1);
            g.fillGradient(fx + px, fy, fx + px + 2, fy + FIELD_H, bright, 0xFF000000);
        }
        int hx = fx + Math.round(saturation * (FIELD_W - 1));
        int hy = fy + Math.round((1 - value) * (FIELD_H - 1));
        Draw.box(g, hx - 4, hy - 4, 9, 9, 0xFF000000);
        Draw.box(g, hx - 3, hy - 3, 7, 7, 0xFFFFFFFF);
        g.fill(hx - 2, hy - 2, hx + 3, hy + 3, 0xFF000000 | color());

        int bx = hueX();
        Draw.box(g, bx - 1, fy - 1, 12, FIELD_H + 2, 0xFF000000);
        for (int i = 0; i < 6; i++) {
            int y0 = fy + i * FIELD_H / 6;
            int y1 = fy + (i + 1) * FIELD_H / 6;
            g.fillGradient(bx, y0, bx + 10, y1, 0xFF000000 | Colors.hsv(i / 6.0, 1, 1), 0xFF000000 | Colors.hsv((i + 1) / 6.0, 1, 1));
        }
        int py = fy + Math.round(hue * (FIELD_H - 1));
        Draw.box(g, bx - 3, py - 2, 16, 5, 0xFF000000);
        Draw.box(g, bx - 2, py - 1, 14, 3, 0xFFFFFFFF);

        // Before and after, side by side. Clicking "before" brings the old colour back.
        int cx = x + 134;
        Draw.box(g, cx, fy - 1, 62, 14, 0xFF000000);
        g.fill(cx + 1, fy, cx + 31, fy + 12, 0xFF000000 | original);
        g.fill(cx + 31, fy, cx + 61, fy + 12, 0xFF000000 | color());

        Draw.box(g, cx, y + 37, 62, 17, Draw.FIELD);
        Integer valid = Colors.parseHex(hex.getValue());
        Draw.frame(g, cx, y + 37, 62, 17, valid == null ? 0xFFE0525C : hex.isFocused() ? host.accent() : Draw.EDGE);
        hex.draw(g);

        for (int i = 0; i < CHAT.length; i++) {
            chip(g, cx + i % 4 * 16, y + 60 + i / 4 * 13, 14, 11, CHAT[i], mx, my);
        }
        List<Integer> recent = Config.get().recentColors;
        for (int i = 0; i < recent.size(); i++) {
            chip(g, x + 8 + i * 15, y + H - 22, 13, 13, recent.get(i), mx, my);
        }
        if (recent.isEmpty()) {
            Draw.text(g, host.font(), Draw.fit(host.font(), Draw.tr("picker.recent"), 120), x + 8, y + H - 19, 0xFF6C7990);
        }

        boolean done = overDone(mx, my);
        int fill = done ? 0xFF000000 | Colors.lerp(host.accent() & 0xFFFFFF, 0xFFFFFF, 0.25) : host.accent();
        Draw.box(g, cx, y + H - 24, 62, 17, fill);
        Draw.centered(g, host.font(), Draw.tr("picker.done"), cx, y + H - 19, 62, Draw.on(fill));
        if (done || overField(mx, my) || overHue(mx, my)) {
            g.pointer();
        } else if (overHex(mx, my)) {
            g.textCursor();
        }
    }

    private void chip(Gfx g, int cx, int cy, int w, int h, int rgb, int mx, int my) {
        boolean hover = Control.inside(mx, my, cx, cy, w, h);
        g.fill(cx, cy, cx + w, cy + h, hover ? 0xFFFFFFFF : Draw.HOVER);
        g.fill(cx + 1, cy + 1, cx + w - 1, cy + h - 1, 0xFF000000 | rgb);
        if (hover) {
            g.pointer();
        }
    }

    boolean overHex(int mx, int my) {
        return Control.inside(mx, my, x + 134, y + 37, 62, 17);
    }

    private boolean overDone(int mx, int my) {
        return Control.inside(mx, my, x + 134, y + H - 24, 62, 17);
    }

    private boolean overField(int mx, int my) {
        return Control.inside(mx, my, x + 6, top() - 2, FIELD_W + 4, FIELD_H + 4);
    }

    private boolean overHue(int mx, int my) {
        return Control.inside(mx, my, hueX() - 3, top() - 2, 16, FIELD_H + 4);
    }

    /** Returns true when the pop-up should close. */
    boolean click(int mx, int my) {
        if (!Control.inside(mx, my, x, y, W, H)) {
            return true;
        }
        if (overDone(mx, my)) {
            Sounds.click();
            return true;
        }
        if (overField(mx, my)) {
            grab = Grab.FIELD;
        } else if (overHue(mx, my)) {
            grab = Grab.HUE;
        } else if (Control.inside(mx, my, x + 134, top(), 31, 13)) {
            choose(original);
        } else {
            for (int i = 0; i < CHAT.length; i++) {
                if (Control.inside(mx, my, x + 134 + i % 4 * 16, y + 60 + i / 4 * 13, 14, 11)) {
                    Sounds.click();
                    choose(CHAT[i]);
                    return false;
                }
            }
            List<Integer> recent = Config.get().recentColors;
            for (int i = 0; i < recent.size(); i++) {
                if (Control.inside(mx, my, x + 8 + i * 15, y + H - 22, 13, 13)) {
                    Sounds.click();
                    choose(recent.get(i));
                    return false;
                }
            }
        }
        drag(mx, my);
        return false;
    }

    void drag(int mx, int my) {
        if (grab == Grab.FIELD) {
            saturation = (float) Colors.clamp01((mx - x - 8) / (double) (FIELD_W - 1));
            value = (float) (1 - Colors.clamp01((my - top()) / (double) (FIELD_H - 1)));
        } else if (grab == Grab.HUE) {
            hue = (float) Math.min(0.9999, Colors.clamp01((my - top()) / (double) (FIELD_H - 1)));
        } else {
            return;
        }
        writeHex(color());
        apply();
    }

    void release() {
        grab = Grab.NONE;
    }

    void closed() {
        Config.get().rememberColor(color());
    }
}
