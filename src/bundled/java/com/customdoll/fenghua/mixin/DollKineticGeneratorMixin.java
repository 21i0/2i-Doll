package com.customdoll.fenghua.mixin;

import com.customdoll.fenghua.compat.DollKineticGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity", remap = false)
public abstract class DollKineticGeneratorMixin implements DollKineticGenerator {
    @Shadow public abstract void updateGeneratedRotation();

    @Override public void fenghua$updateRotation() { updateGeneratedRotation(); }
}
