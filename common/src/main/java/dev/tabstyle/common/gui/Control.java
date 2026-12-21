package dev.tabstyle.common.gui;

import dev.tabstyle.common.Gfx;


/** One row or tile in the scrolling part of the menu. */
abstract class Control {
    final Studio host;
    /** Position inside the scrolled content. */
    int contentY;
    /** Position on screen, refreshed before every draw and click. */
    int x;
    int y;
    int w;
    int h;
    String tip;

    Control(Studio host) {
        this.host = host;
    }

    /** Takes a width and answers with the height it needs. */
    abstract int layout(int width);

    /** Mouse coordinates are far off screen while something else is on top, so hover checks need no extra rule. */
    abstract void draw(Gfx g, int mx, int my);

    boolean click(int mx, int my, int button) {
        return false;
    }

    void drag(int mx, int my) {
    }

    void release() {
    }

    boolean over(int mx, int my) {
        return inside(mx, my, x, y, w, h);
    }

    static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    Control tip(String text) {
        this.tip = text;
        return this;
    }

    int labelWidth() {
        return Math.min(104, (int) (w * 0.36));
    }
}
