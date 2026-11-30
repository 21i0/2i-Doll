package com.customdoll.fenghua.mixin;

import com.customdoll.fenghua.compat.DollHandCrank;
import com.customdoll.fenghua.compat.DollKineticGenerator;
import com.customdoll.fenghua.compat.DollKineticSource;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.crank.HandCrankBlockEntity", remap = false)
public abstract class DollHandCrankMixin implements DollHandCrank {
    @Shadow public int inUse;
    @Shadow public boolean backwards;
    @Shadow public abstract float getIndependentAngle(float partialTick);

    @Unique private UUID fenghua$worker;
    @Unique private int fenghua$rpm;
    @Unique private boolean fenghua$clientDriven;

    @Override
    public boolean fenghua$available(UUID worker) {
        return !((DollKineticSource) (Object) this).fenghua$hasSource()
                && (inUse == 0 || worker.equals(fenghua$worker));
    }

    @Override
    public boolean fenghua$turn(UUID worker, int rpm) {
        if (!fenghua$available(worker)) return false;
        boolean changed = inUse == 0 || rpm != fenghua$rpm;
        fenghua$worker = worker;
        fenghua$rpm = rpm;
        backwards = rpm < 0;
        inUse = 10;
        if (changed) fenghua$generator().fenghua$updateRotation();
        return true;
    }

    @Override
    public void fenghua$release(UUID worker) {
        if (!worker.equals(fenghua$worker)) return;
        // Leave Create's timer to clear its sequence context and stop the generator.
        inUse = Math.min(inUse, 1);
    }

    @Override
    public float fenghua$angle(float partialTick) {
        return getIndependentAngle(partialTick);
    }

    @Inject(method = "getGeneratedSpeed", at = @At("RETURN"), cancellable = true)
    private void fenghua$generatedSpeed(CallbackInfoReturnable<Float> result) {
        float speed = result.getReturnValueF();
        if (speed != 0 && fenghua$worker != null) {
            result.setReturnValue(Math.copySign(Math.abs(fenghua$rpm), speed));
        }
    }

    @Inject(method = "turn", at = @At("HEAD"))
    private void fenghua$beginManualTurn(boolean reverse, CallbackInfo callback) {
        if (fenghua$worker == null) return;
        // Starting from zero makes the native turn refresh the network even in the same direction.
        fenghua$worker = null;
        inUse = 0;
    }

    @Inject(method = "write", at = @At("RETURN"))
    private void fenghua$sendDriveStatus(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket,
                                        CallbackInfo callback) {
        if (clientPacket) tag.putBoolean("FenghuaDriving", inUse > 0 && fenghua$worker != null);
    }

    @Inject(method = "read", at = @At("RETURN"))
    private void fenghua$readDriveStatus(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket,
                                        CallbackInfo callback) {
        if (clientPacket) fenghua$clientDriven = tag.getBoolean("FenghuaDriving");
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void fenghua$keepCrankSoundActive(CallbackInfo callback) {
        if (fenghua$clientDriven) inUse = 10;
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void fenghua$expireWorker(CallbackInfo callback) {
        if (inUse == 0) fenghua$worker = null;
    }

    @Unique
    private DollKineticGenerator fenghua$generator() {
        return (DollKineticGenerator) (Object) this;
    }
}
