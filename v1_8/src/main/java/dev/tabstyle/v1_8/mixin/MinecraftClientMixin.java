package dev.tabstyle.v1_8.mixin;

import dev.tabstyle.v1_8.Start;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void tabstyle$tick(CallbackInfo ci) {
        Start.tick((MinecraftClient) (Object) this);
    }
}
