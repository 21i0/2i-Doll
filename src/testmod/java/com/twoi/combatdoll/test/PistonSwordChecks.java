package com.twoi.combatdoll.test;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import com.twoi.combatdoll.TwoICombatDollMod;
import com.twoi.combatdoll.combat.*;
import com.customdoll.piston.content.entity.DollEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.nio.file.Path;
import java.util.*;

/** Isolated, dedicated-server checks. Only included by -PcombatTests, never in the distributable. */
@EventBusSubscriber(modid=TwoICombatDollMod.MODID)
public final class PistonSwordChecks {
    private static int ticks,phase,elapsed,explosions;
    private static boolean done,cancelExplosion;
    private static ServerPlayer owner,other;
    private static Map<UUID,ServerPlayer> players;
    private static DollEntity doll;
    private static ItemStack sword,carrier;
    private static UUID identity;
    private static final List<Mob> enemies=new ArrayList<>();
    private static Mob cow,pet;
    private static double initialY;
    private static Vec3 impact;
    private static int terrainBefore;
    private static long started;
    @SubscribeEvent public static void explosion(ExplosionEvent.Start e){
        if(!Boolean.getBoolean("two_i_combat_doll.piston_sword_test"))return;
        explosions++;if(cancelExplosion)e.setCanceled(true);
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        if(!Boolean.getBoolean("two_i_combat_doll.piston_sword_test")||done||!event.getServer().isDedicatedServer())return;
        var server=event.getServer();
        try{
            check(++ticks<1800,"timeout phase="+phase+" elapsed="+elapsed);
            if(ticks<100)return;
            if(Boolean.getBoolean("two_i_combat_doll.piston_sword_restart_test")){restart(server);return;}
            var level=server.overworld();elapsed++;
            if(phase==0){setup(server);phase=1;elapsed=0;return;}
            if(phase==1&&elapsed>=55){
                check(PistonSwordFlightGoal.riding(doll)&&doll.isNoGravity(),"armed piston enters flight with a real bound sword");
                check(doll.getY()>initialY+.2,"natural entity ticks lift standing doll off the floor");
                owner.setPos(0,169,0);phase=2;elapsed=0;return;
            }
            if(phase==2&&elapsed%20==0)LogUtils.getLogger().info("PISTON FLIGHT OBSERVE tick={} entityTick={} doll={} owner={} nav={} path={} velocity={} action={} cast={} frozen={} busy={} umbrella={} onlineOwner={}",elapsed,doll.tickCount,doll.position(),owner.position(),doll.getNavigation().getClass().getSimpleName(),doll.getNavigation().getPath()==null?"none":doll.getNavigation().getPath().getTarget(),doll.getDeltaMovement(),doll.getPoseAction(), CombatActors.state(doll).age(doll,0),Chronostasis.frozen(doll),CombatActors.busy(doll),doll.isSharedUmbrella(),server.getPlayerList().getPlayer(owner.getUUID())!=null);
            if(phase==2&&elapsed>=120){
                check(doll.getY()>164,"doll follows owner upward, not integer ground Y");
                check(doll.distanceToSqr(owner)<36,"doll arrives near high owner");
                owner.setPos(8,162,-8);phase=20;elapsed=0;return;
            }
            if(phase==20&&elapsed>=160){
                check(doll.getY()<166&&doll.getX()>2&&doll.getZ()<-2&&doll.distanceToSqr(owner)<36,"natural flight follows a descending diagonal target");
                owner.setPos(-6,172,6);phase=21;elapsed=0;return;
            }
            if(phase==21&&elapsed>=180){
                check(doll.getY()>168&&doll.getX()<1&&doll.getZ()>0&&doll.distanceToSqr(owner)<36,"natural flight reverses heading and climbs again");
                owner.setPos(0,160,0);doll.setPos(4,160,0);
                reclaim(level);owner.setItemSlot(EquipmentSlot.FEET,sword);owner.getAbilities().mayfly=false;owner.getAbilities().flying=false;
                SwordFlightController.input(owner,0,true);
                check(SwordFlightController.active(owner)&&owner.getAbilities().mayfly&&owner.getAbilities().flying,"equipped player gains temporary flight lease");
                check(!owner.isCreative(),"flight never changes game mode");
                phase=3;elapsed=0;return;
            }
            if(phase==3){
                if(elapsed==1){
                    owner.setYRot(0);owner.setPos(0,163,0);
                    SwordFlightController.input(owner,SwordFlightController.FORWARD,false);
                    Vec3 old=owner.position();owner.travel(Vec3.ZERO);
                    check(owner.position().distanceTo(old)>.40,"authoritative player travel moves the equipped sword rider");
                    check(SwordFlightController.velocity(owner).equals(new Vec3(0,0,.42)),"known yaw input has bounded direct velocity");
                }
                if(elapsed==2){
                    SwordFlightController.input(owner,0,false);Vec3 old=owner.position();owner.travel(Vec3.ZERO);
                    check(owner.position().distanceToSqr(old)<1e-9&&owner.getDeltaMovement().lengthSqr()<1e-9,"release stops in the same travel tick without inertia");
                    SwordFlightController.input(owner,255,false);
                    check(SwordFlightController.velocity(owner).lengthSqr()==0,"invalid button mask rejected");
                }
                if(elapsed==3){
                    level.setBlock(new BlockPos(0,163,1),Blocks.STONE.defaultBlockState(),2);
                    level.setBlock(new BlockPos(-1,163,1),Blocks.STONE.defaultBlockState(),2);
                    Vec3 old=owner.position();SwordFlightController.input(owner,SwordFlightController.FORWARD,false);owner.travel(Vec3.ZERO);
                    check(owner.getBoundingBox().maxZ<=1.00001&&owner.position().distanceTo(old)<.4,"sword flight retains ordinary solid-block collision");
                    level.removeBlock(new BlockPos(0,163,1),false);level.removeBlock(new BlockPos(-1,163,1),false);
                }
                if(elapsed==4){
                    owner.setItemSlot(EquipmentSlot.FEET,ItemStack.EMPTY);
                }
                if(elapsed>=6){
                    check(!SwordFlightController.active(owner)&&!owner.getAbilities().mayfly&&!owner.getAbilities().flying,"removing sword releases survival abilities");
                    check(!owner.getPersistentData().contains(SwordFlightController.RESTORE_KEY),"normal stop clears orphan marker");
                    testPureInput();startBattle(level);phase=4;elapsed=0;
                }return;
            }
            if(phase==4){
                float age=CombatActors.state(doll).age(doll,0);
                if(age>=SwordArcanaTimeline.FALL&&age<SwordArcanaTimeline.IMPACT){
                    check(enemies.stream().allMatch(Entity::isAlive),"gather/fall phase cannot kill before impact");
                    check(countTerrain(level,impact)==terrainBefore,"visual cracked floor never edits real blocks before impact");
                }
                if(age>=SwordArcanaTimeline.IMPACT+3){
                    check(enemies.stream().noneMatch(Entity::isAlive),"single sword impact executes loaded hostile targets");
                    check(cow.isAlive()&&pet.isAlive()&&owner.isAlive()&&other.isAlive(),"explosion and aura protect pets, passive mobs, owner and other players");
                    check(explosions==1,"one committed cast creates one real explosion");
                    check(countTerrain(level,impact)<terrainBefore,"enabled TNT-scale impact genuinely breaks terrain");
                    CompoundTag saved=new CompoundTag();CombatActors.state(doll).save(saved,0);
                    var loaded=new TwoIGrimoireCombat();loaded.load(saved,0);
                    check(loaded.armed()&&loaded.age(doll,0)<0,"saved weapon restores without replaying spent impact");
                    check(!loaded.begin(doll,level,true),"loaded same identity cannot bypass ten-minute cooldown");
                    testExplosionProtection(level);
                    writeRestart(server,saved);done=true;
                    LogUtils.getLogger().info("PISTON SWORD SERVER CHECKS PASSED: natural doll lift/high follow, original identity, wrong-kind/thrower, full-inventory reclaim/extract safety, server-authoritative direct player movement/no inertia, lease restore, one144 impact, terrain explosion/protection and cooldown snapshot; clock={} remaining={}",CombatWorldData.get(server).clock(),CombatWorldData.get(server).remaining(identity));
                    players.remove(owner.getUUID());players.remove(other.getUUID());server.halt(false);
                }
            }
        }catch(Throwable failure){done=true;LogUtils.getLogger().error("PISTON SWORD SERVER CHECKS FAILED phase="+phase+" elapsed="+elapsed,failure);if(owner!=null)SwordFlightController.stop(owner);server.halt(false);}
    }
    @SuppressWarnings("unchecked") private static void setup(MinecraftServer server)throws Exception{
        var field=net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");field.setAccessible(true);players=(Map<UUID,ServerPlayer>)field.get(server.getPlayerList());
        var level=server.overworld();owner=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"SwordOwner"));other=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"SwordOther"));players.put(owner.getUUID(),owner);players.put(other.getUUID(),other);
        owner.setPos(0,160,0);other.setPos(2,160,0);owner.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var f=ServerLevel.class.getDeclaredField("entityManager");f.setAccessible(true);var manager=(net.minecraft.world.level.entity.PersistentEntitySectionManager<?>)f.get(level);
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){level.setChunkForced(x,z,true);manager.updateChunkStatus(new net.minecraft.world.level.ChunkPos(x,z),net.minecraft.world.level.entity.Visibility.TICKING);}
        for(int x=-28;x<=28;x++)for(int z=-28;z<=28;z++)for(int y=157;y<=159;y++)level.setBlock(new BlockPos(x,y,z),Blocks.STONE.defaultBlockState(),2);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true,server);level.setDayTime(18000);
        doll=com.customdoll.piston.init.ModEntities.TWO_I_DOLL.get().create(level);doll.initialize(owner.getUUID(),new ItemStack(com.customdoll.piston.init.ModItems.TWO_I_DOLL.get()));doll.setPos(4,160,0);level.addFreshEntity(doll);initialY=doll.getY();
        check((Object)doll instanceof DollCombatAccess,"piston implements real combat bridge");
        check(!CombatActors.state(doll).equip(doll,new ItemStack(TwoICombatDollMod.BOOK.get())),"piston rejects another character's weapon");
        var foreign=new ItemEntity(level,4,160,0,new ItemStack(TwoICombatDollMod.SWORD.get()));foreign.setThrower(other);level.addFreshEntity(foreign);WeaponEquipment.collect(doll);check(!CombatActors.state(doll).armed()&&foreign.isAlive(),"foreign thrower cannot equip owner's doll");foreign.discard();
        var drop=new ItemEntity(level,4,160,0,new ItemStack(TwoICombatDollMod.SWORD.get()));drop.setThrower(owner);level.addFreshEntity(drop);WeaponEquipment.collect(doll);check(drop.isRemoved()&&CombatActors.state(doll).armed(),"owner throw transfers exactly one sword");identity=WeaponData.identity(CombatActors.state(doll).weapon());
    }
    private static void reclaim(ServerLevel level){
        for(int i=0;i<36;i++)owner.getInventory().setItem(i,new ItemStack(Items.STONE,64));
        check(!doll.reclaim(owner)&&doll.isAlive()&&CombatActors.state(doll).armed(),"full bag keeps live doll and weapon intact");
        owner.getInventory().setItem(3,ItemStack.EMPTY);check(doll.reclaim(owner)&&doll.isRemoved(),"free slot reclaims the single original doll");carrier=owner.getInventory().getItem(3);
        check(WeaponEquipment.hasStoredWeapon(carrier),"reclaimed carrier stores sword");
        other.setShiftKeyDown(true);other.setItemInHand(InteractionHand.MAIN_HAND,carrier.copy());WeaponEquipment.retrieve(new PlayerInteractEvent.RightClickItem(other,InteractionHand.MAIN_HAND));check(WeaponEquipment.hasStoredWeapon(other.getMainHandItem()),"other owner cannot extract sword");other.setShiftKeyDown(false);
        owner.setItemInHand(InteractionHand.MAIN_HAND,carrier);owner.getInventory().setItem(3,new ItemStack(Items.STONE,64));owner.setShiftKeyDown(true);
        WeaponEquipment.retrieve(new PlayerInteractEvent.RightClickItem(owner,InteractionHand.MAIN_HAND));check(WeaponEquipment.hasStoredWeapon(carrier),"full bag preserves pending bound weapon");owner.getInventory().setItem(4,ItemStack.EMPTY);
        WeaponEquipment.retrieve(new PlayerInteractEvent.RightClickItem(owner,InteractionHand.MAIN_HAND));sword=owner.getInventory().getItem(4);check(identity.equals(WeaponData.identity(sword))&&!WeaponEquipment.hasStoredWeapon(carrier),"extraction preserves unique identity and clears carrier once");
        WeaponEquipment.retrieve(new PlayerInteractEvent.RightClickItem(owner,InteractionHand.MAIN_HAND));check(sword.getCount()==1,"repeat extract cannot duplicate");owner.setShiftKeyDown(false);owner.getInventory().clearContent();
    }
    private static void testPureInput(){
        for(int yaw=-180;yaw<=180;yaw+=15)for(int mask=0;mask<128;mask++){
            Vec3 velocity=SwordFlightController.velocity(yaw,mask);check(Double.isFinite(velocity.lengthSqr())&&velocity.length()<=.650001,"all legal inputs bounded");
        }
        check(SwordFlightController.velocity(0,0).equals(Vec3.ZERO),"no-input pure velocity zero");
    }
    private static void startBattle(ServerLevel level){
        owner.setPos(0,160,0);other.setPos(1,160,0);
        doll=com.customdoll.piston.init.ModEntities.TWO_I_DOLL.get().create(level);doll.initialize(owner.getUUID(),carrier);doll.setPos(4,160,0);doll.setNoAi(true);level.addFreshEntity(doll);check(CombatActors.state(doll).equip(doll,sword),"recovered sword re-equips original owner");
        for(int i=0;i<6;i++){Mob mob=EntityType.ZOMBIE.create(level);mob.setNoAi(true);mob.setPos(4+i,160,10);mob.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));level.addFreshEntity(mob);enemies.add(mob);}
        cow=EntityType.COW.create(level);cow.setNoAi(true);cow.setPos(5,160,10);level.addFreshEntity(cow);
        var wolf=EntityType.WOLF.create(level);wolf.setTame(true,false);wolf.setOwnerUUID(owner.getUUID());wolf.setNoAi(true);wolf.setPos(6,160,10);level.addFreshEntity(wolf);pet=wolf;
        check(CombatActors.state(doll).begin(doll,level,true),"piston manual battle uses committed server cast");started=CombatWorldData.get(level.getServer()).clock();impact=CombatActors.state(doll).target(doll);terrainBefore=countTerrain(level,impact);
        check(CombatWorldData.get(level.getServer()).remaining(identity)==12000,"one cast reserves exact ten-minute deadline");
    }
    private static int countTerrain(ServerLevel level,Vec3 at){int n=0;var center=BlockPos.containing(at);for(var p:BlockPos.betweenClosed(center.offset(-5,-5,-5),center.offset(5,1,5)))if(!level.getBlockState(p).isAir())n++;return n;}
    private static void testExplosionProtection(ServerLevel level){
        Vec3 location=new Vec3(-12,160,-12);int before=countTerrain(level,location);
        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false,level.getServer());SwordImpact.explode(doll,owner,level,location);check(countTerrain(level,location)==before,"mobGriefing false preserves terrain");
        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true,level.getServer());cancelExplosion=true;SwordImpact.explode(doll,owner,level,location);cancelExplosion=false;check(countTerrain(level,location)==before,"normal NeoForge cancellation protects terrain");
    }
    private static void writeRestart(MinecraftServer server,CompoundTag saved)throws Exception{
        owner.setItemSlot(EquipmentSlot.FEET,sword);SwordFlightController.input(owner,0,true);check(SwordFlightController.active(owner),"restart snapshot has real temporary lease");
        CompoundTag marker=new CompoundTag();marker.putUUID("owner",owner.getUUID());marker.putUUID("weapon",identity);marker.putLong("clock",CombatWorldData.get(server).clock());marker.putLong("remaining",CombatWorldData.get(server).remaining(identity));marker.put("combat",saved);marker.put("player",owner.saveWithoutId(new CompoundTag()));
        NbtIo.writeCompressed(marker,Path.of("piston-sword-restart.dat"));SwordFlightController.stop(owner);
    }
    @SuppressWarnings("unchecked") private static void restart(MinecraftServer server)throws Exception{
        var marker=NbtIo.readCompressed(Path.of("piston-sword-restart.dat"),NbtAccounter.unlimitedHeap());var data=CombatWorldData.get(server);
        long delta=data.clock()-marker.getLong("clock");check(delta>=90&&delta<500,"fresh process advances the loaded saved-data clock");identity=marker.getUUID("weapon");check(data.remaining(identity)==marker.getLong("remaining")-delta,"new process retains exact remaining identity cooldown");
        var level=server.overworld();owner=FakePlayerFactory.get(level,new GameProfile(marker.getUUID("owner"),"SwordOwner"));owner.load(marker.getCompound("player"));
        check(owner.getPersistentData().contains(SwordFlightController.RESTORE_KEY),"crash-style temporary flight marker survived real file serialization");SwordFlightController.recoverOrphan(owner);check(!owner.getAbilities().mayfly&&!owner.getAbilities().flying&&!SwordFlightController.active(owner),"new process removes orphan survival flight abilities");
        var f=net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");f.setAccessible(true);players=(Map<UUID,ServerPlayer>)f.get(server.getPlayerList());players.put(owner.getUUID(),owner);
        var state=new TwoIGrimoireCombat();state.load(marker.getCompound("combat"),0);check(state.armed()&&identity.equals(WeaponData.identity(state.weapon()))&&state.age(owner,0)<0,"new process keeps sword identity and cancels interrupted演出");check(!state.begin(owner,level,true),"restart never bypasses cooldown or repeats terrain impact");players.remove(owner.getUUID());
        LogUtils.getLogger().info("PISTON SWORD RESTART CHECKS PASSED: real saved-data file exact deadline, weapon identity, no replayed impact, orphan ability recovery; remaining={}",data.remaining(identity));done=true;server.halt(false);
    }
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
}
