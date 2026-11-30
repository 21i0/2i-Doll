package com.twoi.combatdoll.mixin;

import com.twoi.combatdoll.companion.network.Network;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.sorrowmist.useless.stretcher.network.Network", remap = false)
public abstract class StretcherRecallMixin {
    @Unique
    private static final ResourceLocation twoi$LEGACY_STARFIELD =
            ResourceLocation.fromNamespaceAndPath("useless_stretcher", "two_i_starfield");

    @Inject(method = "handleTwoIDollRemoteReclaim(Lnet/neoforged/neoforge/network/handling/IPayloadContext;)V",
            at = @At("HEAD"), cancellable = true)
    private static void twoi$recallStandaloneDoll(IPayloadContext context, CallbackInfo callback) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        // Stretcher owns the return destination and companions for its starfield.
        if (player.level().dimension().location().equals(twoi$LEGACY_STARFIELD)) return;
        if (Network.tryTwoIDollRemoteReclaim(player)) callback.cancel();
    }
}
