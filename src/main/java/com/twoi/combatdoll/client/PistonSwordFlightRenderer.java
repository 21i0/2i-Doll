package com.twoi.combatdoll.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.twoi.combatdoll.combat.PistonSwordFlightGoal;
import com.twoi.combatdoll.combat.SwordFlightController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Real support blade under the feet, independent of the expensive spell-scene cap. */
public final class PistonSwordFlightRenderer {
    private PistonSwordFlightRenderer() { }
    public static boolean riding(LivingEntity actor){
        return actor instanceof Player player?SwordFlightController.active(player):PistonSwordFlightGoal.riding(actor);
    }
    public static int render(PoseStack pose,MultiBufferSource.BufferSource buffers,Iterable<LivingEntity> riders,
                             float partial,Vec3 camera){
        int count=0;
        for(LivingEntity actor:riders){
            if(actor.isRemoved()||!actor.isAlive()||actor.level()!=Minecraft.getInstance().level||!riding(actor))continue;
            Vec3 at=actor.getPosition(partial);
            float heading=actor instanceof Player?Mth.rotLerp(partial,actor.yRotO,actor.getYRot()):
                    Mth.rotLerp(partial,actor.yBodyRotO,actor.yBodyRot);
            float size=actor instanceof Player?1.15F:.90F;
            pose.pushPose();pose.translate(at.x-camera.x,at.y-camera.y,at.z-camera.z);
            // The actor's feet are y=0. Even the gem on the guard remains below
            // them; the useful blade, not the grip, is centred under the stance.
            PistonSwordModel.supportPose(pose,heading,size);
            count+=PistonSwordModel.render(pose,buffers.getBuffer(PistonSwordModel.TYPE),0xF000F0,
                    OverlayTexture.NO_OVERLAY,1,size);
            pose.popPose();
        }
        if(count>0)buffers.endBatch(PistonSwordModel.TYPE);
        return count;
    }
}
