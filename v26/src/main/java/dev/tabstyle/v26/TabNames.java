package dev.tabstyle.v26;

import dev.tabstyle.common.Clock;
import dev.tabstyle.common.Config;
import dev.tabstyle.common.NameRenderer;
import dev.tabstyle.common.Names;
import dev.tabstyle.common.TabStyle;
import dev.tabstyle.core.Composer;
import dev.tabstyle.core.Text;
import dev.tabstyle.core.Glyph;
import dev.tabstyle.core.NameFinder;
import dev.tabstyle.core.NameStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.level.GameType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Connects the style to the tab list. Two steps, so that it works with every mod that draws the vanilla list:
 * the name's text is replaced where the list asks for it, and the parts text cannot express (background, outline,
 * movement) are added when exactly that text object is drawn. Player data itself is never changed, so mods that
 * read the tab list still see the real names.
 */
public final class TabNames {

    private static final class Run {
        final String text;
        final Style style;

        Run(String text, Style style) {
            this.text = text;
            this.style = style;
        }
    }

    private static final Names.Recent<Component> RECENT = new Names.Recent<>();

    private TabNames() {
    }

    public static Component restyle(Component original, PlayerInfo info) {
        Config config = Config.get();
        if (!config.enabled || original == null || info == null || Names.failed()) {
            return original;
        }
        try {
            Minecraft mc = Minecraft.getInstance();
            UUID self = mc.player != null ? mc.player.getUUID() : mc.getUser().getProfileId();
            boolean mine = self.equals(info.getProfile().id());
            return restyle(config, original, mine ? info.getProfile().name() : mc.getUser().getName(), mine,
                    mine && info.getGameMode() == GameType.SPECTATOR);
        } catch (RuntimeException | LinkageError e) {
            turnOff(e);
            return original;
        }
    }

    /** The same for the name above the own head. */
    static Component restyleOwnTag(Component original, String username) {
        Config config = Config.get();
        if (!config.enabled || Names.failed()) {
            return original;
        }
        try {
            return restyle(config, original, username, true, false);
        } catch (RuntimeException | LinkageError e) {
            turnOff(e);
            return original;
        }
    }

    static void turnOff(Throwable reason) {
        Names.turnOff(reason);
    }

    private static Component restyle(Config config, Component original, String username, boolean mine, boolean spectator) {
        if (!mine && !config.findInCustomLists) {
            return original;
        }

        Component before = Component.empty();
        Component after = Component.empty();
        if (!mine || config.keepServerText) {
            String text = original.getString();
            int at = NameFinder.find(text, username);
            if (at < 0) {
                if (!mine || Text.isBlank(text)) {
                    return original;
                }
                // The server shows something else entirely, such as a nickname. Style the whole entry then.
            } else {
                List<Run> runs = flatten(original);
                before = slice(runs, 0, at);
                after = slice(runs, at + username.length(), text.length());
            }
        }

        NameStyle style = Names.effective(config);
        double time = Clock.now();
        List<Glyph> glyphs = Composer.compose(style, username, time, spectator);
        MutableComponent full = Component.empty().append(before).append(Texts.toComponent(glyphs)).append(after);
        if (style.needsCustomDrawing()) {
            RECENT.add(new Names.Plate<>(full, before, glyphs, after, style, time));
        }
        return full;
    }

    /** Called for every component drawn in the GUI, so the common case must be nearly free. */
    public static boolean draw(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int color, boolean shadow) {
        Names.Plate<Component> plate = find(text);
        if (plate == null) {
            return false;
        }
        try {
            draw(new ScreenGfx(graphics, font), plate, x, y, color, shadow);
            return true;
        } catch (RuntimeException | LinkageError e) {
            turnOff(e);
            return false;
        }
    }

    static void draw(ModernCanvas canvas, Names.Plate<Component> plate, int x, int y, int color, boolean shadow) {
        Font font = Minecraft.getInstance().font;
        int styledX = x;
        if (!plate.before.getString().isEmpty()) {
            styledX += font.width(plate.before);
        }
        int width = NameRenderer.draw(canvas, TabStyle.platform().metrics(), plate.glyphs, plate.style, styledX, y, color >>> 24, plate.time, shadow);
        if (styledX != x) {
            canvas.text(ModernCanvas.Layer.TEXT, plate.before, x, y, color, shadow);
        }
        if (!plate.after.getString().isEmpty()) {
            canvas.text(ModernCanvas.Layer.TEXT, plate.after, styledX + width, y, color, shadow);
        }
    }

    /** The finished name behind a text object, or null when the text is not ours or plain drawing is the better choice. */
    static Names.Plate<Component> find(Component text) {
        // Ours always have three parts, which rules out nearly every other text at once. It also covers the case that
        // another mod appended something to ours: plain drawing then shows all of it.
        if (Names.failed() || text == null || text.getSiblings().size() != 3) {
            return null;
        }
        return RECENT.find(text);
    }

    private static List<Run> flatten(Component component) {
        List<Run> runs = new ArrayList<>();
        Compat.visit(component, (style, text) -> {
            runs.add(new Run(text, style));
            return Optional.empty();
        });
        return runs;
    }

    private static Component slice(List<Run> runs, int from, int to) {
        MutableComponent out = Component.empty();
        int pos = 0;
        for (Run run : runs) {
            int start = Math.max(from, pos);
            int end = Math.min(to, pos + run.text.length());
            if (start < end) {
                out.append(Component.literal(run.text.substring(start - pos, end - pos)).setStyle(run.style));
            }
            pos += run.text.length();
        }
        return out;
    }
}
