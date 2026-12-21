package dev.tabstyle.v26.mixin;

import dev.tabstyle.v26.TabNames;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsExtractorMixin {
    /**
     * Adds background, outline and movement when our own text object is drawn. Optional (require = 0): should a future
     * version change this method, colours and formatting keep working and nothing crashes.
     */
    @Inject(method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void tabstyle$decorate(Font font, Component text, int x, int y, int color, boolean shadow, CallbackInfo ci) {
        if (TabNames.draw((GuiGraphicsExtractor) (Object) this, font, text, x, y, color, shadow)) {
            ci.cancel();
        }
    }
}
