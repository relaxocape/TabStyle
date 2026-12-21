package dev.tabstyle.v1_8.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tabstyle.v1_8.TabNames;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Applied before other mods (default priority 1000), so the name is styled first and mods that add text around it,
 * such as HyInfo with Hypixel stats, add it around the styled name. TabNames finds the name inside their text.
 */
@Mixin(value = PlayerListHud.class, priority = 500)
public abstract class PlayerListHudMixin {
    /**
     * The one method that decides which text an entry shows. This changes the result without cancelling: a cancelled
     * callback here returns at once and skips every mod applied after it, which then could not add its text.
     */
    @ModifyReturnValue(method = "getPlayerName", at = @At("RETURN"))
    private String tabstyle$restyle(String original, @Local(argsOnly = true) PlayerListEntry entry) {
        return TabNames.restyle(original, entry);
    }

    /**
     * Draws the design where the list draws our text. Every other text goes through unchanged. This is the main way
     * in: in OneClient the font's own drawing is bypassed by other mods, so the hook in TextRendererMixin is only for
     * mods that draw the tab list without this call.
     */
    @Redirect(method = "render", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/font/TextRenderer;drawWithShadow(Ljava/lang/String;FFI)I"))
    private int tabstyle$draw(TextRenderer font, String text, float x, float y, int color) {
        if (TabNames.draw(font, text, x, y, color, true)) {
            return (int) x + font.getStringWidth(text) + 1;
        }
        return font.drawWithShadow(text, x, y, color);
    }
}
