package dev.tabstyle.common.gui;

import dev.tabstyle.common.Gfx;
import dev.tabstyle.common.TabStyle;
import dev.tabstyle.common.TextMetrics;

import java.util.function.Consumer;

/** A one line text field that looks and behaves the same on every Minecraft version. */
final class TextBox {
    private final TextMetrics font;
    private String value = "";
    private int maxLength = 32;
    private int cursor;
    private int anchor;
    private int scrolled;
    private boolean focused;
    private long focusedAt;
    private String hint = "";
    private int hintColor = 0xFF6C7990;
    private int textColor = 0xFFFFFFFF;
    private Consumer<String> responder = t -> {
    };
    private boolean selecting;
    private long lastClick;
    int x;
    int y;
    int width = 50;

    TextBox(TextMetrics font) {
        this.font = font;
    }

    void setMaxLength(int max) {
        maxLength = max;
        if (value.length() > max) {
            set(value.substring(0, max));
        }
    }

    void setTextColor(int color) {
        textColor = color;
    }

    void setHint(String hint, int color) {
        this.hint = hint;
        this.hintColor = color;
    }

    void setResponder(Consumer<String> responder) {
        this.responder = responder;
    }

    String getValue() {
        return value;
    }

    void setValue(String text) {
        String clean = filter(text);
        if (clean.length() > maxLength) {
            clean = clean.substring(0, maxLength);
        }
        value = clean;
        cursor = anchor = value.length();
        responder.accept(value);
    }

    boolean isFocused() {
        return focused;
    }

    void setFocused(boolean focused) {
        if (focused && !this.focused) {
            focusedAt = System.currentTimeMillis();
        }
        this.focused = focused;
        if (!focused) {
            selecting = false;
        }
    }

    private static String filter(String text) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (allowed(c)) {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static boolean allowed(int c) {
        return c != '§' && c >= ' ' && c != 127;
    }

    private void set(String text) {
        value = text;
        cursor = Math.min(cursor, value.length());
        anchor = Math.min(anchor, value.length());
        responder.accept(value);
    }

    private int selStart() {
        return Math.min(cursor, anchor);
    }

    private int selEnd() {
        return Math.max(cursor, anchor);
    }

    private void insert(String text) {
        String clean = filter(text);
        int start = selStart();
        int end = selEnd();
        int room = maxLength - (value.length() - (end - start));
        if (room <= 0 && start == end) {
            return;
        }
        if (clean.length() > room) {
            clean = clean.substring(0, Math.max(0, room));
            if (!clean.isEmpty() && Character.isHighSurrogate(clean.charAt(clean.length() - 1))) {
                clean = clean.substring(0, clean.length() - 1);
            }
        }
        String next = value.substring(0, start) + clean + value.substring(end);
        cursor = anchor = start + clean.length();
        set(next);
    }

    private void erase(int towards) {
        if (cursor != anchor) {
            insert("");
            return;
        }
        int other = towards;
        if (other < 0 || other > value.length() || other == cursor) {
            return;
        }
        int start = Math.min(cursor, other);
        int end = Math.max(cursor, other);
        cursor = anchor = start;
        set(value.substring(0, start) + value.substring(end));
    }

    private int step(int from, int direction) {
        int at = from + direction;
        if (at < 0 || at > value.length()) {
            return from;
        }
        if (direction < 0 && at > 0 && Character.isLowSurrogate(value.charAt(at)) && Character.isHighSurrogate(value.charAt(at - 1))) {
            at--;
        } else if (direction > 0 && at < value.length() && Character.isLowSurrogate(value.charAt(at))
                && Character.isHighSurrogate(value.charAt(at - 1))) {
            at++;
        }
        return at;
    }

    private int word(int from, int direction) {
        int at = from;
        if (direction < 0) {
            while (at > 0 && value.charAt(at - 1) == ' ') {
                at--;
            }
            while (at > 0 && value.charAt(at - 1) != ' ') {
                at--;
            }
        } else {
            while (at < value.length() && value.charAt(at) != ' ') {
                at++;
            }
            while (at < value.length() && value.charAt(at) == ' ') {
                at++;
            }
        }
        return at;
    }

    private void move(int to, boolean extend) {
        cursor = Math.max(0, Math.min(value.length(), to));
        if (!extend) {
            anchor = cursor;
        }
        focusedAt = System.currentTimeMillis(); // keeps the cursor visible while moving
    }

    /** Returns true when the key was used. */
    boolean keyPressed(Key key, boolean ctrl, boolean shift) {
        if (!focused) {
            return false;
        }
        switch (key) {
            case BACKSPACE:
                erase(ctrl ? word(cursor, -1) : step(cursor, -1));
                return true;
            case DELETE:
                erase(ctrl ? word(cursor, 1) : step(cursor, 1));
                return true;
            case LEFT:
                move(ctrl ? word(cursor, -1) : cursor != anchor && !shift ? selStart() : step(cursor, -1), shift);
                return true;
            case RIGHT:
                move(ctrl ? word(cursor, 1) : cursor != anchor && !shift ? selEnd() : step(cursor, 1), shift);
                return true;
            case HOME:
                move(0, shift);
                return true;
            case END:
                move(value.length(), shift);
                return true;
            case A:
                if (ctrl) {
                    anchor = 0;
                    cursor = value.length();
                    return true;
                }
                return false;
            case C:
                if (ctrl) {
                    if (cursor != anchor) {
                        TabStyle.platform().setClipboard(value.substring(selStart(), selEnd()));
                    }
                    return true;
                }
                return false;
            case X:
                if (ctrl) {
                    if (cursor != anchor) {
                        TabStyle.platform().setClipboard(value.substring(selStart(), selEnd()));
                        insert("");
                    }
                    return true;
                }
                return false;
            case V:
                if (ctrl) {
                    String clip = TabStyle.platform().clipboard();
                    insert(clip == null ? "" : clip);
                    return true;
                }
                return false;
            default:
                return false;
        }
    }

    void charTyped(int codePoint) {
        if (focused && allowed(codePoint) && Character.isValidCodePoint(codePoint)) {
            insert(new String(Character.toChars(codePoint)));
        }
    }

    private int indexAt(int mx) {
        String shown = value.substring(scrolled);
        int rel = mx - x;
        int best = scrolled;
        for (int i = 0; i <= shown.length(); i++) {
            if (i > 0 && Character.isLowSurrogate(shown.charAt(i - 1))) {
                continue;
            }
            int w = font.width(shown.substring(0, i));
            if (w > rel) {
                int prev = i == 0 ? 0 : font.width(shown.substring(0, step(scrolled + i, -1) - scrolled));
                return rel - prev < w - rel ? step(scrolled + i, -1) : scrolled + i;
            }
            best = scrolled + i;
        }
        return best;
    }

    void click(int mx, int my, boolean shift) {
        setFocused(true);
        long now = System.currentTimeMillis();
        int at = indexAt(mx);
        if (now - lastClick < 250 && !shift) {
            anchor = word(Math.min(at + 1, value.length()), -1);
            cursor = word(at, 1);
            while (cursor > anchor && value.charAt(cursor - 1) == ' ') {
                cursor--;
            }
            selecting = false;
        } else {
            move(at, shift);
            selecting = true;
        }
        lastClick = now;
    }

    void drag(int mx) {
        if (selecting) {
            cursor = indexAt(mx);
        }
    }

    void release() {
        selecting = false;
    }

    void draw(Gfx g) {
        // Keep the cursor inside the visible part.
        if (scrolled > value.length()) {
            scrolled = value.length();
        }
        if (cursor < scrolled) {
            scrolled = cursor;
        }
        while (scrolled < cursor && font.width(value.substring(scrolled, cursor)) > width) {
            scrolled = step(scrolled, 1);
        }
        String shown = value.substring(scrolled);
        int end = shown.length();
        while (end > 0 && font.width(shown.substring(0, end)) > width) {
            end = step(scrolled + end, -1) - scrolled;
        }
        shown = shown.substring(0, end);

        if (value.isEmpty() && !focused) {
            g.text(cut(hint), x, y, hintColor);
            return;
        }
        int a = Math.max(selStart(), scrolled) - scrolled;
        int b = Math.min(selEnd(), scrolled + shown.length()) - scrolled;
        if (focused && a < b) {
            int sx0 = x + font.width(shown.substring(0, a));
            int sx1 = x + font.width(shown.substring(0, b));
            g.fill(sx0, y - 1, sx1, y + 9, 0xFF3D6BD6);
        }
        g.text(shown, x, y, textColor);
        if (focused && (System.currentTimeMillis() - focusedAt) / 500 % 2 == 0) {
            int c = Math.max(0, Math.min(shown.length(), cursor - scrolled));
            int cx = x + font.width(shown.substring(0, c));
            g.fill(cx, y - 1, cx + 1, y + 9, 0xFFD0D0D0);
        }
    }

    private String cut(String text) {
        if (font.width(text) <= width) {
            return text;
        }
        int end = text.length();
        while (end > 0 && font.width(text.substring(0, end)) > width) {
            end--;
        }
        return text.substring(0, end);
    }
}
