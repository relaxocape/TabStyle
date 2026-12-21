package dev.tabstyle.common.gui;

import dev.tabstyle.common.Clock;
import dev.tabstyle.common.Gfx;
import dev.tabstyle.common.Names;
import dev.tabstyle.common.TextMetrics;
import dev.tabstyle.common.Config;
import dev.tabstyle.common.NameRenderer;
import dev.tabstyle.core.Composer;
import dev.tabstyle.core.Glyph;
import dev.tabstyle.core.NameStyle;

import java.util.List;

/** A small copy of the real tab list, drawn with the same code the game uses, in front of an evening sky. */
final class PreviewPane {
    private static final String[] OTHERS = {"Alex", "Sunny_Fox"};

    private PreviewPane() {
    }

    static void draw(Gfx g, Studio host, int x, int y, int w, int h) {
        TextMetrics font = host.font();
        g.scissor(x, y, x + w, y + h);
        g.fillGradient(x, y, x + w, y + h, 0xFF27406E, 0xFFB98A8E);

        Config config = Config.get();
        NameStyle style = Names.effective(config);
        double time = Clock.now();
        List<Glyph> glyphs = config.enabled
                ? Composer.compose(style, host.username(), time, false)
                : Composer.compose(new NameStyle(), host.username(), time, false);
        NameStyle used = config.enabled ? style : new NameStyle();

        int rowW = Math.max(96, 9 + font.width(glyphs) + 15);
        for (String other : OTHERS) {
            rowW = Math.max(rowW, 9 + font.width(other) + 15);
        }
        // Twice the size of the real list. In low windows the neighbours are cut off above and below, never the own name.
        float scale = Math.min(2, (w - 12) / (float) (rowW + 2));
        g.push();
        g.translate(x + (w - (rowW + 2) * scale) / 2f, y + (h - 28 * scale) / 2f);
        g.scale(scale, scale);
        g.fill(0, 0, rowW + 2, 28, 0x80000000);
        for (int row = 0; row < 3; row++) {
            int ry = 1 + row * 9;
            g.fill(1, ry, 1 + rowW, ry + 8, 0x20FFFFFF);
        }
        for (int row = 0; row < 3; row++) {
            int ry = 1 + row * 9;
            boolean mine = row == 1;
            face(g, 1, ry, row, mine);
            if (mine) {
                NameRenderer.draw(g, glyphs, used, 10, ry, 255, time, true);
            } else {
                g.glyphs(java.util.Collections.singletonList(new Glyph(OTHERS[row / 2], 0xFFFFFF, false, false, false, false,
                        false, NameStyle.Typeface.DEFAULT)), 10, ry, 0xFFFFFFFF, true);
            }
            for (int bar = 0; bar < 5; bar++) {
                int bx = 1 + rowW - 11 + bar * 2;
                g.fill(bx, ry + 6 - bar, bx + 1, ry + 7, 0xFF2BE05A);
            }
        }
        g.pop();
        g.endScissor();
    }

    private static void face(Gfx g, int x, int y, int row, boolean mine) {
        if (mine && g.ownFace(x, y, 8)) {
            return;
        }
        // Simple stand-in heads for the title screen and for the made-up neighbours.
        int hair = new int[]{0xFFD98C3F, 0xFF4B3422, 0xFF7A4FC2}[row];
        int skin = new int[]{0xFFF2C9A1, 0xFFC68E69, 0xFFE7B48C}[row];
        g.fill(x, y, x + 8, y + 8, skin);
        g.fill(x, y, x + 8, y + 2, hair);
        g.fill(x, y + 2, x + 1, y + 4, hair);
        g.fill(x + 7, y + 2, x + 8, y + 4, hair);
        g.fill(x + 1, y + 4, x + 3, y + 5, 0xFFFFFFFF);
        g.fill(x + 5, y + 4, x + 7, y + 5, 0xFFFFFFFF);
        g.fill(x + 2, y + 4, x + 3, y + 5, 0xFF2D3A66);
        g.fill(x + 5, y + 4, x + 6, y + 5, 0xFF2D3A66);
        g.fill(x + 3, y + 6, x + 5, y + 7, 0xFF9A5A44);
    }
}
