package com.twoi.combatdoll.mixin;

import com.twoi.combatdoll.combat.Chronostasis;
import com.twoi.combatdoll.combat.SwordFlightController;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Uses ordinary Entity.move collision; each input replaces speed instead of integrating inertia. */
@Mixin(Player.class)
abstract class SwordPlayerTravelMixin extends LivingEntity {
    protected SwordPlayerTravelMixin(EntityType<? extends LivingEntity> type,Level level){super(type,level);}
    @Inject(method="travel",at=@At("HEAD"),cancellable=true)
    private void twoi$swordTravel(Vec3 input,CallbackInfo ci){
        Player player=(Player)(Object)this;
        if(!SwordFlightController.active(player))return;
        if(isControlledByLocalInstance()){
            Vec3 velocity=Chronostasis.frozen(player)?Vec3.ZERO:SwordFlightController.velocity(player);
            setDeltaMovement(velocity);move(MoverType.SELF,velocity);fallDistance=0;
        }
        calculateEntityAnimation(false);ci.cancel();
    }
}
