package com.twoi.combatdoll.test;

import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import com.twoi.combatdoll.TwoICombatDollMod;
import com.twoi.combatdoll.client.*;
import com.twoi.combatdoll.combat.*;
import com.customdoll.piston.content.entity.DollEntity;
import com.customdoll.piston.init.ModEntities;
import com.customdoll.piston.init.ModItems;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.opengl.GL11;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.*;

/** Isolated real integrated client; inert unless its one dedicated property is enabled. */
@EventBusSubscriber(modid=TwoICombatDollMod.MODID,value=Dist.CLIENT)
public final class PistonSwordClientChecks {
    private static final String RUN=Long.toString(System.currentTimeMillis());
    private static final AtomicReference<Throwable> FAILURE=new AtomicReference<>();
    private static final AtomicInteger READY=new AtomicInteger(),WRITES=new AtomicInteger();
    private static final AtomicReference<UUID> ACTOR=new AtomicReference<>();
    private static final Map<String,Object> EVIDENCE=new LinkedHashMap<>();
    private static final Set<String> SHOTS=new LinkedHashSet<>();
    private static boolean requested,done,spellSeen;
    private static int ticks,phase,wait,startFloor,startPost,maxVertices;
    private static CameraType originalCamera;
    private static boolean originalHud,originalPause;
    private static int originalFov;
    private PistonSwordClientChecks(){ }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(!Boolean.getBoolean("two_i_combat_doll.piston_sword_client_test")||done)return;
        var mc=Minecraft.getInstance();
        try{
            check(++ticks<6000,"client fixture timed out phase="+phase);
            if(FAILURE.get()!=null)throw new AssertionError("integrated server fixture",FAILURE.get());
            if(mc.getOverlay()!=null)return;
            if(!requested){
                if(mc.screen==null)return;
                check(!Boolean.getBoolean("two_i_combat_doll.client_test"),"old broad auto-client checks disabled");
                requested=true;originalCamera=mc.options.getCameraType();originalHud=mc.options.hideGui;
                originalFov=mc.options.fov().get();originalPause=mc.options.pauseOnLostFocus;
                mc.options.pauseOnLostFocus=false;mc.options.hideGui=true;mc.options.fov().set(90);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                String world="piston-sword-visual-"+System.currentTimeMillis();EVIDENCE.put("world",world);
                EVIDENCE.put("type","real isolated integrated Minecraft client; native Screenshot.grab");
                var rules=new GameRules();
                mc.createWorldOpenFlows().createFreshLevel(world,
                        new LevelSettings("Piston sword focused regression",GameType.CREATIVE,false,Difficulty.NORMAL,true,rules,WorldDataConfiguration.DEFAULT),
                        new WorldOptions(211109L,false,false),
                        access->access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),mc.screen);
                return;
            }
            if(mc.player==null||mc.level==null||mc.getSingleplayerServer()==null)return;
            if(phase==0){if(mc.screen!=null)return;phase=1;server(mc,()->prepare(owner(mc)));return;}
            if(phase==1){
                if(READY.get()!=1||mc.screen!=null)return;
                LivingEntity doll=find(mc);if(doll==null||!CombatActors.state(doll).armed())return;
                if(++wait<45)return;
                look(mc,0,10);mc.options.fov().set(58);
                if(wait<52)return;
                check(PistonSwordFlightRenderer.riding(doll),"armed companion has visible supporting sword");
                shot(mc,"01-doll-sword-flight",-1);
                phase=2;wait=0;server(mc,()->start(owner(mc)));return;
            }
            if(phase==2){
                LivingEntity doll=find(mc);if(doll==null)return;
                float age=CombatActors.state(doll).age(doll,mc.getTimer().getGameTimeDeltaPartialTick(true));
                mc.options.fov().set(90);maxVertices=Math.max(maxVertices,TwoIArcanaRenderer.lastVertices());
                if(age>=0){
                    spellSeen=true;
                    if(age<50){look(mc,0,16);if(age>=34&&age<49)shot(mc,"02-floor-blade-formation",age);}
                    else if(age<118){look(mc,0,-16);if(age>=78&&age<95)shot(mc,"03-swords-vortex",age);}
                    else if(age<144){look(mc,0,-12);if(age>=129&&age<140)shot(mc,"04-giant-sword-descent",age);}
                    else if(age<181){look(mc,0,-4);if(age>=148&&age<164)shot(mc,"05-giant-sword-impact",age);}
                    if(age>=40&&age<175)check(TwoIArcanaRenderer.skyTaken(),"actual sword domain takes the sky");
                    return;
                }
                if(!spellSeen)return;
                check(SHOTS.containsAll(Set.of("02-floor-blade-formation","03-swords-vortex","04-giant-sword-descent","05-giant-sword-impact")),"all four real spell phases captured");
                check(TwoIArcanaRenderer.floorFrames()>startFloor+12,"real terrain replacement pass rendered");
                check(TwoIArcanaPost.processedFrames()>startPost+12,"real post chain rendered");
                check(!TwoIArcanaRenderer.skyTaken()&&!ClientTimeStop.active(),"sky/time-stop state restored");
                check(GL11.glGetError()==GL11.GL_NO_ERROR,"clean GL state after sword scene");
                EVIDENCE.put("maxReportedCustomVertices",maxVertices);
                phase=3;wait=0;return;
            }
            if(phase==3){
                if(++wait<15)return;
                look(mc,0,10);shot(mc,"06-world-restored",-1);
                phase=5;wait=0;server(mc,()->{
                    var player=owner(mc);player.setItemSlot(EquipmentSlot.FEET,new ItemStack(TwoICombatDollMod.SWORD.get()));
                    player.connection.teleport(0,104,-8,0,12);
                    SwordFlightController.input(player,0,true);READY.set(3);
                });return;
            }
            if(phase==5){
                if(READY.get()!=3||!SwordFlightController.active(mc.player))return;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.options.hideGui=true;mc.options.fov().set(60);look(mc,0,16);
                if(++wait<22)return;
                check(PistonSwordFlightRenderer.riding(mc.player),"real player flight support active");
                shot(mc,"08-player-sword-flight",-1);
                phase=6;wait=0;server(mc,()->{
                    var player=owner(mc);SwordFlightController.stop(player);
                    var sword=player.getItemBySlot(EquipmentSlot.FEET);player.setItemSlot(EquipmentSlot.FEET,ItemStack.EMPTY);
                    player.setItemInHand(InteractionHand.MAIN_HAND,sword);player.getInventory().setChanged();READY.set(4);
                });return;
            }
            if(phase==6){
                if(READY.get()!=4||SwordFlightController.active(mc.player)||!mc.player.getMainHandItem().is(TwoICombatDollMod.SWORD.get()))return;
                mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.hideGui=false;mc.options.fov().set(70);look(mc,0,7);
                if(++wait<20)return;
                shot(mc,"09-sword-in-hand",-1);phase=7;wait=0;return;
            }
            if(phase==7){
                if(++wait<30||WRITES.get()>0)return;
                for(String name:SHOTS){
                    Path shot=evidence().resolve("runtime-client-"+RUN).resolve("screenshots").resolve(name+".png");
                    check(Files.isRegularFile(shot)&&Files.size(shot)>1000,"native screenshot really saved: "+name);
                }
                EVIDENCE.put("status","passed");EVIDENCE.put("shots",new ArrayList<>(SHOTS));
                EVIDENCE.put("fullStandaloneRegression",false);
                Files.createDirectories(evidence());
                Files.writeString(evidence().resolve("runtime-client-result-"+RUN+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(EVIDENCE));
                LogUtils.getLogger().info("PISTON SWORD CLIENT CHECKS PASSED: real flight, four spell phases, terrain/post passes, player boots flight, item and render-state restoration; shots={}",SHOTS.size());
                finish(mc);
            }
        }catch(Throwable error){
            LogUtils.getLogger().error("PISTON SWORD CLIENT CHECKS FAILED phase="+phase,error);
            EVIDENCE.put("status","failed");EVIDENCE.put("phase",phase);EVIDENCE.put("error",error.toString());
            try{Files.createDirectories(evidence());Files.writeString(evidence().resolve("runtime-client-result-"+RUN+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(EVIDENCE));}catch(Exception ignored){ }
            finish(mc);
        }
    }
    private static void prepare(ServerPlayer player){
        var level=player.serverLevel();level.setDayTime(6000);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,level.getServer());
        for(int x=-26;x<=26;x++)for(int z=-26;z<=36;z++){
            var block=(x<-4&&z>0)?(Math.floorMod(x+z,2)==0?Blocks.YELLOW_CONCRETE:Blocks.MAGENTA_CONCRETE):Blocks.STONE_BRICKS;
            level.setBlock(new BlockPos(x,99,z),block.defaultBlockState(),2);
        }
        player.getInventory().clearContent();player.connection.teleport(0,100,-4,0,10);
        var doll=ModEntities.TWO_I_DOLL.get().create(level);check(doll!=null,"piston entity registration");
        doll.initialize(player.getUUID(),new ItemStack(ModItems.TWO_I_DOLL.get()));doll.moveTo(0,100,0,0,0);
        check(level.addFreshEntity(doll),"piston companion joins actual server");ACTOR.set(doll.getUUID());
        var drop=new ItemEntity(level,0,100,0,new ItemStack(TwoICombatDollMod.SWORD.get()));drop.setThrower(player);level.addFreshEntity(drop);
        WeaponEquipment.collect(doll);check(CombatActors.state(doll).armed()&&CombatActors.state(doll).kind()==WeaponKind.SWORD,"actual owner-thrown sword collected");
        READY.set(1);
    }
    private static void start(ServerPlayer player){
        var level=player.serverLevel();var doll=(DollEntity)level.getEntity(ACTOR.get());
        player.connection.teleport(0,104,-18,0,-10);player.getAbilities().mayfly=true;player.getAbilities().flying=true;player.onUpdateAbilities();
        doll.setYRot(0);doll.yBodyRot=0;
        for(int i=0;i<3;i++){
            var zombie=EntityType.ZOMBIE.create(level);zombie.setNoAi(true);zombie.setPos((i-1)*2,100,14);
            zombie.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));level.addFreshEntity(zombie);
        }
        check(CombatActors.state(doll).begin(doll,level,true),"real authoritative sword scene starts");
        startFloor=TwoIArcanaRenderer.floorFrames();startPost=TwoIArcanaPost.processedFrames();
    }
    private static Path evidence(){return Path.of(System.getProperty("two_i_combat_doll.piston_sword_evidence_dir","verification/piston-sword-20261109")).toAbsolutePath();}
    private static ServerPlayer owner(Minecraft mc){return mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());}
    private static LivingEntity find(Minecraft mc){for(var entity:mc.level.entitiesForRendering())if(entity.getUUID().equals(ACTOR.get()))return (LivingEntity)entity;return null;}
    private static void look(Minecraft mc,float yaw,float pitch){mc.player.setYRot(yaw);mc.player.yRotO=yaw;mc.player.setXRot(pitch);mc.player.xRotO=pitch;}
    private static void server(Minecraft mc,Runnable action){mc.getSingleplayerServer().execute(()->{try{action.run();}catch(Throwable error){FAILURE.set(error);}});}
    private static void shot(Minecraft mc,String name,float age)throws Exception{
        if(!SHOTS.add(name))return;
        Path target=evidence().resolve("runtime-client-"+RUN);Files.createDirectories(target);WRITES.incrementAndGet();
        Screenshot.grab(target.toFile(),name+".png",mc.getMainRenderTarget(),message->{
            LogUtils.getLogger().info("PISTON NATIVE SCREENSHOT {} actualClientAge={} result={}",name,age,message.getString());WRITES.decrementAndGet();
        });
        EVIDENCE.put(name,Map.of("actualClientAge",age,"path",target.resolve("screenshots").resolve(name+".png").toString()));
    }
    private static void finish(Minecraft mc){
        done=true;
        if(originalCamera!=null){mc.options.setCameraType(originalCamera);mc.options.hideGui=originalHud;mc.options.fov().set(originalFov);mc.options.pauseOnLostFocus=originalPause;}
        mc.stop();
    }
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
