package dev.tabstyle.v1_8.mixin;

import net.minecraft.client.font.TextRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The font's own drawing steps, for drawing text that other mods must not record (see VanillaHud). */
@Mixin(TextRenderer.class)
public interface TextRendererAccess {
    @Invoker("resetState")
    void tabstyle$resetState();

    @Invoker("drawLayer")
    int tabstyle$drawLayer(String text, float x, float y, int color, boolean shadow);
}
