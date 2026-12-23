package dev.tabstyle.common.gui;

import dev.tabstyle.common.Clock;
import dev.tabstyle.common.Config;
import dev.tabstyle.common.NameRenderer;
import dev.tabstyle.common.Gfx;
import dev.tabstyle.common.Names;
import dev.tabstyle.common.TextMetrics;
import dev.tabstyle.core.Colors;
import dev.tabstyle.core.Text;
import dev.tabstyle.core.Composer;
import dev.tabstyle.core.Glyph;
import dev.tabstyle.core.NameStyle;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/** The building blocks of the menu pages. */
final class Controls {
    private Controls() {
    }

    static final class Heading extends Control {
        private final String text;

        Heading(Studio host, String text) {
            super(host);
            this.text = text;
        }

        @Override
        int layout(int width) {
            return 13;
        }

        @Override
        void draw(Gfx g, int mx, int my) {
            Draw.text(g, host.font(), text, x, y + 3, host.accent());
            int from = x + host.font().width(text) + 5;
            if (from < x + w) {
                g.fill(from, y + 7, x + w, y + 8, Draw.EDGE);
            }
        }
    }

    /** The title bar of a part that opens and closes. Closed, it says in a few words what is set inside. */
    static final class Section extends Control {
        static final int H = 21;
        private final String title;
        private final String summary;
        private final Supplier<List<Integer>> colors;
        private final boolean open;
        private final Runnable toggle;

        /** Colours may be null. They are shown as a small bar next to the summary. */
        Section(Studio host, String title, String summary, Supplier<List<Integer>> colors, boolean open, Runnable toggle) {
            super(host);
            this.title = title;
            this.summary = summary;
            this.colors = colors;
            this.open = open;
            this.toggle = toggle;
        }

        boolean isOpen() {
            return open;
        }

        @Override
        int layout(int width) {
            return H;
        }

        @Override
        void draw(Gfx g, int mx, int my) {
            boolean hover = over(mx, my);
            Draw.box(g, x, y, w, H, open || hover ? Draw.CONTROL : Draw.CARD);
            if (open) {
                g.fill(x, y + 4, x + 2, y + H - 4, host.accent());
            }
            // A small triangle, pointing down when open.
            for (int i = 0; i < 4; i++) {
                if (open) {
                    g.fill(x + 8 + i, y + 9 + i, x + 15 - i, y + 10 + i, Draw.TEXT);
                } else {
                    g.fill(x + 9 + i, y + 7 + i, x + 10 + i, y + 14 - i, Draw.MUTED);
                }
            }
            Draw.text(g, host.font(), title, x + 21, y + 7, Draw.TEXT);
            if (!open) {
                int from = x + 21 + host.font().width(title) + 12;
                int bar = colors == null ? 0 : 40;
                String text = Draw.fit(host.font(), summary, Math.max(0, x + w - 8 - bar - from));
                int tx = x + w - 8 - bar - host.font().width(text);
                Draw.text(g, host.font(), text, tx, y + 7, Draw.MUTED);
                if (colors != null) {
                    int bx = x + w - 8 - 34;
                    List<Integer> shown = colors.get();
                    for (int px = 0; px < 34; px += 2) {
                        g.fill(bx + px, y + 6, bx + px + 2, y + H - 6, 0xFF000000 | Colors.sample(shown, px / 32.0));
                    }
                }
            }
            if (hover) {
                g.pointer();
            }
        }

        @Override
        boolean click(int mx, int my, int button) {
            Sounds.click();
            toggle.run();
            return true;
        }
    }

    static final class Note extends Control {
        private final String text;
        private List<String> lines = java.util.Collections.<String>emptyList();

        Note(Studio host, String text) {
            super(host);
            this.text = text;
        }

        @Override
        int layout(int width) {
            lines = Draw.wrap(host.font(), text, width);
            return lines.size() * 10 + 2;
        }

        @Override
        void draw(Gfx g, int mx, int my) {
            for (int i = 0; i < lines.size(); i++) {
                Draw.text(g, host.font(), lines.get(i), x, y + 1 + i * 10, Draw.MUTED);
            }
        }
    }

    static final class Toggle extends Control {
        private final String label;
        private final BooleanSupplier get;
        private final Consumer<Boolean> set;
        private final boolean reshapes;
        private double knob = -1;

        Toggle(Studio host, String label, BooleanSupplier get, Consumer<Boolean> set, boolean reshapes) {
            super(host);
            this.label = label;
            this.get = get;
            this.set = set;
            this.reshapes = reshapes;
        }

        @Override
        int layout(int width) {
            return 16;
        }

        @Override
        void draw(Gfx g, int mx, int my) {
            boolean hover = over(mx, my);
            Draw.text(g, host.font(), Draw.fit(host.font(), label, w - 32), x, y + 4, hover ? Draw.TEXT : host.labelColor());
            knob = drawSwitch(g, host, x + w - 24, y + 2, get.getAsBoolean(), hover, knob);
            if (hover) {
                g.pointer();
            }
        }

        @Override
        boolean click(int mx, int my, int button) {
            Sounds.click();
            set.accept(!get.getAsBoolean());
            host.changed();
            if (reshapes) {
                host.rebuild();
            }
            return true;
        }
    }

    /** Draws a 24 x 12 switch. Returns the new knob position so that callers can keep it for the slide. */
    static double drawSwitch(Gfx g, Studio host, int x, int y, boolean on, boolean hover, double knob) {
        double target = on ? 1 : 0;
        knob = knob < 0 ? target : knob + (target - knob) * 0.35;
        if (Math.abs(knob - target) < 0.04) {
            knob = target;
        }
        int off = hover ? Draw.HOVER : Draw.CONTROL;
        Draw.box(g, x, y, 24, 12, 0xFF000000 | Colors.lerp(off & 0xFFFFFF, host.accent() & 0xFFFFFF, knob));
        Draw.box(g, x + 2 + (int) Math.round(knob * 12), y + 2, 8, 8, 0xFFFFFFFF);
        return knob;
    }

    static final class Chips<T> extends Control {
        private final String label;
        private final List<T> options;
        private final Function<T, String> name;
        private final Predicate<T> on;
        private final Consumer<T> pick;
        private int[][] cells = new int[0][];

        /** One choice out of several. */
        Chips(Studio host, String label, List<T> options, Function<T, String> name, Supplier<T> get, Consumer<T> set) {
            this(host, label, options, name, v -> v.equals(get.get()), set);
        }

        /** Any number of choices, each switched on and off by itself. */
        Chips(Studio host, String label, List<T> options, Function<T, String> name, Predicate<T> on, Consumer<T> pick) {
            super(host);
            this.label = label;
            this.options = options;
            this.name = name;
            this.on = on;
            this.pick = pick;
        }

        @Override
        int layout(int width) {
            w = width;
            boolean beside = width >= 280;
            int left = beside ? labelWidth() : 0;
            int top = beside ? 0 : 12;
            cells = new int[options.size()][];
            int cx = left;
            int cy = top;
            for (int i = 0; i < cells.length; i++) {
                int cw = host.font().width(name.apply(options.get(i))) + 11;
                if (cx > left && cx + cw > width) {
                    cx = left;
                    cy += 16;
                }
                cells[i] = new int[]{cx, cy, cw};
                cx += cw + 3;
            }
            return cy + 16;
        }

        @Override
        void draw(Gfx g, int mx, int my) {
            Draw.text(g, host.font(), label, x, y + (w >= 280 ? 3 : 2), host.labelColor());
            for (int i = 0; i < cells.length; i++) {
                int[] c = cells[i];
                boolean on = this.on.test(options.get(i));
                boolean hover = inside(mx, my, x + c[0], y + c[1], c[2], 14);
                int fill = on ? host.accent() : hover ? Draw.HOVER : Draw.CONTROL;
                Draw.box(g, x + c[0], y + c[1], c[2], 14, fill);
                Draw.centered(g, host.font(), name.apply(options.get(i)), x + c[0], y + c[1] + 3, c[2], on ? Draw.on(fill) : Draw.TEXT);
                if (hover) {
                    g.pointer();
                }
            }
        }

        @Override
        boolean click(int mx, int my, int button) {
            for (int i = 0; i < cells.length; i++) {
                int[] c = cells[i];
                if (inside(mx, my, x + c[0], y + c[1], c[2], 14)) {
                    Sounds.click();
                    pick.accept(options.get(i));
                    host.changed();
                    host.rebuild();
                    return true;
                }
            }
            return false;
        }
    }

    static final class Slider extends Control {
        private final String label;
        private final double min;
        private final double max;
        private final double normal;
        private final DoubleSupplier get;
        private final DoubleConsumer set;
        private final DoubleFunction<String> format;
        private boolean dragging;

        Slider(Studio host, String label, double min, double max, double normal, DoubleSupplier get, DoubleConsumer set,
               DoubleFunction<String> format) {
            super(host);
            this.label = label;
            this.min = min;
            this.max = max;
            this.normal = normal;
            this.get = get;
            this.set = set;
            this.format = format;
            this.tip = Draw.tr("tip.slider");
        }

        private int trackX() {
            return x + labelWidth();
        }

        private int trackW() {
            return w - labelWidth() - 38;
        }

        @Override
        int layout(int width) {
            return 16;
        }

        @Override
        void draw(Gfx g, int mx, int my) {
            boolean hover = dragging || inside(mx, my, trackX() - 4, y, trackW() + 8, h);
            Draw.text(g, host.font(), Draw.fit(host.font(), label, labelWidth() - 5), x, y + 4, host.labelColor());
            int tx = trackX();
            int tw = trackW();
            int at = (int) Math.round(Colors.clamp01((get.getAsDouble() - min) / (max - min)) * (tw - 6));
            Draw.box(g, tx, y + 6, tw, 4, Draw.CONTROL);
            Draw.box(g, tx, y + 6, at + 3, 4, host.accent());
            Draw.box(g, tx + at, y + 3, 6, 10, hover ? 0xFFFFFFFF : 0xFFDDE4F0);
            String value = format.apply(get.getAsDouble());
            Draw.text(g, host.font(), value, x + w - host.font().width(value), y + 4, Draw.TEXT);
            if (hover) {
                g.pointer();
            }
        }

        @Override
        boolean click(int mx, int my, int button) {
            if (button == 1) {
                set.accept(normal);
                host.changed();
                return true;
            }
            if (mx < trackX() - 4) {
                return false;
            }
            dragging = true;
            drag(mx, my);
            return true;
        }

        @Override
        void drag(int mx, int my) {
            if (dragging) {
                double t = Colors.clamp01((mx - trackX() - 3) / (double) (trackW() - 6));
                set.accept(Math.round((min + (max - min) * t) * 100) / 100.0);
                host.changed();
            }
        }

        @Override
        void release() {
            dragging = false;
        }
    }

    static final class Swatch extends Control {
        private final String label;
        private final IntSupplier get;
        private final IntConsumer set;

        Swatch(Studio host, String label, IntSupplier get, IntConsumer set) {
            super(host);
            this.label = label;
            this.get = get;
            this.set = set;
            this.tip = Draw.tr("tip.swatch");
        }

        @Override
        int layout(int width) {
            return 17;
        }

        @Override
        void draw(Gfx g, int mx, int my) {
            boolean hover = over(mx, my);
            Draw.text(g, host.font(), Draw.fit(host.font(), label, labelWidth() - 5), x, y + 4, hover ? Draw.TEXT : host.labelColor());
            int color = 0xFF000000 | get.getAsInt();
            int sx = x + labelWidth();
            Draw.box(g, sx - 1, y + 1, 30, 14, hover ? 0xFFFFFFFF : Draw.HOVER);
            Draw.box(g, sx, y + 2, 28, 12, color);
            Draw.text(g, host.font(), Colors.toHex(color), sx + 35, y + 4, Draw.MUTED);
            if (hover) {
                g.pointer();
            }
        }

        @Override
        boolean click(int mx, int my, int button) {
            Sounds.click();
            host.openPicker(label, get.getAsInt(), set);
            return true;
        }
    }

    /** Gradient bar with one swatch per colour, plus add, remove and flip. */
    static final class Stops extends Control {
        private final Supplier<List<Integer>> colors;

        Stops(Studio host, Supplier<List<Integer>> colors) {
            super(host);
            this.colors = colors;
            this.tip = Draw.tr("tip.stops");
        }

        @Override
        int layout(int width) {
            return 36;
        }

        private int stopX(int i) {
            return x + i * 25;
        }

        private int toolX(int i) {
            return x + w - 57 + i * 19;
        }

        @Override
        void draw(Gfx g, int mx, int my) {
            List<Integer> stops = colors.get();
            Draw.box(g, x, y + 1, w, 12, Draw.EDGE);
            int inner = w - 2;
            for (int px = 0; px < inner; px += 2) {
                int c = 0xFF000000 | Colors.sample(stops, px / (double) (inner - 1));
                g.fill(x + 1 + px, y + 2, x + 1 + Math.min(inner, px + 2), y + 12, c);
            }
            for (int i = 0; i < stops.size(); i++) {
                boolean hover = inside(mx, my, stopX(i), y + 17, 22, 16);
                Draw.box(g, stopX(i), y + 17, 22, 16, hover ? 0xFFFFFFFF : Draw.HOVER);
                Draw.box(g, stopX(i) + 1, y + 18, 20, 14, 0xFF000000 | stops.get(i));
                if (hover) {
                    g.pointer();
                }
            }
            String[] tools = {"+", "-", "⇄"};
            for (int i = 0; i < 3; i++) {
                boolean usable = usable(i);
                boolean hover = usable && inside(mx, my, toolX(i), y + 17, 17, 16);
                Draw.box(g, toolX(i), y + 17, 17, 16, hover ? Draw.HOVER : Draw.CONTROL);
                Draw.centered(g, host.font(), tools[i], toolX(i), y + 21, 17, usable ? Draw.TEXT : 0xFF5B677B);
                if (hover) {
                    g.pointer();
                }
            }
        }

        private boolean usable(int tool) {
            int n = colors.get().size();
            return tool == 0 ? n < NameStyle.MAX_STOPS : tool != 1 || n > 2;
        }

        @Override
        boolean click(int mx, int my, int button) {
            List<Integer> stops = colors.get();
            for (int i = 0; i < stops.size(); i++) {
                if (inside(mx, my, stopX(i), y + 17, 22, 16)) {
                    int index = i;
                    Sounds.click();
                    host.openPicker(Draw.tr("color.stop", i + 1), stops.get(i), c -> {
                        if (index < colors.get().size()) {
                            colors.get().set(index, c);
                        }
                    });
                    return true;
                }
            }
            for (int i = 0; i < 3; i++) {
                if (usable(i) && inside(mx, my, toolX(i), y + 17, 17, 16)) {
                    Sounds.click();
                    if (i == 0) {
                        float[] hsv = Colors.toHsv(stops.get(stops.size() - 1));
                        stops.add(Colors.hsv(hsv[0] + 0.1, Math.max(0.35, hsv[1]), Math.max(0.7, hsv[2])));
                    } else if (i == 1) {
                        stops.remove(stops.size() - 1);
                    } else {
                        java.util.Collections.reverse(stops);
                    }
                    host.changed();
                    return true;
                }
            }
            return false;
        }
    }

    /** Square buttons like in a text editor. Each letter already shows what it does. */
    static final class FormatBar extends Control {
        private static final class Item {
            final String letter;
            final String tip;
            final UnaryOperator<Glyph> look;
            final BooleanSupplier get;
            final Consumer<Boolean> set;

            Item(String letter, String tip, UnaryOperator<Glyph> look, BooleanSupplier get, Consumer<Boolean> set) {
                this.letter = letter;
                this.tip = tip;
                this.look = look;
                this.get = get;
                this.set = set;
            }
        }

        private static Glyph plain(String letter, boolean bold, boolean italic, boolean underline, boolean strike, boolean magic) {
            return new Glyph(letter, 0xFFFFFF, bold, italic, underline, strike, magic, NameStyle.Typeface.DEFAULT);
        }

        private final List<Item> items = new ArrayList<>();

        FormatBar(Studio host) {
            super(host);
            items.add(new Item(Draw.tr("format.bold.letter"), Draw.tr("format.bold"), l -> plain(l.text(), true, false, false, false, false),
                    () -> host.style().bold, v -> host.style().bold = v));
            items.add(new Item(Draw.tr("format.italic.letter"), Draw.tr("format.italic"), l -> plain(l.text(), false, true, false, false, false),
                    () -> host.style().italic, v -> host.style().italic = v));
            items.add(new Item(Draw.tr("format.underline.letter"), Draw.tr("format.underline"), l -> plain(l.text(), false, false, true, false, false),
                    () -> host.style().underline, v -> host.style().underline = v));
            items.add(new Item(Draw.tr("format.strike.letter"), Draw.tr("format.strike"), l -> plain(l.text(), false, false, false, true, false),
                    () -> host.style().strikethrough, v -> host.style().strikethrough = v));
            items.add(new Item("?", Draw.tr("format.magic"), l -> plain(l.text(), false, false, false, false, true),
                    () -> host.style().obfuscated, v -> host.style().obfuscated = v));
        }

        @Override
        int layout(int width) {
            return 24;
        }

        @Override
        void draw(Gfx g, int mx, int my) {
            tip = null;
            for (int i = 0; i < items.size(); i++) {
                Item item = items.get(i);
                int bx = x + i * 29;
                boolean on = item.get.getAsBoolean();
                boolean hover = inside(mx, my, bx, y + 1, 26, 20);
                int fill = on ? host.accent() : hover ? Draw.HOVER : Draw.CONTROL;
                Draw.box(g, bx, y + 1, 26, 20, fill);
                List<Glyph> letter = java.util.Collections.singletonList(
                        item.look.apply(plain(item.letter, false, false, false, false, false)));
                g.glyphs(letter, bx + (27 - host.font().width(letter)) / 2, y + 7, on ? Draw.on(fill) : Draw.TEXT, false);
                if (hover) {
                    tip = item.tip;
                    g.pointer();
                }
            }
        }

        @Override
        boolean click(int mx, int my, int button) {
            for (int i = 0; i < items.size(); i++) {
                if (inside(mx, my, x + i * 29, y + 1, 26, 20)) {
                    Sounds.click();
                    items.get(i).set.accept(!items.get(i).get.getAsBoolean());
                    host.changed();
                    return true;
                }
            }
            return false;
        }
    }

    static final class TextField extends Control {
        private final String label;
        final TextBox box;

        TextField(Studio host, String label, String value, String hint, int maxLength, Consumer<String> set) {
            super(host);
            this.label = label;
            this.box = new TextBox(host.font());
            box.setMaxLength(maxLength);
            box.setTextColor(Draw.TEXT);
            box.setHint(hint, 0xFF6C7990);
            box.setValue(value);
            box.setResponder(text -> {
                set.accept(text);
                host.changed();
            });
        }

        @Override
        int layout(int width) {
            return 20;
        }

        private int fieldX() {
            return x + labelWidth();
        }

        boolean overField(int mx, int my) {
            return inside(mx, my, fieldX(), y + 1, w - labelWidth(), 17);
        }

        @Override
        void draw(Gfx g, int mx, int my) {
            boolean hover = overField(mx, my);
            Draw.text(g, host.font(), Draw.fit(host.font(), label, labelWidth() - 5), x, y + 5, host.labelColor());
            int fw = w - labelWidth();
            Draw.box(g, fieldX(), y + 1, fw, 17, Draw.FIELD);
            Draw.frame(g, fieldX(), y + 1, fw, 17, box.isFocused() ? host.accent() : hover ? Draw.HOVER : Draw.EDGE);
            place();
            box.draw(g);
            if (hover) {
                g.textCursor();
            }
        }

        void place() {
            box.x = fieldX() + 5;
            box.y = y + 5;
            box.width = w - labelWidth() - 10;
        }
    }

    /** Grid of characters that are appended to the text field used last. */
    static final class Symbols extends Control {
        private static final String[] ALL = dev.tabstyle.core.Symbols.ALL;
        private final Consumer<String> insert;
        private int columns = 1;

        Symbols(Studio host, Consumer<String> insert) {
            super(host);
            this.insert = insert;
        }

        @Override
        int layout(int width) {
            columns = Math.max(1, (width + 2) / 18);
            return (ALL.length + columns - 1) / columns * 18 + 2;
        }

        @Override
        void draw(Gfx g, int mx, int my) {
            for (int i = 0; i < ALL.length; i++) {
                int cx = x + i % columns * 18;
                int cy = y + i / columns * 18;
                boolean hover = inside(mx, my, cx, cy, 16, 16);
                Draw.box(g, cx, cy, 16, 16, hover ? Draw.HOVER : Draw.CARD);
                Draw.centered(g, host.font(), ALL[i], cx, cy + 4, 16, Draw.TEXT);
                if (hover) {
                    g.pointer();
                }
            }
        }

        @Override
        boolean click(int mx, int my, int button) {
            for (int i = 0; i < ALL.length; i++) {
                if (inside(mx, my, x + i % columns * 18, y + i / columns * 18, 16, 16)) {
                    Sounds.click();
                    insert.accept(ALL[i]);
                    return true;
                }
            }
            return false;
        }
    }

    static final class Buttons extends Control {
        static final class Item {
            final String text;
            final Runnable action;

            Item(String text, Runnable action) {
                this.text = text;
                this.action = action;
            }
        }

        private final List<Item> items;

        Buttons(Studio host, Item... items) {
            super(host);
            this.items = Text.listOf(items);
        }

        private int cell() {
            return (w - (items.size() - 1) * 4) / items.size();
        }

        @Override
        int layout(int width) {
            return 21;
        }

        @Override
        void draw(Gfx g, int mx, int my) {
            for (int i = 0; i < items.size(); i++) {
                int bx = x + i * (cell() + 4);
                boolean hover = inside(mx, my, bx, y + 1, cell(), 17);
                Draw.box(g, bx, y + 1, cell(), 17, hover ? Draw.HOVER : Draw.CONTROL);
                Draw.centered(g, host.font(), Draw.fit(host.font(), items.get(i).text, cell() - 6), bx, y + 6, cell(), Draw.TEXT);
                if (hover) {
                    g.pointer();
                }
            }
        }

        @Override
        boolean click(int mx, int my, int button) {
            for (int i = 0; i < items.size(); i++) {
                if (inside(mx, my, x + i * (cell() + 4), y + 1, cell(), 17)) {
                    Sounds.click();
                    items.get(i).action.run();
                    return true;
                }
            }
            return false;
        }
    }

    /** Tiles that show the player's own name in each look. */
    static final class Looks extends Control {
        static final class Item {
            /** Whose name the tile shows. */
            final String who;
            final String name;
            final NameStyle style;
            final Runnable apply;
            final Runnable delete;

            Item(String who, String name, NameStyle style, Runnable apply, Runnable delete) {
                this.who = who;
                this.name = name;
                this.style = style;
                this.apply = apply;
                this.delete = delete;
            }
        }

        private static final int TILE_H = 38;
        private final List<Item> items;
        private int columns = 1;

        Looks(Studio host, List<Item> items) {
            super(host);
            this.items = items;
        }

        private int tileW() {
            return (w - (columns - 1) * 5) / columns;
        }

        @Override
        int layout(int width) {
            columns = Math.max(2, (width + 5) / 97);
            return (items.size() + columns - 1) / columns * (TILE_H + 5);
        }

        @Override
        void draw(Gfx g, int mx, int my) {
            TextMetrics font = host.font();
            int tw = tileW();
            for (int i = 0; i < items.size(); i++) {
                Item item = items.get(i);
                int tx = x + i % columns * (tw + 5);
                int ty = y + i / columns * (TILE_H + 5);
                if (!host.visible(ty, TILE_H)) {
                    continue;
                }
                boolean hover = inside(mx, my, tx, ty, tw, TILE_H);
                Draw.box(g, tx, ty, tw, TILE_H, hover ? Draw.CONTROL : Draw.CARD);
                if (hover) {
                    Draw.frame(g, tx, ty, tw, TILE_H, host.accent());
                    g.pointer();
                }
                NameStyle shown = Names.effective(Config.get(), item.style);
                double time = Clock.now();
                List<Glyph> glyphs = Composer.compose(shown, item.who, time, false);
                int width = font.width(glyphs);
                float scale = Math.min(1f, (tw - 12) / (float) Math.max(1, width));
                g.push();
                g.translate(tx + (tw - width * scale) / 2f, ty + 13 - 4 * scale);
                g.scale(scale, scale);
                NameRenderer.draw(g, glyphs, shown, 0, 0, 255, time, true);
                g.pop();
                Draw.centered(g, font, Draw.fit(font, item.name, tw - 8), tx, ty + TILE_H - 12, tw, hover ? Draw.TEXT : Draw.MUTED);
                if (item.delete != null && hover) {
                    boolean cross = inside(mx, my, tx + tw - 13, ty + 2, 11, 11);
                    Draw.box(g, tx + tw - 13, ty + 2, 11, 11, cross ? 0xFFC8404A : Draw.HOVER);
                    Draw.centered(g, font, "x", tx + tw - 13, ty + 3, 11, 0xFFFFFFFF);
                }
            }
        }

        @Override
        boolean click(int mx, int my, int button) {
            int tw = tileW();
            for (int i = 0; i < items.size(); i++) {
                Item item = items.get(i);
                int tx = x + i % columns * (tw + 5);
                int ty = y + i / columns * (TILE_H + 5);
                if (inside(mx, my, tx, ty, tw, TILE_H)) {
                    Sounds.click();
                    if (item.delete != null && inside(mx, my, tx + tw - 13, ty + 2, 11, 11)) {
                        item.delete.run();
                    } else {
                        item.apply.run();
                    }
                    return true;
                }
            }
            return false;
        }
    }
}
