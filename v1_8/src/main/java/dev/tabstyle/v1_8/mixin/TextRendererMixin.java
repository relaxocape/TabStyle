package dev.tabstyle.v1_8.mixin;

import dev.tabstyle.v1_8.TabNames;
import net.minecraft.client.font.TextRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every text of the game ends up here. When it is the styled own name, the design is drawn instead. This has to run
 * before mods that record text for drawing it later, like VanillaHUD, so they record the design's parts, each in its
 * exact colour, and not the stand-in text with its 16 colours. Mixins with a higher priority are applied later, and an
 * injection at HEAD that is applied later lands in front of the earlier ones, so a high priority runs first here.
 */
@Mixin(value = TextRenderer.class, priority = 2000)
public abstract class TextRendererMixin {
    @Inject(method = "draw(Ljava/lang/String;FFIZ)I", at = @At("HEAD"), cancellable = true)
    private void tabstyle$drawDesign(String text, float x, float y, int color, boolean shadow,
                                     CallbackInfoReturnable<Integer> cir) {
        TextRenderer font = (TextRenderer) (Object) this;
        if (TabNames.draw(font, text, x, y, color, shadow)) {
            cir.setReturnValue((int) x + font.getStringWidth(text) + (shadow ? 1 : 0));
        }
    }
}
