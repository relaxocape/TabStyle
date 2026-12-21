package dev.tabstyle.v1_8.mixin;

import dev.tabstyle.common.Lang;
import net.minecraft.client.resource.language.TranslationStorage;
import net.minecraft.resource.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 1.8.9 does not read language files of mods, so the names in the controls menu are added here. */
@Mixin(TranslationStorage.class)
public abstract class TranslationStorageMixin {
    @Shadow
    Map<String, String> translations;

    @Inject(method = "load(Lnet/minecraft/resource/ResourceManager;Ljava/util/List;)V", at = @At("TAIL"))
    private void tabstyle$addTexts(ResourceManager manager, List<String> languages, CallbackInfo ci) {
        // The list goes from the fallback to the chosen language, so later ones win.
        putAll(Lang.file("en_us"));
        for (String language : languages) {
            putAll(Lang.file(language.toLowerCase(Locale.ROOT)));
        }
    }

    private void putAll(Map<String, String> texts) {
        for (Map.Entry<String, String> e : texts.entrySet()) {
            if (e.getKey().startsWith("key.")) {
                translations.put(e.getKey(), e.getValue());
            }
        }
    }
}
