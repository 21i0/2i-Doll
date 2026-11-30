package com.twoi.combatdoll.combat;

import com.twoi.combatdoll.config.DollServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** One ordinary NeoForge explosion, with entity damage delegated to the protected aura path. */
public final class SwordImpact {
    private static final ExplosionDamageCalculator TERRAIN_ONLY=new ExplosionDamageCalculator(){
        @Override public boolean shouldDamageEntity(Explosion explosion,Entity entity){return false;}
        @Override public float getKnockbackMultiplier(Entity entity){return 0;}
    };
    private SwordImpact(){ }
    public static Vec3 ground(LivingEntity actor,Vec3 at){
        var level=actor.level();
        if(!level.hasChunkAt(BlockPos.containing(at)))return actor.position().add(0,-.03,0);
        double top=Math.min(level.getMaxBuildHeight()-1,actor.getY()+24);
        double bottom=Math.max(level.getMinBuildHeight(),actor.getY()-64);
        var hit=level.clip(new ClipContext(new Vec3(at.x,top,at.z),new Vec3(at.x,bottom,at.z),
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,actor));
        return hit.getType()==HitResult.Type.BLOCK?hit.getLocation().add(0,.02,0):new Vec3(at.x,actor.getY()-.03,at.z);
    }
    public static void explode(LivingEntity actor,ServerPlayer owner,ServerLevel level,Vec3 at){
        float power=DollServerConfig.SWORD_EXPLOSION_POWER.get().floatValue();
        if(power<=0||!level.getWorldBorder().isWithinBounds(BlockPos.containing(at)))return;
        // Explosion rays can travel up to power*1.3/.225*.3 blocks in air.
        // Check the complete bound before vanilla performs any block query.
        int reach=(int)Math.ceil(power*2)+2;
        for(int x=BlockPos.containing(at.x-reach,at.y,at.z).getX()>>4;x<=(BlockPos.containing(at.x+reach,at.y,at.z).getX()>>4);x++)
            for(int z=BlockPos.containing(at.x,at.y,at.z-reach).getZ()>>4;z<=(BlockPos.containing(at.x,at.y,at.z+reach).getZ()>>4);z++)
                if(!level.hasChunkAt(new BlockPos(x<<4,BlockPos.containing(at).getY(),z<<4)))return;
        level.explode(actor,level.damageSources().explosion(actor,owner),TERRAIN_ONLY,at,power,false,
                DollServerConfig.SWORD_TERRAIN_DAMAGE.get()?Level.ExplosionInteraction.MOB:Level.ExplosionInteraction.NONE);
    }
}
