package dev.tabstyle.v1_21.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.tabstyle.v1_21.NameTags;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Late, so that what other mods add to the name is kept around the design.
@Mixin(value = EntityRenderer.class, priority = 1500)
public abstract class EntityRendererMixin {
    @ModifyReturnValue(method = "getNameTag", at = @At("RETURN"), require = 0)
    private Component tabstyle$restyle(Component original, Entity entity) {
        return NameTags.restyle(original, entity);
    }
}
