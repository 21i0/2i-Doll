package com.customdoll.fenghua.mixin;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class FenghuaMixinPlugin implements IMixinConfigPlugin {
    @Override
    public List<String> getMixins() {
        var loading = FMLLoader.getLoadingModList();
        if (loading != null && loading.getMods().stream().anyMatch(mod -> mod.getModId().equals("create"))) {
            return List.of("DollKineticSourceMixin", "DollKineticGeneratorMixin", "DollHandCrankMixin");
        }
        return List.of();
    }

    @Override public boolean shouldApplyMixin(String target, String mixin) { return true; }

    @Override public void onLoad(String mixinPackage) { }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> own, Set<String> other) { }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) { }
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) { }
}
