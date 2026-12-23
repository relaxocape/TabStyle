package dev.tabstyle.v26.mixin;

import dev.tabstyle.v26.TabNames;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * A chat message is turned into lines here, once when it arrives and again when the chat changes size. Only these lines
 * get the design. The message itself, its signature and the log keep the real text.
 */
@Mixin(GuiMessage.class)
public abstract class GuiMessageMixin {
    @ModifyArg(method = "splitLines", index = 0, require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/ComponentRenderUtils;wrapComponents(Lnet/minecraft/network/chat/FormattedText;ILnet/minecraft/client/gui/Font;)Ljava/util/List;"))
    private FormattedText tabstyle$restyle(FormattedText message) {
        return message instanceof Component text ? TabNames.restyleChat(text) : message;
    }
}
