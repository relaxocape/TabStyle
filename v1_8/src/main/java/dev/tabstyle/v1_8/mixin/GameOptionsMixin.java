package dev.tabstyle.v1_8.mixin;

import dev.tabstyle.v1_8.Start;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

/** Adds the menu key to the controls, before the saved settings are read so that a changed key is kept. */
@Mixin(GameOptions.class)
public abstract class GameOptionsMixin {
    @Shadow
    public KeyBinding[] allKeys;

    @Inject(method = "<init>(Lnet/minecraft/client/MinecraftClient;Ljava/io/File;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/GameOptions;load()V"))
    private void tabstyle$addKey(CallbackInfo ci) {
        if (!Arrays.asList(allKeys).contains(Start.OPEN)) {
            KeyBinding[] keys = Arrays.copyOf(allKeys, allKeys.length + 1);
            keys[allKeys.length] = Start.OPEN;
            allKeys = keys;
        }
    }
}
