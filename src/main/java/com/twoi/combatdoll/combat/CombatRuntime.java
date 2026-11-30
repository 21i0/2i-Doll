package com.twoi.combatdoll.combat;

import com.twoi.combatdoll.TwoICombatDollMod;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;

/** Accessible companions only; no world/entity scan. Runs outside frozen level simulation. */
@EventBusSubscriber(modid=TwoICombatDollMod.MODID)
public final class CombatRuntime {
    private static final Map<MinecraftServer,Set<LivingEntity>> ACTORS=new WeakHashMap<>();
    public static void register(LivingEntity actor){if(actor.getServer()!=null)ACTORS.computeIfAbsent(actor.getServer(),s->new HashSet<>()).add(actor);}
    @SubscribeEvent public static void joined(EntityJoinLevelEvent e){if(!e.getLevel().isClientSide()&&e.getEntity() instanceof LivingEntity actor&&actor instanceof DollCombatAccess)register(actor);}
    @SubscribeEvent public static void left(EntityLeaveLevelEvent e){if(!e.getLevel().isClientSide()&&e.getEntity() instanceof LivingEntity actor){
        // NeoForge also fires Leave when tracking becomes HIDDEN. The same
        // object can become accessible again without another Join event.
        if(!actor.isRemoved())return;
        var set=ACTORS.get(actor.getServer());if(set!=null)set.remove(actor);Chronostasis.actorLeft(actor);
    }}
    @SubscribeEvent public static void pre(ServerTickEvent.Pre e){CombatWorldData.get(e.getServer()).tick();Chronostasis.tick(e.getServer());}
    @SubscribeEvent public static void post(ServerTickEvent.Post e){
        var set=ACTORS.get(e.getServer());if(set==null)return;
        for(var actor:List.copyOf(set)){
            // A real unload while already HIDDEN need not emit another Leave.
            // Retire dead/removed/foreign instances here as well as in left().
            if(!(actor.level() instanceof ServerLevel level)||level.getServer()!=e.getServer()||actor.isRemoved()||!actor.isAlive()){
                set.remove(actor);Chronostasis.actorLeft(actor);continue;
            }
            // UUID lookup uses the accessible entity storage and loads no chunk.
            // Keep HIDDEN actors registered but do no work until this exact
            // instance is accessible; a replacement with the same UUID cannot tick twice.
            if(level.getEntity(actor.getUUID())!=actor)continue;
            if(com.twoi.combatdoll.duel.DollDuelArena.isDuelActor(actor))continue;
            CombatActors.state(actor).tick(actor,level);
            if(!(actor instanceof DollCombatAccess)&&CombatActors.state(actor).age(actor,0)<0)set.remove(actor);
        }
    }
    @SubscribeEvent public static void stopping(ServerStoppingEvent e){Chronostasis.stop(e.getServer());ACTORS.remove(e.getServer());CombatActors.clear();}
}
