package dev.tabstyle.v26;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.tabstyle.common.Config;
import dev.tabstyle.common.Names;
import dev.tabstyle.core.NameStyle;
import dev.tabstyle.core.Text;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

/**
 * The names above the heads of players with a design. Built to share the place with other name tag mods: the game and those mods draw their
 * tag as always, with their background, size and rules for hiding it, only the letters are left blank. The designed
 * name then goes on top, at exactly the position that came out of all of that.
 */
public final class NameTags {
    private static final int SEE_THROUGH_ALPHA = 0x80;
    private static Matrix4f drawnAt;
    private static boolean capturing;
    private static int checkedAt = -100;
    private static boolean serverTag;

    private NameTags() {
    }

    /** Minecraft never shows the own name. This does, unless the server already floats one there itself. */
    public static boolean shouldShow(boolean original, Entity entity) {
        Config config = Config.get();
        Minecraft mc = Minecraft.getInstance();
        if (original || !config.enabled || !config.nameTag || entity != mc.player) {
            return original;
        }
        Screen screen = mc.gui.screen();
        if (entity.isInvisible() || screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen) {
            return false;
        }
        // Looking around the head for other tags twice a second is plenty.
        if (Math.abs(entity.tickCount - checkedAt) >= 10) {
            checkedAt = entity.tickCount;
            serverTag = hasServerTag(entity);
        }
        return !serverTag;
    }

    public static Component restyle(Component original, Entity entity) {
        if (original == null || !Config.get().nameTag || !(entity instanceof Player)) {
            return original;
        }
        return TabNames.restyleTag(original, entity.getUUID(), entity.getScoreboardName());
    }

    /** Some servers hang the name on a separate entity above the player. A second name would overlap it. */
    private static boolean hasServerTag(Entity player) {
        double x = player.getX();
        double y = player.getY() + player.getBbHeight();
        double z = player.getZ();
        AABB box = new AABB(x - 0.75, y - 0.9, z - 0.75, x + 0.75, y + 1.25, z + 0.75);
        String name = player.getScoreboardName();
        return !player.level().getEntities(player, box, other -> {
            Component text = null;
            if (other instanceof Display.TextDisplay display) {
                Display.TextDisplay.TextRenderState state = display.textRenderState();
                text = state == null ? null : state.text();
            } else if (other instanceof ArmorStand && other.isCustomNameVisible()) {
                text = other.getCustomName();
            }
            return text != null && text.getString().contains(name);
        }).isEmpty();
    }

    /** Draws one name tag through the original code. */
    public interface Original {
        void draw(Component name);
    }

    public static void submit(OrderedSubmitNodeCollector collector, PoseStack pose, int offset, Component name,
                              boolean seeThrough, int light, Original original) {
        Names.Plate<Component> plate = TabNames.find(name);
        if (plate == null || capturing) {
            original.draw(name);
            return;
        }
        Font font = Minecraft.getInstance().font;
        int width = font.width(name);
        drawnAt = null;
        capturing = true;
        try {
            original.draw(blank(width));
        } finally {
            capturing = false;
        }
        Matrix4f at = drawnAt;
        drawnAt = null;
        if (at == null) {
            // Nothing was drawn. Either another mod hides or replaces the tag, then this does nothing as well, or this
            // Minecraft version works differently, then the plain coloured name appears.
            original.draw(name);
            return;
        }
        pose.pushPose();
        try {
            pose.last().pose().set(at);
            int x = -width / 2;
            int y = Math.round(Compat.nameTagHeight(offset));
            if (seeThrough) {
                // Faint pass for when something is in the way, like every other name tag. It is also drawn last, which
                // brings the colours back that the game's own background would otherwise tint.
                boolean lettersOnly = plate.style.outline || plate.style.shadow == NameStyle.Shadow.COLORED;
                TabNames.draw(new WorldCanvas(collector, pose, Font.DisplayMode.SEE_THROUGH, light, lettersOnly), plate, x, y,
                        (SEE_THROUGH_ALPHA << 24) | 0xFFFFFF, false);
            }
            int alpha = seeThrough ? 255 : SEE_THROUGH_ALPHA; // sneaking players have a faint tag
            TabNames.draw(new WorldCanvas(collector, pose, Font.DisplayMode.NORMAL, light, false), plate, x, y,
                    (alpha << 24) | 0xFFFFFF, false);
        } catch (RuntimeException | LinkageError e) {
            TabNames.turnOff(e);
        } finally {
            pose.popPose();
        }
    }

    /** Called right after the game placed and scaled the tag, including what other mods changed about that. */
    public static void capture(PoseStack pose) {
        if (capturing) {
            drawnAt = new Matrix4f(pose.last().pose());
        }
    }

    /** Spaces of the same total width: a normal one takes 4 pixels, a bold one 5. */
    private static Component blank(int width) {
        int bold = width % 4;
        int normal = Math.max(0, (width - bold * 5) / 4);
        MutableComponent out = Component.literal(Text.repeat(" ", normal));
        return bold == 0 ? out : out.append(Component.literal(Text.repeat(" ", bold)).setStyle(Style.EMPTY.withBold(true)));
    }
}
