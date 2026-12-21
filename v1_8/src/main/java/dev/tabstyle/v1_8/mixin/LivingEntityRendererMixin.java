package dev.tabstyle.v1_8.mixin;

import dev.tabstyle.v1_8.NameTags;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(method = "hasLabel(Lnet/minecraft/entity/LivingEntity;)Z", at = @At("RETURN"), cancellable = true, require = 0)
    private void tabstyle$showOwnName(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        boolean shown = NameTags.shouldShow(cir.getReturnValueZ(), entity);
        if (shown != cir.getReturnValueZ()) {
            cir.setReturnValue(shown);
        }
    }

    // The name of a sneaking player is drawn right here instead of in the shared label code.
    @Inject(method = "method_10256", at = @At("HEAD"), require = 0)
    private void tabstyle$begin(LivingEntity entity, double x, double y, double z, CallbackInfo ci) {
        NameTags.begin(entity);
    }

    @Inject(method = "method_10256", at = @At("RETURN"), require = 0)
    private void tabstyle$end(LivingEntity entity, double x, double y, double z, CallbackInfo ci) {
        NameTags.end();
    }

    @Redirect(method = "method_10256", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/font/TextRenderer;getStringWidth(Ljava/lang/String;)I"))
    private int tabstyle$width(TextRenderer font, String text) {
        return NameTags.width(font, text);
    }

    @Redirect(method = "method_10256", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/font/TextRenderer;draw(Ljava/lang/String;III)I"))
    private int tabstyle$draw(TextRenderer font, String text, int x, int y, int color) {
        return NameTags.draw(font, text, x, y, color);
    }
}
