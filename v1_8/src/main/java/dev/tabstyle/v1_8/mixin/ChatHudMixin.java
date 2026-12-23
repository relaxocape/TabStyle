package dev.tabstyle.v1_8.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tabstyle.v1_8.TabNames;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The chat draws its lines here. Wrapped rather than replaced, so that chat mods can hook the same call. */
@Mixin(ChatHud.class)
public abstract class ChatHudMixin {
    @WrapOperation(method = "render", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/font/TextRenderer;drawWithShadow(Ljava/lang/String;FFI)I"))
    private int tabstyle$draw(TextRenderer font, String text, float x, float y, int color, Operation<Integer> original) {
        ChatHud chat = (ChatHud) (Object) this;
        if (TabNames.drawChat(font, text, x, y, color, MathHelper.ceil(chat.getWidth() / chat.getChatScale()) + 4)) {
            return (int) x + font.getStringWidth(text) + 1;
        }
        return original.call(font, text, x, y, color);
    }
}
