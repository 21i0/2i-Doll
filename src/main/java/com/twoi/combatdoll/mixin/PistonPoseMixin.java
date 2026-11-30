package com.twoi.combatdoll.mixin;

import com.twoi.combatdoll.combat.*;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="com.customdoll.piston.client.render.DollRenderer$Model",remap=false)
abstract class PistonPoseMixin extends PlayerModel<PathfinderMob> {
    PistonPoseMixin(ModelPart root,boolean slim){super(root,slim);}
    @Shadow private void copySkinLayers(){throw new AssertionError();}
    @Inject(method="setupAnim(Lcom/customdoll/piston/content/entity/DollEntity;FFFFF)V",at=@At("TAIL"))
    private void twoi$swordStance(@Coerce PathfinderMob actor,float swing,float amount,float time,float yaw,float pitch,CallbackInfo ci){
        if(!PistonSwordFlightGoal.riding(actor))return;
        // Both soles stay at the original standing baseline on the blade;
        // suppress the walking cycle, rather than making a seated rider.
        leftLeg.xRot=rightLeg.xRot=0;leftLeg.zRot=rightLeg.zRot=0;
        leftLeg.y=rightLeg.y=18;leftLeg.z=rightLeg.z=0;
        body.xRot=.035F+Mth.sin(time*.065F)*.012F;
        var doll=(com.customdoll.piston.content.entity.DollEntity)(Object)actor;
        if(doll.getPoseAction()!=3&&doll.getPoseAction()!=99){
            leftArm.xRot=-.12F;rightArm.xRot=-.12F;
            leftArm.zRot=-.17F;rightArm.zRot=.17F;
        }
        float partial=net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        float age=CombatActors.state(actor).age(actor,partial);
        if(age>=0&&age<SwordArcanaTimeline.DURATION){
            float presence=SwordArcanaTimeline.presence(age);
            rightArm.xRot=Mth.lerp(presence,rightArm.xRot,-1.7F);
            leftArm.xRot=Mth.lerp(presence,leftArm.xRot,-.5F);
        }
        copySkinLayers();
    }
}
