package dev.tabstyle.v1_8.mixin;

import dev.tabstyle.v1_8.NameTags;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The label above every entity. Only the own name is touched; for everything else the game's calls go through. */
// Late, so that this wraps around what other name tag mods do inside.
@Mixin(value = EntityRenderer.class, priority = 1500)
public abstract class EntityRendererMixin {
    @Inject(method = "renderLabelIfPresent", at = @At("HEAD"), require = 0)
    private void tabstyle$begin(Entity entity, String text, double x, double y, double z, int distance, CallbackInfo ci) {
        NameTags.begin(entity);
    }

    @Inject(method = "renderLabelIfPresent", at = @At("RETURN"), require = 0)
    private void tabstyle$end(Entity entity, String text, double x, double y, double z, int distance, CallbackInfo ci) {
        NameTags.end();
    }

    @Redirect(method = "renderLabelIfPresent", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/font/TextRenderer;getStringWidth(Ljava/lang/String;)I"))
    private int tabstyle$width(TextRenderer font, String text) {
        return NameTags.width(font, text);
    }

    @Redirect(method = "renderLabelIfPresent", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/font/TextRenderer;draw(Ljava/lang/String;III)I"))
    private int tabstyle$draw(TextRenderer font, String text, int x, int y, int color) {
        return NameTags.draw(font, text, x, y, color);
    }
}
