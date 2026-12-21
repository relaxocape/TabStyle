package dev.tabstyle.v1_21.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.tabstyle.v1_21.NameTags;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @ModifyReturnValue(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("RETURN"), require = 0)
    private boolean tabstyle$showOwnName(boolean original, LivingEntity entity) {
        return NameTags.shouldShow(original, entity);
    }
}
