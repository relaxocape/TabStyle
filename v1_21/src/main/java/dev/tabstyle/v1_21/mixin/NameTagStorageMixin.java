package dev.tabstyle.v1_21.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.tabstyle.v1_21.NameTags;
import net.minecraft.client.renderer.feature.NameTagFeatureRenderer;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// In 1.21.11 the tag is placed and scaled here, one step after SubmitNodeCollection.submitNameTag.
@Mixin(NameTagFeatureRenderer.Storage.class)
public abstract class NameTagStorageMixin {
    @Inject(method = "add", require = 0,
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V", shift = At.Shift.AFTER))
    private void tabstyle$rememberPlace(PoseStack pose, Vec3 attachment, int offset, Component name, boolean seeThrough, int light,
                                        double distance, CameraRenderState camera, CallbackInfo ci) {
        NameTags.capture(pose);
    }
}
