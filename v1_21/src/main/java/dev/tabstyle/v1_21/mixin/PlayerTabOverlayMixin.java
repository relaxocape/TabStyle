package dev.tabstyle.v1_21.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.tabstyle.v1_21.TabNames;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Runs after other mods (default priority 1000), so badges they add are kept around the styled name.
@Mixin(value = PlayerTabOverlay.class, priority = 1500)
public abstract class PlayerTabOverlayMixin {
    /** The one method that decides which text an entry shows. Adding to its result leaves room for other mods. */
    @ModifyReturnValue(method = "getNameForDisplay", at = @At("RETURN"))
    private Component tabstyle$restyle(Component original, PlayerInfo info) {
        return TabNames.restyle(original, info);
    }
}
