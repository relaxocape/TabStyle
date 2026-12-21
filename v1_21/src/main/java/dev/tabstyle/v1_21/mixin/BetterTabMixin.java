package dev.tabstyle.v1_21.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.tabstyle.v1_21.TabNames;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Better Tab draws its own list and works out names itself. Skipped when the mod is not installed. */
@Pseudo
@Mixin(targets = "tab.bettertab.Tools", remap = false)
public abstract class BetterTabMixin {
    @ModifyReturnValue(method = "getPlayerName", at = @At("RETURN"), require = 0)
    private static Component tabstyle$restyle(Component original, PlayerInfo info) {
        return TabNames.restyle(original, info);
    }
}
