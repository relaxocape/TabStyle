package dev.tabstyle.v1_8.mixin;

import dev.tabstyle.v1_8.Start;
import net.minecraft.entity.player.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.8.9 has no commands on the client side, so /tabstyle is caught before it goes to the server. */
@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin {
    @Inject(method = "sendChatMessage", at = @At("HEAD"), cancellable = true)
    private void tabstyle$command(String message, CallbackInfo ci) {
        if (message != null && message.trim().equalsIgnoreCase("/tabstyle")) {
            Start.requestOpen();
            ci.cancel();
        }
    }
}
