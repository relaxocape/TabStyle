package dev.tabstyle.common.gui;

import dev.tabstyle.common.Config;
import dev.tabstyle.common.Links;
import dev.tabstyle.common.Online;
import dev.tabstyle.common.TabStyle;
import dev.tabstyle.common.Gfx;
import dev.tabstyle.common.Names;
import dev.tabstyle.common.TextMetrics;
import dev.tabstyle.core.Colors;
import dev.tabstyle.core.Text;
import dev.tabstyle.core.History;
import dev.tabstyle.core.NameStyle;
import dev.tabstyle.core.NameStyle.Backdrop;
import dev.tabstyle.core.NameStyle.BackdropPaint;
import dev.tabstyle.core.NameStyle.PaintMode;
import dev.tabstyle.core.Presets;
import dev.tabstyle.core.StyleCodec;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * The TabStyle menu: live preview on top, pages on the left, settings on the right. Every change applies at once.
 *
 * <p>Four pages, from quick to detailed: pick a look, change its parts, other players, and where everything shows. The
 * parts of a design are folded away until they are needed, and each says in a few words what it is set to.
 */
public final class Studio {
    private enum Page { LOOKS, CUSTOMIZE, FRIENDS, SETTINGS }

    /** The parts of a design on the Customize page. At most one is open. */
    private enum Part { NAME, COLORS, LETTERS, BACKGROUND, EFFECTS }

    private static final int HEADER = 22;
    private static final int FOOTER = 24;
    private static final int NOWHERE = -10_000;

    private static Page page = Page.LOOKS; // reopening the menu returns to the page used last
    private static Part open;

    private final Runnable close;
    private final TextMetrics font;
    private int width;
    private int height;
    private TextBox focused;
    private final List<Control> controls = new ArrayList<>();
    private final Random random = new Random();
    private History history;
    private ColorPicker picker;
    private Control held;
    private TextBox heldText;
    private Controls.TextField lastField;
    private TextBox seenFocus;

    private int left;
    private int top;
    private int panelW;
    private int panelH;
    private int railW;
    private int previewH;

    private double scroll;
    private double scrollTarget;
    private int contentH;
    private boolean holdingBar;
    private int barGrab;

    private boolean unsaved;
    private int idleTicks;
    private String message = "";
    private long messageUntil;
    private Control tipOwner;
    private String tipText;
    private long tipSince;
    private double switchKnob = -1;
    /** The design the menu was last built for. Joining another server or changing the account swaps it. */
    private NameStyle shown;
    private Online.State seenOnline = Online.state();
    private String friendName = "";
    /** Set while typing when the page needs other rows now. Done right after the key was handled. */
    private boolean reshape;

    private void reshapeIfNeeded() {
        if (reshape) {
            reshape = false;
            rebuildWhileTyping();
        }
    }

    /** Close goes back to wherever the menu was opened from. */
    public Studio(Runnable close) {
        this.close = close;
        this.font = TabStyle.platform().metrics();
    }

    public static String title() {
        return Draw.tr("title");
    }

    // ---- shared with the controls -------------------------------------------------------------------------------

    TextMetrics font() {
        return font;
    }

    NameStyle style() {
        return Config.get().style();
    }

    String username() {
        return TabStyle.platform().username();
    }

    /** The menu picks up the colour of the name. Greys and rainbows fall back to a calm green. */
    int accent() {
        NameStyle s = style();
        float[] hsv = Colors.toHsv(s.colors.get(0));
        if (s.paint == PaintMode.RAINBOW || hsv[1] < 0.15f) {
            return 0xFF6FD0B5;
        }
        return 0xFF000000 | Colors.hsv(hsv[0], Math.min(0.6, Math.max(0.35, hsv[1])), 0.95);
    }

    int labelColor() {
        return 0xFFC9D2E1;
    }

    void changed() {
        Config.touch();
        unsaved = true;
        idleTicks = 0;
    }

    boolean visible(int y, int h) {
        return y + h > contentTop() && y < contentBottom();
    }

    void openPicker(String title, int color, IntConsumer set) {
        closePicker();
        focus(null);
        picker = new ColorPicker(this, title, color, set);
        placePicker();
    }

    private void closePicker() {
        if (picker != null) {
            focus(null);
            picker.closed();
            picker = null;
            snapshot();
        }
    }

    private void placePicker() {
        // Below the preview, so the effect of a colour can be watched while choosing it.
        picker.place((width - ColorPicker.W) / 2, Math.min(contentTop() + 5, height - ColorPicker.H - 3));
    }

    private void focus(TextBox box) {
        if (focused != box) {
            if (focused != null) {
                focused.setFocused(false);
            }
            focused = box;
            if (box != null) {
                box.setFocused(true);
            }
        }
    }

    /** The text fields that the Tab key moves between, in order. */
    private List<TextBox> boxes() {
        List<TextBox> out = new ArrayList<>();
        if (picker != null) {
            out.add(picker.hex);
            return out;
        }
        for (Control c : controls) {
            if (c instanceof Controls.TextField) {
                out.add(((Controls.TextField) c).box);
            }
        }
        return out;
    }

    // ---- life cycle ---------------------------------------------------------------------------------------------

    /** Called when the menu opens and whenever the window changes size. */
    public void init(int width, int height) {
        Config.refresh();
        this.width = width;
        this.height = height;
        panelW = Math.min(width - 12, 480);
        panelH = Math.min(height - 12, 330);
        left = (width - panelW) / 2;
        top = (height - panelH) / 2;
        int widest = 0;
        for (Page p : Page.values()) {
            widest = Math.max(widest, font.width(pageName(p)));
        }
        widest = Math.max(widest, font.width(Draw.tr("scope.label")) - 6);
        widest = Math.max(widest, font.width(Draw.tr("scope.everywhere")));
        railW = Math.min(widest + 23, panelW / 3);
        previewH = panelH >= 290 ? 80 : 46;
        if (history == null || shown != style()) {
            startHistory();
        }
        if (picker != null) {
            // The window changed size. The colour is already applied, so closing loses nothing.
            picker.closed();
            picker = null;
        }
        rebuild();
    }

    private void startHistory() {
        shown = style();
        history = new History();
        history.push(StyleCodec.toJson(shown));
    }

    public void tick() {
        Config.refresh();
        if (shown != style()) {
            startHistory();
            rebuild();
        }
        if (seenOnline != Online.state()) {
            seenOnline = Online.state();
            if (page == Page.FRIENDS) {
                rebuildWhileTyping();
            }
        }
        idleTicks++;
        if (unsaved && idleTicks >= 10 && held == null) {
            snapshot();
            Config.get().save();
            unsaved = false;
        }
    }

    private void snapshot() {
        if (history != null) {
            history.push(StyleCodec.toJson(style()));
        }
    }

    /** Called when the menu goes away, however that happens. */
    public void removed() {
        if (picker != null) {
            picker.closed();
            picker = null;
        }
        Config.get().save();
        unsaved = false;
        TabStyle.platform().refreshChat();
        Online.sync();
    }

    private void onClose() {
        close.run();
    }

    // ---- pages --------------------------------------------------------------------------------------------------

    void rebuild() {
        focus(null);
        seenFocus = null;
        held = null;
        heldText = null;
        lastField = null;
        tipOwner = null;
        controls.clear();
        switch (page) {
            case CUSTOMIZE:
                customizePage();
                break;
            case FRIENDS:
                friendsPage();
                break;
            case SETTINGS:
                settingsPage();
                break;
            default:
                looksPage();
                break;
        }
        int y = 0;
        int w = contentW();
        for (Control c : controls) {
            c.w = w;
            c.contentY = y;
            c.h = c.layout(w);
            y += c.h + 3;
        }
        contentH = y;
        scrollTarget = clampScroll(scrollTarget);
        scroll = clampScroll(scroll);
        place();
    }

    /** Rebuilds the page and goes on typing in the same field. */
    private void rebuildWhileTyping() {
        int at = boxes().indexOf(focused);
        rebuild();
        List<TextBox> boxes = boxes();
        if (at >= 0 && at < boxes.size()) {
            focus(boxes.get(at));
            followFocus();
        }
    }

    private void looksPage() {
        if (!Config.get().onlineAsked) {
            add(new Controls.Heading(this, Draw.tr("online.title")));
            add(new Controls.Note(this, Draw.tr("online.ask")));
            add(new Controls.Buttons(this,
                    new Controls.Buttons.Item(Draw.tr("online.ask.yes"), () -> answerOnline(true)),
                    new Controls.Buttons.Item(Draw.tr("online.ask.no"), () -> answerOnline(false))));
        }
        List<Config.Look> saved = Config.get().looks;
        if (!saved.isEmpty()) {
            ownLooks(saved);
        }
        add(new Controls.Heading(this, Draw.tr("looks.builtin")));
        List<Controls.Looks.Item> items = new ArrayList<>();
        for (Presets.Preset preset : Presets.ALL) {
            items.add(new Controls.Looks.Item(username(), preset.name(), preset.style().withWordsOf(style()),
                    () -> replaceStyle(preset.style().withWordsOf(style())), null));
        }
        add(new Controls.Looks(this, items));

        Config config = Config.get();
        add(new Controls.Heading(this, Draw.tr("button.surprise")));
        add(new Controls.Chips<>(this, Draw.tr("surprise.keep"),
                Text.listOf(Part.COLORS, Part.LETTERS, Part.BACKGROUND, Part.EFFECTS), Studio::partName, this::locked, part -> {
            switch (part) {
                case COLORS:
                    config.lockColors = !config.lockColors;
                    break;
                case LETTERS:
                    config.lockLetters = !config.lockLetters;
                    break;
                case BACKGROUND:
                    config.lockBackground = !config.lockBackground;
                    break;
                default:
                    config.lockEffects = !config.lockEffects;
                    break;
            }
        }).tip(Draw.tr("surprise.tip")));
        if (saved.isEmpty()) {
            ownLooks(saved);
        }
    }

    private boolean locked(Part part) {
        Config config = Config.get();
        switch (part) {
            case COLORS:
                return config.lockColors;
            case LETTERS:
                return config.lockLetters;
            case BACKGROUND:
                return config.lockBackground;
            default:
                return config.lockEffects;
        }
    }

    private void ownLooks(List<Config.Look> saved) {
        add(new Controls.Heading(this, Draw.tr("looks.mine")));
        add(new Controls.Buttons(this,
                new Controls.Buttons.Item(Draw.tr("looks.save"), this::saveLook),
                new Controls.Buttons.Item(Draw.tr("looks.copy"), this::copyCode),
                new Controls.Buttons.Item(Draw.tr("looks.paste"), this::pasteCode)));
        if (saved.isEmpty()) {
            add(new Controls.Note(this, Draw.tr("looks.none")));
            return;
        }
        List<Controls.Looks.Item> mine = new ArrayList<>();
        for (Config.Look look : saved) {
            mine.add(new Controls.Looks.Item(username(), look.name, look.style, () -> replaceStyle(look.style.copy()), () -> {
                saved.remove(look);
                say(Draw.tr("message.deleted", look.name));
                changed();
                rebuild();
            }));
        }
        add(new Controls.Looks(this, mine));
    }

    // ---- Customize ----------------------------------------------------------------------------------------------

    private static String partName(Part part) {
        return Draw.tr("part." + part.name().toLowerCase(Locale.ROOT));
    }

    private void customizePage() {
        part(Part.NAME, nameSummary(), null, this::namePart);
        part(Part.COLORS, choice("color.mode", style().paint), this::colorBar, this::colorPart);
        part(Part.LETTERS, lettersSummary(), null, this::lettersPart);
        part(Part.BACKGROUND, backgroundSummary(), null, this::backgroundPart);
        part(Part.EFFECTS, effectsSummary(), null, this::effectsPart);
    }

    private void part(Part part, String summary, Supplier<List<Integer>> colors, Runnable content) {
        boolean isOpen = open == part;
        add(new Controls.Section(this, partName(part), summary, colors, isOpen, () -> {
            open = isOpen ? null : part;
            rebuild();
            for (Control c : controls) {
                if (!isOpen && c instanceof Controls.Section && ((Controls.Section) c).isOpen()) {
                    scrollTarget = clampScroll(c.contentY);
                }
            }
        }));
        if (isOpen) {
            content.run();
        }
    }

    private String nameSummary() {
        NameStyle s = style();
        String name = Text.isBlank(s.nickname) ? username() : Text.strip(s.nickname);
        return Text.strip(Text.strip(s.prefix.text) + " " + name + " " + Text.strip(s.suffix.text));
    }

    private List<Integer> colorBar() {
        NameStyle s = style();
        if (s.paint == PaintMode.SOLID) {
            return Text.listOf(s.colors.get(0));
        }
        if (s.paint == PaintMode.GRADIENT) {
            return s.colors;
        }
        List<Integer> rainbow = new ArrayList<>();
        for (int i = 0; i <= 6; i++) {
            rainbow.add(Colors.hsv(i / 6.0, s.rainbowSaturation, 1));
        }
        return rainbow;
    }

    private String lettersSummary() {
        NameStyle s = style();
        List<String> on = new ArrayList<>();
        if (s.typeface != NameStyle.Typeface.DEFAULT) {
            on.add(choice("style.font", s.typeface));
        }
        if (s.letters != NameStyle.Letters.NORMAL) {
            on.add(choice("name.letters", s.letters));
        }
        note(on, s.bold, "format.bold");
        note(on, s.italic, "format.italic");
        note(on, s.underline, "format.underline");
        note(on, s.strikethrough, "format.strike");
        note(on, s.obfuscated, "format.magic");
        note(on, s.outline, "style.outline.short");
        note(on, s.line != NameStyle.Line.NONE, "style.line");
        return on.isEmpty() ? Draw.tr("name.letters.normal") : String.join(", ", on);
    }

    private String backgroundSummary() {
        NameStyle s = style();
        List<String> on = new ArrayList<>();
        if (s.backdrop != Backdrop.NONE) {
            on.add(choice("backdrop.shape", s.backdrop));
        }
        note(on, s.border, "backdrop.border");
        return on.isEmpty() ? Draw.tr("backdrop.shape.none") : String.join(", ", on);
    }

    private String effectsSummary() {
        NameStyle s = style();
        List<String> on = new ArrayList<>();
        if (s.anim != NameStyle.Anim.NONE) {
            on.add(choice("effects.anim", s.anim));
        }
        if (s.motion != NameStyle.Motion.NONE) {
            on.add(choice("effects.motion", s.motion));
        }
        note(on, s.sparkles, "effects.sparkles");
        return on.isEmpty() ? Draw.tr("effects.anim.none") : String.join(", ", on);
    }

    private static void note(List<String> list, boolean on, String key) {
        if (on) {
            list.add(Draw.tr(key));
        }
    }

    private static String choice(String key, Enum<?> value) {
        return Draw.tr(key + "." + value.name().toLowerCase(Locale.ROOT));
    }

    private void namePart() {
        add(field("name.nickname", style().nickname, username(), NameStyle.MAX_NAME, t -> style().nickname = t));
        affix("name.prefix", () -> style().prefix);
        Controls.TextField prefixField = lastTextField();
        affix("name.suffix", () -> style().suffix);
        add(new Controls.Note(this, Draw.tr("name.symbols")));
        add(new Controls.Symbols(this, symbol -> {
            Controls.TextField target = lastField != null ? lastField : prefixField;
            target.box.setValue(target.box.getValue() + symbol);
            if (focused == null) {
                focus(target.box); // so that the next symbol goes there too
            }
            reshapeIfNeeded();
        }));
    }

    private Controls.TextField lastTextField() {
        for (int i = controls.size() - 1; ; i--) {
            if (controls.get(i) instanceof Controls.TextField) {
                return (Controls.TextField) controls.get(i);
            }
        }
    }

    /** The field for text next to the name. How that text looks only becomes a question once there is some. */
    private void affix(String key, Supplier<NameStyle.Affix> affix) {
        add(field(key, affix.get().text, Draw.tr(key + ".hint"), NameStyle.MAX_AFFIX, t -> {
            boolean wasEmpty = affix.get().isEmpty();
            affix.get().text = t;
            if (wasEmpty != affix.get().isEmpty()) {
                reshape = true;
            }
        }));
        if (!affix.get().isEmpty()) {
            affixOptions(affix);
        }
    }

    private void affixOptions(Supplier<NameStyle.Affix> affix) {
        add(new Controls.Chips<>(this, Draw.tr("affix.bracket"), Text.listOf(NameStyle.Bracket.values()),
                b -> b == NameStyle.Bracket.NONE ? Draw.tr("affix.bracket.none") : b.open + " " + b.close,
                () -> affix.get().bracket, v -> affix.get().bracket = v));
        add(toggle("affix.match", () -> affix.get().matchName, v -> affix.get().matchName = v, true));
        if (!affix.get().matchName) {
            add(new Controls.Swatch(this, Draw.tr("affix.color"), () -> affix.get().color, c -> affix.get().color = c));
        }
        add(toggle("affix.bold", () -> affix.get().bold, v -> affix.get().bold = v, false));
        add(toggle("affix.space", () -> affix.get().space, v -> affix.get().space = v, false));
    }

    private void lettersPart() {
        add(new Controls.FormatBar(this));
        add(chips("name.letters", NameStyle.Letters.values(), () -> style().letters, v -> style().letters = v));
        add(chips("style.font", NameStyle.Typeface.values(), () -> style().typeface, v -> style().typeface = v));
        add(chips("style.line", NameStyle.Line.values(), () -> style().line, v -> style().line = v));
        if (style().line != NameStyle.Line.NONE) {
            add(toggle("style.line.match", () -> style().lineMatchesName, v -> style().lineMatchesName = v, true));
            if (!style().lineMatchesName) {
                add(swatch("style.line.color", () -> style().lineColor, c -> style().lineColor = c));
            }
        }
        add(chips("style.shadow", NameStyle.Shadow.values(), () -> style().shadow, v -> style().shadow = v));
        if (style().shadow == NameStyle.Shadow.COLORED) {
            add(swatch("style.shadow.color", () -> style().shadowColor, c -> style().shadowColor = c));
        }
        add(toggle("style.outline", () -> style().outline, v -> style().outline = v, true));
        if (style().outline) {
            add(chips("style.outline.size", NameStyle.OutlineSize.values(), () -> style().outlineSize,
                    v -> style().outlineSize = v));
            add(swatch("style.outline.color", () -> style().outlineColor, c -> style().outlineColor = c));
        }
    }

    private void colorPart() {
        add(chips("color.mode", PaintMode.values(), () -> style().paint, v -> style().paint = v));
        switch (style().paint) {
            case GRADIENT:
                add(new Controls.Stops(this, () -> style().colors));
                break;
            case RAINBOW:
                add(new Controls.Slider(this, Draw.tr("color.spread"), 0.2, 3, 1, () -> style().rainbowSpread,
                        v -> style().rainbowSpread = v, Studio::times));
                add(new Controls.Slider(this, Draw.tr("color.strength"), 0.1, 1, 0.65, () -> style().rainbowSaturation,
                        v -> style().rainbowSaturation = v, Studio::percent));
                break;
            default:
                add(swatch("color.color", () -> style().colors.get(0), c -> style().colors.set(0, c)));
                break;
        }
        add(new Controls.Heading(this, Draw.tr("color.palettes")));
        List<Controls.Looks.Item> items = new ArrayList<>();
        palette(items, "Peach", 0xFFB88C, 0xDE6262);
        palette(items, "Aurora", 0x7CFFCB, 0x74B9FF, 0xB388FF);
        palette(items, "Lemonade", 0xFFF685, 0xFFB347);
        palette(items, "Berry", 0xFF9ECF, 0xA03BFF);
        palette(items, "Deep Sea", 0x9BE7FF, 0x2F6FED);
        palette(items, "Moss", 0xE3F59B, 0x4FA66A);
        palette(items, "Lava", 0xFFE45C, 0xFF5E3A, 0xB3123F);
        palette(items, "Steel", 0xF4F7FB, 0x8FA1B8);
        add(new Controls.Looks(this, items));
    }

    private void palette(List<Controls.Looks.Item> items, String name, Integer... colors) {
        NameStyle sample = new NameStyle();
        sample.paint = PaintMode.GRADIENT;
        sample.colors = new ArrayList<>(java.util.Arrays.asList(colors));
        sample.bold = style().bold;
        items.add(new Controls.Looks.Item(username(), name, sample, () -> {
            style().paint = PaintMode.GRADIENT;
            style().colors = new ArrayList<>(java.util.Arrays.asList(colors));
            changed();
            rebuild();
        }, null));
    }

    private void backgroundPart() {
        add(chips("backdrop.shape", Backdrop.values(), () -> style().backdrop, v -> style().backdrop = v));
        if (style().backdrop != Backdrop.NONE) {
            add(chips("backdrop.paint", BackdropPaint.values(), () -> style().backdropPaint, v -> style().backdropPaint = v));
            if (style().backdropPaint == BackdropPaint.SOLID) {
                add(swatch("color.color", () -> style().backdropColors.get(0), c -> style().backdropColors.set(0, c)));
            } else if (style().backdropPaint == BackdropPaint.GRADIENT) {
                add(new Controls.Stops(this, () -> style().backdropColors));
            }
            add(new Controls.Slider(this, Draw.tr("backdrop.opacity"), 0.05, 1, 0.75, () -> style().backdropOpacity,
                    v -> style().backdropOpacity = v, Studio::percent));
            if (style().backdropPaint == BackdropPaint.GRADIENT || style().backdropPaint == BackdropPaint.RAINBOW) {
                add(toggle("backdrop.flow", () -> style().backdropFlow, v -> style().backdropFlow = v, false));
            }
        }
        add(toggle("backdrop.border.show", () -> style().border, v -> style().border = v, true));
        if (style().border) {
            add(toggle("backdrop.border.match", () -> style().borderMatchesName, v -> style().borderMatchesName = v, true));
            if (!style().borderMatchesName) {
                add(swatch("backdrop.border.color", () -> style().borderColor, c -> style().borderColor = c));
            }
        }
    }

    private void effectsPart() {
        if (Config.get().reduceMotion) {
            add(new Controls.Note(this, Draw.tr("effects.reduced")));
        }
        add(chips("effects.anim", NameStyle.Anim.values(), () -> style().anim, v -> style().anim = v));
        add(chips("effects.motion", NameStyle.Motion.values(), () -> style().motion, v -> style().motion = v));
        if (style().motion != NameStyle.Motion.NONE) {
            add(new Controls.Slider(this, Draw.tr("effects.size"), 0.25, 2, 1, () -> style().motionSize,
                    v -> style().motionSize = v, Studio::times));
        }
        add(toggle("effects.sparkles", () -> style().sparkles, v -> style().sparkles = v, true));
        if (style().sparkles) {
            add(swatch("effects.sparkles.color", () -> style().sparkleColor, c -> style().sparkleColor = c));
        }
        if (style().anim != NameStyle.Anim.NONE || style().motion != NameStyle.Motion.NONE || style().sparkles
                || style().backdropFlow) {
            add(new Controls.Slider(this, Draw.tr("effects.speed"), 0.1, 3, 1, () -> style().animSpeed,
                    v -> style().animSpeed = v, Studio::times));
        }
    }

    // ---- Friends ------------------------------------------------------------------------------------------------

    private void answerOnline(boolean yes) {
        switchOnline(yes);
        say(Draw.tr(yes ? "message.online.on" : "message.online.later"));
        rebuild();
    }

    private void switchOnline(boolean on) {
        Config config = Config.get();
        config.online = on;
        config.onlineAsked = true;
        config.save();
        Online.sync();
        seenOnline = Online.state();
    }

    private void friendsPage() {
        Config config = Config.get();
        add(new Controls.Heading(this, Draw.tr("friends.title")));
        add(new Controls.Note(this, Draw.tr("friends.how")));
        add(new Controls.TextField(this, Draw.tr("friends.name"), friendName, Draw.tr("friends.name.hint"), 16, t -> friendName = t));
        add(new Controls.Buttons(this,
                new Controls.Buttons.Item(Draw.tr("friends.add"), this::addFriend),
                new Controls.Buttons.Item(Draw.tr("friends.copy"), this::copyCode)));
        if (!config.friends.isEmpty()) {
            List<Controls.Looks.Item> items = new ArrayList<>();
            for (Config.Friend friend : config.friends) {
                items.add(new Controls.Looks.Item(friend.name, friend.name, friend.style, () -> say(Draw.tr("message.friend.how", friend.name)), () -> {
                    config.friends.remove(friend);
                    say(Draw.tr("message.deleted", friend.name));
                    changed();
                    rebuild();
                }));
            }
            add(new Controls.Looks(this, items));
        }

        add(new Controls.Heading(this, Draw.tr("online.title")));
        add(toggle("online.toggle", () -> config.online, this::switchOnline, true));
        add(new Controls.Note(this, Draw.tr("online." + (config.online ? Online.state().name().toLowerCase(Locale.ROOT) : "off"))));
        add(new Controls.Note(this, Draw.tr("online.privacy")));
    }

    private void addFriend() {
        String code = TabStyle.platform().clipboard();
        NameStyle style = StyleCodec.fromCode(code);
        if (style == null) {
            say(Draw.tr("message.badcode"));
            return;
        }
        String typed = Text.strip(friendName);
        String name = typed.isEmpty() ? StyleCodec.ownerOf(code) : typed;
        if (!StyleCodec.isUsername(name)) {
            say(Draw.tr("message.friend.name"));
            return;
        }
        if (name.equalsIgnoreCase(username())) {
            say(Draw.tr("message.friend.self"));
            return;
        }
        Config config = Config.get();
        Config.Friend friend = config.friend(name);
        if (friend == null) {
            if (config.friends.size() >= Config.MAX_FRIENDS) {
                say(Draw.tr("message.full"));
                return;
            }
            friend = new Config.Friend();
            friend.name = name;
            config.friends.add(friend);
        }
        friend.style = style;
        friendName = "";
        say(Draw.tr("message.friend.added", name));
        changed();
        rebuild();
    }

    // ---- Settings -----------------------------------------------------------------------------------------------

    private void settingsPage() {
        Config config = Config.get();
        add(new Controls.Heading(this, Draw.tr("settings.where")));
        add(toggle("options.tag", () -> config.nameTag, v -> config.nameTag = v, false).tip(Draw.tr("options.tag.tip")));
        add(toggle("options.chat", () -> config.chat, v -> config.chat = v, false).tip(Draw.tr("options.chat.tip")));

        add(new Controls.Heading(this, Draw.tr("settings.servers")));
        if (config.server() != null) {
            add(new Controls.Toggle(this, Draw.tr("servers.own", serverName(config.server())), config::hasServerLook, v -> switchScope(), false));
        }
        if (config.account().servers.isEmpty()) {
            add(new Controls.Note(this, Draw.tr("servers.none")));
        } else {
            List<Controls.Looks.Item> items = new ArrayList<>();
            for (Config.ServerLook look : config.account().servers) {
                items.add(new Controls.Looks.Item(username(), serverName(look.address), look.style,
                        () -> say(Draw.tr(look.active ? "message.server.on" : "message.server.off", serverName(look.address))), () -> {
                    config.removeServerLook(look);
                    say(Draw.tr("message.deleted", serverName(look.address)));
                    changed();
                    afterSwitch();
                }));
            }
            add(new Controls.Looks(this, items));
        }

        add(new Controls.Heading(this, Draw.tr("settings.more")));
        add(toggle("options.keep", () -> config.keepServerText, v -> config.keepServerText = v, false).tip(Draw.tr("options.keep.tip")));
        add(toggle("options.find", () -> config.findInCustomLists, v -> config.findInCustomLists = v, false).tip(Draw.tr("options.find.tip")));
        add(toggle("options.reduce", () -> config.reduceMotion, v -> config.reduceMotion = v, false).tip(Draw.tr("options.reduce.tip")));
        add(new Controls.Buttons(this, new Controls.Buttons.Item(Draw.tr("options.reset"), () -> {
            replaceStyle(new NameStyle());
            say(Draw.tr("message.reset"));
        })));

        add(new Controls.Heading(this, Draw.tr("options.about")));
        add(new Controls.Note(this, Draw.tr("options.account", username())));
        add(new Controls.Note(this, Draw.tr("options.open")));
    }

    private static String serverName(String address) {
        return Config.SINGLEPLAYER.equals(address) ? Draw.tr("scope.singleplayer") : address;
    }

    /** Switches between the usual design and one that only this server gets. */
    private void switchScope() {
        Config config = Config.get();
        boolean own = !config.hasServerLook();
        config.setServerLook(own);
        say(own ? Draw.tr("message.scope.server", serverName(config.server())) : Draw.tr("message.scope.everywhere"));
        changed();
        afterSwitch();
    }

    private void afterSwitch() {
        if (shown != style()) {
            startHistory();
        }
        rebuild();
    }

    private void add(Control c) {
        controls.add(c);
    }

    private Controls.TextField field(String key, String value, String hint, int max, Consumer<String> set) {
        return new Controls.TextField(this, Draw.tr(key), value, hint, max, set);
    }

    private Control swatch(String key, java.util.function.IntSupplier get, IntConsumer set) {
        return new Controls.Swatch(this, Draw.tr(key), get, set);
    }

    private Control toggle(String key, java.util.function.BooleanSupplier get, Consumer<Boolean> set, boolean reshapes) {
        return new Controls.Toggle(this, Draw.tr(key), get, set, reshapes);
    }

    private <T extends Enum<T>> Control chips(String key, T[] values, Supplier<T> get, Consumer<T> set) {
        return new Controls.Chips<>(this, Draw.tr(key), Text.listOf(values),
                v -> Draw.tr(key + "." + v.name().toLowerCase(Locale.ROOT)), get, set);
    }

    private static String times(double v) {
        return String.format(Locale.ROOT, "%.1fx", v);
    }

    private static String percent(double v) {
        return Math.round(v * 100) + "%";
    }

    // ---- actions ------------------------------------------------------------------------------------------------

    private void replaceStyle(NameStyle style) {
        snapshot();
        Config.get().setStyle(style.sanitize());
        shown = style();
        changed();
        snapshot();
        rebuild();
    }

    private void restore(String json) {
        if (json != null) {
            Config.get().setStyle(StyleCodec.fromJson(json));
            shown = style();
            changed();
            rebuild();
        }
    }

    private void undo() {
        snapshot();
        restore(history.undo());
    }

    private void redo() {
        snapshot();
        restore(history.redo());
    }

    private void surprise() {
        NameStyle now = style();
        NameStyle next = Presets.random(random).withWordsOf(now);
        if (locked(Part.COLORS)) {
            next.takeColors(now);
        }
        if (locked(Part.LETTERS)) {
            next.takeLetters(now);
        }
        if (locked(Part.BACKGROUND)) {
            next.takeBackground(now);
        }
        if (locked(Part.EFFECTS)) {
            next.takeEffects(now);
        }
        replaceStyle(next);
    }

    private void saveLook() {
        List<Config.Look> looks = Config.get().looks;
        if (looks.size() >= Config.MAX_LOOKS) {
            say(Draw.tr("message.full"));
            return;
        }
        int number = looks.size() + 1;
        String name = Draw.tr("looks.numbered", number);
        while (taken(looks, name)) {
            name = Draw.tr("looks.numbered", ++number);
        }
        Config.Look look = new Config.Look();
        look.name = name;
        look.style = style().copy();
        looks.add(look);
        changed();
        rebuild();
        say(Draw.tr("message.saved", name));
    }

    private static boolean taken(List<Config.Look> looks, String name) {
        return looks.stream().anyMatch(l -> l.name.equals(name));
    }

    private void copyCode() {
        TabStyle.platform().setClipboard(StyleCodec.toCode(style(), username()));
        say(Draw.tr("message.copied"));
    }

    private void pasteCode() {
        NameStyle style = StyleCodec.fromCode(TabStyle.platform().clipboard());
        if (style == null) {
            say(Draw.tr("message.badcode"));
        } else {
            replaceStyle(style);
            say(Draw.tr("message.pasted"));
        }
    }

    private void say(String text) {
        message = text;
        messageUntil = System.currentTimeMillis() + 2600;
    }

    // ---- geometry -----------------------------------------------------------------------------------------------

    private int contentX() {
        return left + railW + 9;
    }

    private int contentW() {
        return panelW - railW - 9 - 13;
    }

    private int contentTop() {
        return top + HEADER + previewH + 1;
    }

    private int contentBottom() {
        return top + panelH - FOOTER;
    }

    /** How far the page is scrolled down, for the automatic tests. */
    public int scrolled() {
        return (int) Math.round(scroll);
    }

    private double clampScroll(double v) {
        return Math.max(0, Math.min(v, contentH + 10 - (contentBottom() - contentTop())));
    }

    private void place() {
        int offset = contentTop() + 6 - (int) Math.round(scroll);
        for (Control c : controls) {
            c.x = contentX();
            c.y = offset + c.contentY;
            if (c instanceof Controls.TextField) {
                ((Controls.TextField) c).place();
            }
        }
    }

    private boolean overContent(int mx, int my) {
        return mx >= left + railW && mx < left + panelW && my >= contentTop() && my < contentBottom();
    }

    private int pageY(int i) {
        return contentTop() + 5 + i * pageStep();
    }

    private static String pageName(Page p) {
        return Draw.tr("page." + p.name().toLowerCase(Locale.ROOT));
    }

    private int pageStep() {
        return 22;
    }

    /** Bottom of the page list: which place the design is for. Only there while playing somewhere. */
    private int scopeY() {
        return contentBottom() - 31;
    }

    private boolean overScope(int mx, int my) {
        return Config.get().server() != null && Control.inside(mx, my, left + 4, scopeY() + 11, railW - 8, 16);
    }

    private int buttonY() {
        return top + panelH - FOOTER + 4;
    }

    private int surpriseW() {
        return font.width(Draw.tr("button.surprise")) + 14;
    }

    /** The support button sits right after the title. */
    private int coffeeX() {
        return left + 9 + font.width("TabStyle") + 8;
    }

    private int coffeeW(String text) {
        return font.width(text) + 14;
    }

    /** The full label, a short one when the menu is narrow, or null when not even that fits next to the switch. */
    private String coffeeLabel() {
        int room = left + panelW - 44 - font.width(Draw.tr(Config.get().enabled ? "on" : "off")) - coffeeX() - 6;
        for (String key : new String[]{"button.coffee", "button.coffee.short"}) {
            String text = Draw.tr(key);
            if (coffeeW(text) <= room) {
                return text;
            }
        }
        return null;
    }

    private boolean overCoffee(int mx, int my) {
        String text = coffeeLabel();
        return text != null && Control.inside(mx, my, coffeeX(), top + 3, coffeeW(text), 16);
    }

    private boolean overSwitch(int mx, int my) {
        int w = 32 + font.width(Draw.tr(Config.get().enabled ? "on" : "off"));
        return Control.inside(mx, my, left + panelW - 8 - w, top + 3, w + 4, 17);
    }

    private int[] barThumb() {
        int view = contentBottom() - contentTop() - 8;
        int total = contentH + 10;
        int range = contentBottom() - contentTop();
        if (total <= range) {
            return null;
        }
        int h = Math.max(16, view * range / total);
        int y = contentTop() + 4 + (int) ((view - h) * (scroll / (total - range)));
        return new int[]{left + panelW - 7, y, 4, h};
    }

    // ---- drawing ------------------------------------------------------------------------------------------------

    public void render(Gfx graphics, int mouseX, int mouseY) {
        drawMenu(graphics, mouseX, mouseY);
    }

    private void drawMenu(Gfx g, int mouseX, int mouseY) {
        boolean covered = picker != null;
        int mx = covered ? NOWHERE : mouseX;
        int my = covered ? NOWHERE : mouseY;

        followFocus();
        scroll += (scrollTarget - scroll) * 0.4;
        if (Math.abs(scrollTarget - scroll) < 0.5) {
            scroll = scrollTarget;
        }
        place();

        Draw.box(g, left - 1, top - 1, panelW + 2, panelH + 2, Draw.EDGE);
        Draw.box(g, left, top, panelW, panelH, Draw.PANEL);
        drawHeader(g, mx, my);
        PreviewPane.draw(g, this, left, top + HEADER, panelW, previewH);
        drawRail(g, mx, my);
        drawContent(g, mx, my);
        drawFooter(g, mx, my);
        if (covered) {
            g.raise();
            g.fill(0, 0, width, top + HEADER, Draw.SHADE);
            g.fill(0, contentTop(), width, height, Draw.SHADE);
            picker.draw(g, mouseX, mouseY);
        } else {
            drawTip(g, mouseX, mouseY);
        }
    }

    private void drawHeader(Gfx g, int mx, int my) {
        g.text("TabStyle", left + 9, top + 7, accent());
        boolean on = Config.get().enabled;
        String label = Draw.tr(on ? "on" : "off");
        boolean hover = overSwitch(mx, my);
        Draw.text(g, font, label, left + panelW - 36 - font.width(label), top + 7, hover ? Draw.TEXT : Draw.MUTED);
        switchKnob = Controls.drawSwitch(g, this, left + panelW - 32, top + 5, on, hover, switchKnob);
        String coffee = coffeeLabel();
        if (coffee != null) {
            button(g, coffeeX(), top + 3, coffeeW(coffee), coffee, true, false, mx, my);
        }
        if (System.currentTimeMillis() < messageUntil) {
            int from = coffee == null ? left + 62 : coffeeX() + coffeeW(coffee) + 6;
            int space = left + panelW - 44 - font.width(label) - from;
            Draw.centered(g, font, Draw.fit(font, message, space), from, top + 7, space, Draw.TEXT);
        }
        if (hover) {
            g.pointer();
        }
    }

    private void drawRail(Gfx g, int mx, int my) {
        g.fill(left, contentTop(), left + railW, contentBottom(), Draw.RAIL);
        int step = pageStep();
        for (Page p : Page.values()) {
            int y = pageY(p.ordinal());
            boolean hover = Control.inside(mx, my, left + 3, y, railW - 6, step - 1);
            boolean active = p == page;
            if (active || hover) {
                Draw.box(g, left + 4, y, railW - 8, step - 2, active ? Draw.CONTROL : Draw.CARD);
            }
            if (active) {
                g.fill(left + 4, y + 3, left + 6, y + step - 5, accent());
            }
            Draw.text(g, font, Draw.fit(font, pageName(p), railW - 18), left + 11,
                    y + (step - 2 - 8) / 2 + 1, active || hover ? Draw.TEXT : Draw.MUTED);
            if (hover) {
                g.pointer();
            }
        }
        Config config = Config.get();
        if (config.server() != null) {
            boolean own = config.hasServerLook();
            boolean hover = overScope(mx, my);
            int y = scopeY();
            Draw.text(g, font, Draw.fit(font, Draw.tr("scope.label"), railW - 10), left + 6, y, Draw.MUTED);
            Draw.box(g, left + 4, y + 11, railW - 8, 16, hover ? Draw.HOVER : Draw.CONTROL);
            if (own) {
                Draw.frame(g, left + 4, y + 11, railW - 8, 16, accent());
            }
            String place = own ? serverName(config.server()) : Draw.tr("scope.everywhere");
            Draw.centered(g, font, Draw.fit(font, place, railW - 14), left + 4, y + 15, railW - 8, Draw.TEXT);
            if (hover) {
                g.pointer();
            }
        }
    }

    private void drawContent(Gfx g, int mx, int my) {
        boolean inside = overContent(mx, my);
        int cx = inside ? mx : NOWHERE;
        int cy = inside ? my : NOWHERE;
        g.scissor(left + railW, contentTop(), left + panelW, contentBottom());
        for (Control c : controls) {
            if (visible(c.y, c.h)) {
                c.draw(g, cx, cy);
            }
        }
        g.endScissor();
        int[] bar = barThumb();
        if (bar != null) {
            boolean hover = holdingBar || Control.inside(mx, my, bar[0] - 3, bar[1], bar[2] + 5, bar[3]);
            Draw.box(g, bar[0], bar[1], bar[2], bar[3], hover ? 0xFF6C7990 : Draw.HOVER);
        }
    }

    private void drawFooter(Gfx g, int mx, int my) {
        int y = buttonY();
        g.fill(left + 1, y - 4, left + panelW - 1, y - 3, Draw.EDGE);
        button(g, left + 7, y, 20, "", history.canUndo(), false, mx, my);
        arrow(g, left + 12, y + 4, false, history.canUndo());
        button(g, left + 30, y, 20, "", history.canRedo(), false, mx, my);
        arrow(g, left + 35, y + 4, true, history.canRedo());
        button(g, left + 55, y, surpriseW(), Draw.tr("button.surprise"), true, false, mx, my);
        button(g, left + panelW - 75, y, 68, Draw.tr("button.done"), true, true, mx, my);
    }

    /** Undo arrow, or redo when mirrored. The characters for these are too faint in the Minecraft font. */
    private static void arrow(Gfx g, int x, int y, boolean mirrored, boolean usable) {
        int[][] parts = {{3, 0, 1, 1}, {2, 1, 2, 1}, {1, 2, 7, 1}, {2, 3, 2, 1}, {3, 4, 1, 1}, {8, 3, 2, 1}, {9, 4, 1, 2}, {8, 6, 2, 1}, {4, 7, 5, 1}};
        for (int[] r : parts) {
            int rx = mirrored ? 10 - r[0] - r[2] : r[0];
            g.fill(x + rx, y + r[1], x + rx + r[2], y + r[1] + r[3], usable ? Draw.TEXT : 0xFF5B677B);
        }
    }

    private void button(Gfx g, int x, int y, int w, String text, boolean usable, boolean main, int mx, int my) {
        boolean hover = usable && Control.inside(mx, my, x, y, w, 16);
        int fill = main ? hover ? 0xFF000000 | Colors.lerp(accent() & 0xFFFFFF, 0xFFFFFF, 0.25) : accent() : hover ? Draw.HOVER : Draw.CONTROL;
        Draw.box(g, x, y, w, 16, fill);
        Draw.centered(g, font, text, x, y + 4, w, !usable ? 0xFF5B677B : main ? Draw.on(fill) : Draw.TEXT);
        if (hover) {
            g.pointer();
        }
    }

    private void drawTip(Gfx g, int mx, int my) {
        Control owner = null;
        if (held == null && overContent(mx, my)) {
            for (Control c : controls) {
                if (c.tip != null && c.over(mx, my)) {
                    owner = c;
                }
            }
        }
        String text = owner == null ? null : owner.tip;
        if (held == null && overScope(mx, my)) {
            Config config = Config.get();
            text = Draw.tr(config.hasServerLook() ? "scope.tip.server" : "scope.tip.everywhere", serverName(config.server()));
        }
        long now = System.currentTimeMillis();
        if (owner != tipOwner || (text != null && !text.equals(tipText))) {
            tipOwner = owner;
            tipText = text;
            tipSince = now;
        }
        if (text == null || now - tipSince < 450) {
            return;
        }
        List<String> lines = Draw.wrap(font, text, 170);
        int w = 0;
        for (String line : lines) {
            w = Math.max(w, font.width(line));
        }
        w += 10;
        int h = lines.size() * 10 + 7;
        int x = Math.max(2, Math.min(mx + 10, width - w - 2));
        int y = my + 14 + h > height ? my - h - 4 : my + 14;
        g.raise();
        Draw.box(g, x - 1, y - 1, w + 2, h + 2, Draw.HOVER);
        Draw.box(g, x, y, w, h, 0xFF0D1119);
        for (int i = 0; i < lines.size(); i++) {
            Draw.text(g, font, lines.get(i), x + 5, y + 4 + i * 10, Draw.TEXT);
        }
    }

    /** Scrolls to a text field that was reached with the Tab key. */
    private void followFocus() {
        if (focused == seenFocus) {
            return;
        }
        seenFocus = focused;
        for (Control c : controls) {
            if (c instanceof Controls.TextField && ((Controls.TextField) c).box == focused) {
                lastField = (Controls.TextField) c;
                int view = contentBottom() - contentTop();
                if (c.contentY < scrollTarget) {
                    scrollTarget = clampScroll(c.contentY);
                } else if (c.contentY + c.h + 12 > scrollTarget + view) {
                    scrollTarget = clampScroll(c.contentY + c.h + 12 - view);
                }
            }
        }
    }

    // ---- input --------------------------------------------------------------------------------------------------

    /** Button 0 is the left one, 1 the right one. */
    public boolean mouseClicked(int mx, int my, int button, boolean shift) {
        boolean leftButton = button == 0;
        boolean rightButton = button == 1;
        if (!leftButton && !rightButton) {
            return false;
        }

        if (picker != null) {
            if (picker.overHex(mx, my)) {
                clickText(picker.hex, mx, my, shift);
            } else if (leftButton) {
                focus(null);
                if (picker.click(mx, my)) {
                    closePicker();
                }
            }
            return true;
        }

        place();
        if (overContent(mx, my)) {
            int[] bar = barThumb();
            if (leftButton && bar != null && Control.inside(mx, my, bar[0] - 3, bar[1], bar[2] + 5, bar[3])) {
                holdingBar = true;
                barGrab = my - bar[1];
                return true;
            }
            for (Control c : new ArrayList<>(controls)) {
                if (!c.over(mx, my)) {
                    continue;
                }
                if (c instanceof Controls.TextField) {
                    Controls.TextField field = (Controls.TextField) c;
                    if (field.overField(mx, my)) {
                        clickText(field.box, mx, my, shift);
                        return true;
                    }
                } else if (leftButton || c instanceof Controls.Slider) {
                    if (!(c instanceof Controls.Symbols)) {
                        focus(null);
                    }
                    held = c;
                    if (!c.click(mx, my, button)) {
                        held = null;
                    }
                    return true;
                }
                break;
            }
            focus(null);
            return true;
        }

        focus(null);
        if (!leftButton) {
            return false;
        }
        if (overSwitch(mx, my)) {
            Sounds.click();
            Config.get().enabled = !Config.get().enabled;
            changed();
            return true;
        }
        if (overCoffee(mx, my)) {
            Sounds.click();
            say(Draw.tr(Links.open(Links.SUPPORT) ? "message.browser" : "message.nobrowser"));
            return true;
        }
        for (Page p : Page.values()) {
            if (Control.inside(mx, my, left + 3, pageY(p.ordinal()), railW - 6, pageStep() - 1)) {
                Sounds.click();
                page = p;
                scroll = 0;
                scrollTarget = 0;
                rebuild();
                return true;
            }
        }
        if (overScope(mx, my)) {
            Sounds.click();
            switchScope();
            return true;
        }
        int y = buttonY();
        if (Control.inside(mx, my, left + 7, y, 20, 16)) {
            Sounds.click();
            undo();
        } else if (Control.inside(mx, my, left + 30, y, 20, 16)) {
            Sounds.click();
            redo();
        } else if (Control.inside(mx, my, left + 55, y, surpriseW(), 16)) {
            Sounds.click();
            surprise();
        } else if (Control.inside(mx, my, left + panelW - 75, y, 68, 16)) {
            Sounds.click();
            onClose();
        }
        return true;
    }

    private void clickText(TextBox box, int mx, int my, boolean shift) {
        focus(box);
        heldText = box;
        box.click(mx, my, shift);
    }

    public boolean mouseDragged(int mx, int my) {
        if (heldText != null) {
            heldText.drag(mx);
            return true;
        }
        if (picker != null) {
            picker.drag(mx, my);
        } else if (holdingBar) {
            int view = contentBottom() - contentTop() - 8;
            int total = contentH + 10;
            int range = contentBottom() - contentTop();
            int h = Math.max(16, view * range / total);
            scrollTarget = clampScroll((my - barGrab - contentTop() - 4) / (double) Math.max(1, view - h) * (total - range));
            scroll = scrollTarget;
        } else if (held != null) {
            held.drag(mx, my);
        }
        return true;
    }

    public boolean mouseReleased() {
        if (heldText != null) {
            heldText.release();
            heldText = null;
        }
        if (picker != null) {
            picker.release();
        }
        if (held != null) {
            held.release();
            held = null;
        }
        holdingBar = false;
        return true;
    }

    /** Positive is a turn of the wheel away from the user, in notches. */
    public boolean mouseScrolled(double vertical) {
        if (picker == null) {
            scrollTarget = clampScroll(scrollTarget - vertical * 26);
        }
        return true;
    }

    /**
     * Returns false when the menu has no use for the key. Escape then closes the menu as usual. Ctrl stands for Cmd on
     * a Mac.
     */
    public boolean keyPressed(Key key, boolean ctrl, boolean shift) {
        if (picker != null) {
            if (key == Key.ESCAPE || key == Key.ENTER) {
                closePicker();
                return true;
            }
        } else if (key == Key.ENTER && focused != null) {
            focus(null);
            return true;
        }
        if (ctrl && picker == null) {
            if (key == Key.Z) {
                if (shift) {
                    redo();
                } else {
                    undo();
                }
                return true;
            }
            if (key == Key.Y) {
                redo();
                return true;
            }
        }
        if (key == Key.TAB) {
            List<TextBox> boxes = boxes();
            if (!boxes.isEmpty()) {
                int at = boxes.indexOf(focused);
                int next = at < 0 ? (shift ? boxes.size() - 1 : 0) : (at + (shift ? boxes.size() - 1 : 1)) % boxes.size();
                focus(boxes.get(next));
            }
            return true;
        }
        if (focused != null && key != Key.ESCAPE) {
            boolean used = focused.keyPressed(key, ctrl, shift);
            reshapeIfNeeded();
            return used;
        }
        return false;
    }

    public void charTyped(int codePoint) {
        if (focused != null) {
            focused.charTyped(codePoint);
            reshapeIfNeeded();
        }
    }
}
