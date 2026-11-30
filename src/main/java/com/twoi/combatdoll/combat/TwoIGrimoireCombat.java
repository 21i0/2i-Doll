package com.twoi.combatdoll.combat;

import com.twoi.combatdoll.TwoICombatDollMod;
import com.twoi.combatdoll.item.ArcanaWeaponItem;
import com.twoi.combatdoll.network.CombatNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import java.util.Comparator;

/** Shared authoritative spell state for players and companion bridges. */
public final class TwoIGrimoireCombat {
    private ItemStack weapon=ItemStack.EMPTY;
    private boolean struck;
    private boolean axolotlRoared;
    private int bookSlamMask;
    private boolean portalOpened;
    private long start=-1;
    private long clientClockOffset;
    private Vec3 targetDelta=Vec3.ZERO;
    private WeaponKind kind=WeaponKind.STAFF;
    private boolean charging;
    private int heldTicks;
    private Vec3 sceneOrigin,stageAnchor,blackHole,lastSentHole;
    private Vec3 previousHole;
    private long holeReceived;
    public float age(LivingEntity actor,float partial){
        if(start<0)return -1;
        float elapsed=Math.max(0,castClock(actor)-start+partial);
        return charging?Math.min(TwoIArcanaTimeline.CHARGE-1,elapsed):elapsed;
    }
    public boolean armed(){return !weapon.isEmpty();}
    public ItemStack weapon(){return weapon;}
    public WeaponKind kind(){return kind;}
    public Vec3 target(LivingEntity actor){return (kind==WeaponKind.STAFF?actor.position():sceneOrigin(actor)).add(targetDelta);}
    public long start(){return start;}
    public Vec3 targetDelta(){return targetDelta;}
    public boolean charging(){return charging;}
    public int heldTicks(){return heldTicks;}
    private long now(LivingEntity actor){return actor.level().isClientSide()?com.twoi.combatdoll.client.ClientCombatClock.now():CombatWorldData.get(actor.getServer()).clock();}
    private long castClock(LivingEntity actor){return now(actor)+(actor.level().isClientSide()?clientClockOffset:0);}
    public float chargeTicks(LivingEntity actor,float partial){return charging?Math.max(0,castClock(actor)-start+partial):heldTicks;}
    public float chargeExtra(LivingEntity actor,float partial){return charging?Math.max(0,chargeTicks(actor,partial)-(TwoIArcanaTimeline.CHARGE-1)):Math.max(0,heldTicks-TwoIArcanaTimeline.CHARGE);}
    public Vec3 sceneOrigin(LivingEntity actor){return sceneOrigin==null?actor.position():sceneOrigin;}
    public Vec3 stageAnchor(LivingEntity actor){return stageAnchor==null?actor.position().add(0,18,-14):stageAnchor;}
    public Vec3 blackHole(LivingEntity actor){return blackHole==null?stageAnchor(actor):blackHole;}
    public Vec3 blackHole(LivingEntity actor,float partial){
        if(!actor.level().isClientSide()||previousHole==null)return blackHole(actor);
        double t=Math.clamp((now(actor)-holeReceived+partial)/4.0,0,1);
        return previousHole.lerp(blackHole(actor),t);
    }
    public Vec3 aimPoint(LivingEntity actor){
        Vec3 proposed=actor.getEyePosition().add(actor.getLookAngle().scale(32));
        Vec3 origin=sceneOrigin(actor),delta=proposed.subtract(origin);
        if(delta.lengthSqr()>64*64)proposed=origin.add(delta.normalize().scale(64));
        return new Vec3(proposed.x,Math.clamp(proposed.y,origin.y+5,origin.y+60),proposed.z);
    }
    /** Reads only vanilla server rotation; clients never supply a world position. */
    public boolean updateChargeAim(ServerPlayer actor){
        if(!charging||kind!=WeaponKind.STAFF||!actor.isUsingItem()||!(actor.getUseItem().getItem() instanceof ArcanaWeaponItem item)
                ||item.kind()!=WeaponKind.STAFF||!java.util.Objects.equals(WeaponData.identity(actor.getUseItem()),WeaponData.identity(weapon)))return false;
        Vec3 proposed=aimPoint(actor);
        if(!Double.isFinite(proposed.x)||!Double.isFinite(proposed.y)||!Double.isFinite(proposed.z))return false;
        blackHole=proposed;return true;
    }
    public void synchronize(long serverStart,long serverNow,Vec3 delta,WeaponKind kind,boolean armed){
        // A spectator can start tracking midway through a cast, before their
        // local clock has counted as many ticks as the performance has lasted.
        start=serverStart;
        clientClockOffset=serverNow-com.twoi.combatdoll.client.ClientCombatClock.now();
        targetDelta=delta;this.kind=kind;
        weapon=armed?new ItemStack(kind==WeaponKind.SWORD?TwoICombatDollMod.SWORD.get():kind==WeaponKind.AXOLOTL?TwoICombatDollMod.AXOLOTL.get():kind==WeaponKind.BOOK?TwoICombatDollMod.BOOK.get():TwoICombatDollMod.STAFF.get()):ItemStack.EMPTY;
    }
    public void synchronize(long start,Vec3 delta){this.start=start;clientClockOffset=0;targetDelta=delta;}
    public void synchronizeScene(boolean charging,int heldTicks,Vec3 origin,Vec3 anchor,Vec3 hole){
        previousHole=blackHole==null?hole:blackHole;
        holeReceived=com.twoi.combatdoll.client.ClientCombatClock.now();
        this.charging=charging;this.heldTicks=heldTicks;sceneOrigin=origin;stageAnchor=anchor;blackHole=hole;
        if(!charging)previousHole=hole;
    }
    public void reset(){start=-1;struck=true;charging=false;bookSlamMask=(1<<TwoIArcanaTimeline.bookSlamCount())-1;}
    public void hold(ItemStack stack){weapon=stack;kind=((ArcanaWeaponItem)stack.getItem()).kind();}
    public void disarm(){reset();weapon=ItemStack.EMPTY;}
    public boolean equip(LivingEntity actor,ItemStack stack){
        if(com.twoi.combatdoll.duel.DollDuelArena.isDuelActor(actor))return false;
        if(armed()||!(stack.getItem() instanceof ArcanaWeaponItem item)||!(actor instanceof DollCombatAccess access)||item.kind()!=access.combatKind())return false;
        if(access.combatOwner()==null)return false;
        var given=WeaponData.tag(stack);if(given.hasUUID("owner")&&!given.getUUID("owner").equals(access.combatOwner()))return false;
        weapon=stack.copyWithCount(1);kind=item.kind();WeaponData.ensure(weapon);
        var own=WeaponData.tag(weapon);own.putUUID("owner",access.combatOwner());WeaponData.write(weapon,own);
        if(kind==WeaponKind.AXOLOTL){
            var owner=actor.getServer().getPlayerList().getPlayer(access.combatOwner());
            if(owner==null||com.twoi.combatdoll.entity.CangshengAxolotlEntity.deploy(owner,weapon,actor.position(),actor)==null){disarm();return false;}
        }
        CombatNetwork.send(actor);return true;
    }
    private void end(LivingEntity actor){if(start<0)return;reset();if(kind==WeaponKind.STAFF)Chronostasis.actorLeft(actor);CombatNetwork.send(actor);}
    public static boolean eligible(Mob mob,ServerPlayer owner){
        return mob.isAlive()&&!mob.isRemoved()&&!(mob instanceof DollCombatAccess)
                &&!(mob instanceof TamableAnimal pet&&pet.isTame())&&!mob.isAlliedTo(owner)&&!owner.isAlliedTo(mob)
                &&!mob.getPersistentData().contains("useless_stretcher_2i_prank_owner")&&(mob instanceof Enemy||mob.getTarget()==owner);
    }
    public boolean begin(LivingEntity actor,ServerLevel level,boolean manual){
        return begin(actor,level,manual,false);
    }
    public boolean beginCharge(ServerPlayer actor,ServerLevel level){
        if(kind!=WeaponKind.STAFF||!available(actor,level))return false;
        start=CombatWorldData.get(level.getServer()).clock();charging=true;heldTicks=0;struck=true;
        targetDelta=actor.getLookAngle().scale(18).add(0,1,0);placeScene(actor);
        blackHole=aimPoint(actor);lastSentHole=blackHole;
        CombatRuntime.register(actor);CombatNetwork.send(actor);return true;
    }
    private boolean available(LivingEntity actor,ServerLevel level){
        if(!armed()||age(actor,0)>=0||Chronostasis.active(level.getServer())||CombatActors.busy(actor))return false;
        var owner=level.getServer().getPlayerList().getPlayer(CombatActors.owner(actor));
        if(owner==null||owner.level()!=level||owner.isSpectator()||!owner.isAlive())return false;
        var data=CombatWorldData.get(level.getServer());var previous=WeaponData.tag(weapon);var id=WeaponData.ensure(weapon);
        if(previous.hasUUID("owner")&&!previous.getUUID("owner").equals(owner.getUUID()))return false;
        data.restoreDeadline(id,previous.getLong("ready_at"));return data.remaining(id)<=0;
    }
    private void placeScene(LivingEntity actor){
        sceneOrigin=actor.position();Vec3 direction=targetDelta.multiply(1,0,1).normalize();
        if(direction.lengthSqr()<.1)direction=new Vec3(0,0,kind==WeaponKind.BOOK?1:-1);
        if(kind==WeaponKind.SWORD){
            Vec3 ground=SwordImpact.ground(actor,sceneOrigin.add(direction.scale(Math.min(18,Math.max(8,targetDelta.horizontalDistance())))));
            targetDelta=ground.subtract(sceneOrigin);stageAnchor=ground.add(0,18,0);blackHole=stageAnchor;return;
        }
        stageAnchor=sceneOrigin.add(direction.scale(14)).add(0,18,0);blackHole=stageAnchor;
    }
    public boolean releaseCharge(ServerPlayer actor,ServerLevel level,ItemStack used){
        if(!charging||kind!=WeaponKind.STAFF)return false;
        ItemStack current=actor.getItemInHand(actor.getUsedItemHand());
        if(!current.is(TwoICombatDollMod.STAFF.get())
                ||!java.util.Objects.equals(WeaponData.identity(current),WeaponData.identity(weapon))
                ||!java.util.Objects.equals(WeaponData.identity(used),WeaponData.identity(weapon))||chargeTicks(actor,0)<TwoIArcanaTimeline.CHARGE){end(actor);return false;}
        updateChargeAim(actor);heldTicks=(int)Math.min(72_000,chargeTicks(actor,0));
        if(!begin(actor,level,true,true)){end(actor);return false;}
        return true;
    }
    private boolean begin(LivingEntity actor,ServerLevel level,boolean manual,boolean fromCharge){
        if(com.twoi.combatdoll.duel.DollDuelArena.isDuelActor(actor))return false;
        if(kind==WeaponKind.AXOLOTL&&(!(actor instanceof com.twoi.combatdoll.entity.CangshengAxolotlEntity pet)
                ||!AxolotlLeaseData.get(level.getServer()).valid(weapon,pet.ownerId(),actor.getUUID())))return false;
        if(!armed()||(!fromCharge&&age(actor,0)>=0)||Chronostasis.active(level.getServer())||CombatActors.busy(actor))return false;
        var owner=level.getServer().getPlayerList().getPlayer(CombatActors.owner(actor));
        if(owner==null||owner.level()!=level||owner.isSpectator()||!owner.isAlive())return false;
        var data=CombatWorldData.get(level.getServer());
        var identity=WeaponData.ensure(weapon);var previous=WeaponData.tag(weapon);
        if(previous.hasUUID("owner")&&!previous.getUUID("owner").equals(owner.getUUID()))return false;
        data.restoreDeadline(identity,previous.getLong("ready_at"));
        if(data.remaining(identity)>0)return false;
        var targets=level.getEntitiesOfClass(Mob.class,actor.getBoundingBox().inflate(24),m->eligible(m,owner)&&actor.hasLineOfSight(m));
        var target=targets.stream().min(Comparator.comparingDouble(m->m.distanceToSqr(actor))).orElse(null);
        if(target==null&&!manual)return false;
        if(!data.reserve(identity))return false;
        var own=WeaponData.tag(weapon);own.putLong("ready_at",data.clock()+CombatWorldData.COOLDOWN);WeaponData.write(weapon,own);
        start=data.clock()-(fromCharge?TwoIArcanaTimeline.CHARGE:0);struck=false;axolotlRoared=false;charging=false;bookSlamMask=0;portalOpened=false;
        targetDelta=target==null?actor.getLookAngle().scale(18).add(0,1,0):target.getBoundingBox().getCenter().subtract(actor.position());
        if(kind==WeaponKind.AXOLOTL){
            targetDelta=target==null?targetDelta.multiply(1,0,1):target.position().subtract(actor.position());
        }
        if(!fromCharge){heldTicks=0;placeScene(actor);}
        CombatNetwork.send(actor);
        if(fromCharge)Chronostasis.start(actor,TwoIArcanaTimeline.FREEZE_END-TwoIArcanaTimeline.CHARGE);
        if(kind==WeaponKind.BOOK)level.playSound(null,actor.blockPosition(),TwoICombatDollMod.LONGHUAN_CODEX_OPEN.get(),SoundSource.PLAYERS,1,1);
        return true;
    }
    public void tick(LivingEntity actor,ServerLevel level){
        if(!armed())return;
        if(actor.isRemoved()||!actor.isAlive()){end(actor);return;}
        var owner=level.getServer().getPlayerList().getPlayer(CombatActors.owner(actor));
        if(owner==null||owner.level()!=level||!owner.isAlive()||owner.isSpectator()||actor.distanceToSqr(owner)>48*48||CombatActors.busy(actor)){end(actor);return;}
        if(Chronostasis.frozen(actor))return;
        if(charging){
            if(!(actor instanceof ServerPlayer player)||!player.isUsingItem()||!(player.getUseItem().getItem() instanceof ArcanaWeaponItem item)
                    ||item.kind()!=WeaponKind.STAFF||!java.util.Objects.equals(WeaponData.identity(player.getUseItem()),WeaponData.identity(weapon))){end(actor);return;}
            if(CombatWorldData.get(level.getServer()).clock()%4==0&&updateChargeAim(player)
                    &&(lastSentHole==null||lastSentHole.distanceToSqr(blackHole)>.0025)){
                lastSentHole=blackHole;CombatNetwork.send(actor);
            }
            return;
        }
        float age=age(actor,0);
        if(age<0){
            if(actor instanceof DollCombatAccess&&Math.floorMod(CombatWorldData.get(level.getServer()).clock()+actor.getId(),10)==0)begin(actor,level,false);
            return;
        }
        if(age>=(kind==WeaponKind.SWORD?SwordArcanaTimeline.DURATION:kind==WeaponKind.AXOLOTL?CangshengTimeline.END:TwoIArcanaTimeline.DURATION)){end(actor);return;}
        if(actor instanceof PathfinderMob mob){mob.getNavigation().stop();mob.getLookControl().setLookAt(target(actor));mob.setDeltaMovement(0,mob.isNoGravity()?0:mob.getDeltaMovement().y,0);}
        if(kind==WeaponKind.STAFF&&age>=TwoIArcanaTimeline.CHARGE&&age<TwoIArcanaTimeline.FREEZE_END&&!Chronostasis.active(level.getServer()))Chronostasis.start(actor,(int)(TwoIArcanaTimeline.FREEZE_END-age));
        if(kind==WeaponKind.BOOK){
            int wave=TwoIArcanaTimeline.bookSlamAt(age);
            if(!portalOpened&&age>=TwoIArcanaTimeline.BOOK_PORTAL_OPEN){
                portalOpened=true;
                if(wave<0){
                    CombatNetwork.send(actor);
                    Vec3 mouth=TwoIBookSlamLayout.firstPortal(sceneOrigin(actor),target(actor));
                    level.playSound(null,mouth.x,mouth.y,mouth.z,TwoICombatDollMod.LONGHUAN_PORTAL_OPEN.get(),SoundSource.PLAYERS,1,1);
                }
            }
            if(wave>=0&&(bookSlamMask&(1<<wave))==0){
                // Mark before external execution/death callbacks. If a frozen
                // actor missed prior waves, consume them without replaying them.
                bookSlamMask|=(1<<(wave+1))-1;
                CombatNetwork.send(actor);
                Vec3 hit=TwoIBookSlamLayout.impact(level,sceneOrigin(actor),target(actor),wave);
                var sound=wave==TwoIArcanaTimeline.bookSlamCount()-1?TwoICombatDollMod.LONGHUAN_TENTACLE_FINALE:TwoICombatDollMod.LONGHUAN_TENTACLE_IMPACT;
                level.playSound(null,hit.x,hit.y,hit.z,sound.get(),SoundSource.PLAYERS,1,1);
                executeImpact(actor,owner,level);
            }
        }else if(kind==WeaponKind.AXOLOTL){
            // Put a presentation clock correction ahead of each audible cue on
            // the same connection. A slow client can drop frames during entry.
            if(!axolotlRoared&&age>=CangshengTimeline.CALL){
                axolotlRoared=true;
                CombatNetwork.send(actor);
                level.playSound(null,actor.blockPosition(),TwoICombatDollMod.AXOLOTL_ROAR.get(),SoundSource.PLAYERS,2F,1);
            }
            if(!struck&&age>=CangshengTimeline.CONTACT){
                struck=true;
                CombatNetwork.send(actor);
                executeImpact(actor,owner,level);
            }
        }else if(kind==WeaponKind.SWORD){
            if(!struck&&age>=SwordArcanaTimeline.IMPACT){struck=true;executeImpact(actor,owner,level);SwordImpact.explode(actor,owner,level,target(actor));}
        }else if(!struck&&age>=TwoIArcanaTimeline.IMPACT){
            struck=true;executeImpact(actor,owner,level);
        }
    }
    private void executeImpact(LivingEntity actor,ServerPlayer owner,ServerLevel level){
        int radius=kind==WeaponKind.SWORD?48:28,limit=kind==WeaponKind.SWORD?128:TwoIArcanaTimeline.MAX_TARGETS;
        Vec3 center=switch(kind){case SWORD->target(actor);case BOOK->sceneOrigin(actor);default->actor.position();};
        var box=kind==WeaponKind.SWORD?net.minecraft.world.phys.AABB.ofSize(center,1,1,1):actor.getBoundingBox().move(center.subtract(actor.position()));
        var targets=level.getEntitiesOfClass(Mob.class,box.inflate(radius),m->eligible(m,owner)&&m.distanceToSqr(center)<=radius*radius)
                .stream().sorted(Comparator.comparingDouble(m->m.position().distanceToSqr(target(actor)))).limit(limit).toList();
        for(var mob:targets)AuraExecution.execute(owner,mob,weapon);
        if(kind==WeaponKind.BOOK)return; // The sounding arm and its hit tick are resolved together above.
        var soundPos=kind==WeaponKind.AXOLOTL?net.minecraft.core.BlockPos.containing(target(actor)):actor.blockPosition();
        level.playSound(null,soundPos,kind==WeaponKind.AXOLOTL?TwoICombatDollMod.AXOLOTL_IMPACT.get():kind==WeaponKind.STAFF?TwoICombatDollMod.STAR_VERDICT.get():TwoICombatDollMod.IMPACT.get(),SoundSource.PLAYERS,1,1);
    }
    public void save(CompoundTag tag,long ignored){
        // Only the bound weapon is durable. Reloading/reclaiming cancels the
        // presentation rather than persisting/replaying partially spent waves.
        var own=new CompoundTag();var server=net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if(armed()&&server!=null)own.put("weapon",weapon.save(server.registryAccess()));
        tag.put("two_i_combat_doll",own);
    }
    public void load(CompoundTag tag,long ignored){
        var server=net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();var own=tag.getCompound("two_i_combat_doll");
        weapon=server!=null&&own.contains("weapon")?ItemStack.parseOptional(server.registryAccess(),own.getCompound("weapon")):ItemStack.EMPTY;
        if(weapon.getItem() instanceof ArcanaWeaponItem item)kind=item.kind();else weapon=ItemStack.EMPTY;
        reset();
    }
}
