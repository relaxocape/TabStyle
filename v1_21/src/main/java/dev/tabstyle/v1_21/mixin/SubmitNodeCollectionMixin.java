package dev.tabstyle.v1_21.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.tabstyle.v1_21.NameTags;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;

// Late, so that this wraps around what other name tag mods do inside.
@Mixin(value = SubmitNodeCollection.class, priority = 1500)
public abstract class SubmitNodeCollectionMixin {
    @WrapMethod(method = "submitNameTag", require = 0)
    private void tabstyle$drawDesign(PoseStack pose, Vec3 attachment, int offset, Component name, boolean seeThrough, int light,
                                     double distance, CameraRenderState camera, Operation<Void> original) {
        NameTags.submit((OrderedSubmitNodeCollector) (Object) this, pose, offset, name, seeThrough, light,
                text -> original.call(pose, attachment, offset, text, seeThrough, light, distance, camera));
    }

}
