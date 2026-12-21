package dev.tabstyle.v26.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.tabstyle.v26.NameTags;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Late, so that this wraps around what other name tag mods do inside.
@Mixin(value = SubmitNodeCollection.class, priority = 1500)
public abstract class SubmitNodeCollectionMixin {
    @WrapMethod(method = "submitNameTag", require = 0)
    private void tabstyle$drawDesign(PoseStack pose, Vec3 attachment, int offset, Component name, boolean seeThrough, int light,
                                     CameraRenderState camera, Operation<Void> original) {
        NameTags.submit((OrderedSubmitNodeCollector) (Object) this, pose, offset, name, seeThrough, light,
                text -> original.call(pose, attachment, offset, text, seeThrough, light, camera));
    }

    @Inject(method = "submitNameTag", require = 0,
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V", shift = At.Shift.AFTER))
    private void tabstyle$rememberPlace(PoseStack pose, Vec3 attachment, int offset, Component name, boolean seeThrough, int light,
                                        CameraRenderState camera, CallbackInfo ci) {
        NameTags.capture(pose);
    }
}
