package de.lardtom.propwash.bp.audio;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public final class AudioMixinPlugin implements IMixinConfigPlugin {
    private static final String VANILLA = "de.lardtom.propwash.mixin.audio.PlayerListMixin";
    private static final String SABLE = "de.lardtom.propwash.mixin.audio.PlayerListSableMixin";
    private static final String SABLE_BROADCAST = "dev/ryanhcode/sable/mixin/plot/PlayerListMixin.class";
    private boolean sable;

    @Override
    public void onLoad(String mixinPackage) {
        sable = AudioMixinPlugin.class.getClassLoader().getResource(SABLE_BROADCAST) != null;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (VANILLA.equals(mixinClassName)) {
            return !sable;
        }
        if (SABLE.equals(mixinClassName)) {
            return sable;
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
