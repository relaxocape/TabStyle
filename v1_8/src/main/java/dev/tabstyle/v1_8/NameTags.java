package dev.tabstyle.v1_8;

import dev.tabstyle.common.Config;
import dev.tabstyle.common.Names;
import dev.tabstyle.core.NameFinder;
import dev.tabstyle.core.NameStyle;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;

import java.util.List;

/**
 * The names above the heads of players with a design. The game draws the tag as always, with its background and its rules for hiding it;
 * only the text is swapped for the design, at exactly the place the game chose.
 */
public final class NameTags {
    private static int checkedAt = -100;
    private static boolean serverTag;

    /** The player whose tag is being drawn right now. */
    private static PlayerEntity current;
    private static String label;
    private static Names.Plate<String> plate;

    private NameTags() {
    }

    /** Minecraft never shows the own name. This does, unless the server already floats one there itself. */
    public static boolean shouldShow(boolean original, LivingEntity entity) {
        Config config = Config.get();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (original || !config.enabled || !config.nameTag || entity != mc.player) {
            return original;
        }
        Screen screen = mc.currentScreen;
        if (!MinecraftClient.isHudEnabled() || entity.isInvisible() || entity.rider != null || screen instanceof InventoryScreen) {
            return false;
        }
        // Looking around the head for other tags twice a second is plenty.
        if (Math.abs(entity.ticksAlive - checkedAt) >= 10) {
            checkedAt = entity.ticksAlive;
            serverTag = hasServerTag(entity);
        }
        return !serverTag;
    }

    /** Some servers hang the name on an armor stand above the player. A second name would overlap it. */
    private static boolean hasServerTag(Entity player) {
        double x = player.x;
        double y = player.y + player.height;
        double z = player.z;
        Box box = new Box(x - 0.75, y - 0.9, z - 0.75, x + 0.75, y + 1.25, z + 0.75);
        String name = player.getName() == null ? "" : net.minecraft.util.Formatting.strip(player.getName().asFormattedString());
        List<Entity> near = player.world.getEntitiesIn(player, box);
        for (Entity other : near) {
            if (other instanceof ArmorStandEntity && other.isCustomNameVisible() && other.getCustomName() != null
                    && Texts.strip(other.getCustomName()).contains(name)) {
                return true;
            }
        }
        return false;
    }

    public static void begin(Entity entity) {
        current = entity instanceof PlayerEntity && Config.get().nameTag ? (PlayerEntity) entity : null;
        label = null;
        plate = null;
    }

    public static void end() {
        current = null;
        label = null;
        plate = null;
    }

    private static Names.Plate<String> plateFor(String text) {
        if (current == null || text == null) {
            return null;
        }
        if (!text.equals(label)) {
            label = text;
            String username = current.getGameProfile().getName();
            // Only the line with the name. With a score below the name (like health on some servers), the game draws
            // a second label for the score, which must stay as it is.
            plate = isNameLine(text, username) ? TabNames.restyleTag(text, current.getUuid(), username) : null;
        }
        return plate;
    }

    private static boolean isNameLine(String text, String username) {
        if (current.getName() != null && text.equals(current.getName().asFormattedString())) {
            return true;
        }
        return NameFinder.find(Texts.strip(text), username) >= 0;
    }

    /** Stands in for the game's width measurement, so that the background fits the design. */
    public static int width(TextRenderer font, String text) {
        Names.Plate<String> p = plateFor(text);
        return p == null ? font.getStringWidth(text) : TabNames.width(font, p);
    }

    /** Stands in for the game's text drawing. */
    public static int draw(TextRenderer font, String text, int x, int y, int color) {
        Names.Plate<String> p = plateFor(text);
        if (p == null) {
            return font.draw(text, x, y, color);
        }
        try {
            int alpha = color >>> 24;
            boolean faint = alpha != 0 && alpha < 255;
            boolean lettersOnly = faint && (p.style.outline || p.style.shadow == NameStyle.Shadow.COLORED);
            TabNames.draw(new WorldCanvas(font, faint, lettersOnly), font, p, x, y, color, false);
        } catch (RuntimeException | LinkageError e) {
            Names.turnOff(e);
            return font.draw(text, x, y, color);
        }
        return x + TabNames.width(font, p);
    }
}
