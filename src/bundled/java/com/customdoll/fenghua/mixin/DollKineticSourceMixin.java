package com.customdoll.fenghua.mixin;

import com.customdoll.fenghua.compat.DollKineticSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.base.KineticBlockEntity", remap = false)
public abstract class DollKineticSourceMixin implements DollKineticSource {
    @Shadow public abstract boolean hasSource();

    @Override public boolean fenghua$hasSource() { return hasSource(); }
}
