package dev.tabstyle.common;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Every Minecraft version has its own mixin config. Each config lists no mixins itself: this plugin hands them out,
 * and only for the version that is running. Mixins for other versions are never even read.
 */
public abstract class MixinGate implements IMixinConfigPlugin {
    private final GameVersion version;
    private final List<String> mixins;

    MixinGate(GameVersion version, String... mixins) {
        this.version = version;
        this.mixins = Collections.unmodifiableList(Arrays.asList(mixins));
    }

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return GameVersion.current() == version;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return GameVersion.current() == version ? mixins : null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    public static final class V1_8 extends MixinGate {
        public V1_8() {
            super(GameVersion.V1_8, "ChatHudMixin", "ClientPlayerEntityMixin", "EntityRendererMixin", "GameOptionsMixin",
                    "LivingEntityRendererMixin", "MinecraftClientMixin", "PlayerListHudMixin", "TextRendererAccess", "TextRendererMixin",
                    "TranslationStorageMixin");
        }
    }

    /** The same mixins as {@link V1_8}, in the package the build makes for Ornithe. */
    public static final class V1_8_ORNITHE extends MixinGate {
        public V1_8_ORNITHE() {
            super(GameVersion.V1_8_ORNITHE, "ChatHudMixin", "ClientPlayerEntityMixin", "EntityRendererMixin", "GameOptionsMixin",
                    "LivingEntityRendererMixin", "MinecraftClientMixin", "PlayerListHudMixin", "TextRendererAccess", "TextRendererMixin",
                    "TranslationStorageMixin");
        }
    }

    public static final class V1_21 extends MixinGate {
        public V1_21() {
            super(GameVersion.V1_21, "BetterTabMixin", "EntityRendererMixin", "GuiGraphicsMixin", "GuiMessageMixin",
                    "LivingEntityRendererMixin", "NameTagStorageMixin", "PlayerTabOverlayMixin",
                    "SubmitNodeCollectionMixin");
        }
    }

    public static final class V26 extends MixinGate {
        public V26() {
            super(GameVersion.V26, "BetterTabMixin", "EntityRendererMixin", "GuiGraphicsExtractorMixin", "GuiMessageMixin",
                    "LivingEntityRendererMixin", "PlayerTabOverlayMixin", "SubmitNodeCollectionMixin");
        }
    }
}
