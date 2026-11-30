package com.twoi.combatdoll.test;

import com.customdoll.magua.client.DollSeasideClient;
import com.customdoll.sishier.client.DollPipeClient;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

@EventBusSubscriber(modid="two_i_combat_doll",value=Dist.CLIENT)
public final class HeritageSceneClientChecks {
    private static final AtomicReference<Throwable> failure = new AtomicReference<>();
    private static volatile UUID magua, sishier;
    private static int ticks, elapsed, phase;
    private static boolean done;

    @SubscribeEvent public static void tick(ClientTickEvent.Post ignored) {
        if (done || !Boolean.getBoolean("two_i_combat_doll.heritage_scene_test")) return;
        Minecraft mc = Minecraft.getInstance();
        try {
            check(++ticks < 2800, "timeout at phase " + phase);
            if (failure.get() != null) throw new AssertionError("Integrated server", failure.get());
            if (mc.getOverlay() != null) return;
            if (phase == 0 && mc.screen != null) {
                mc.options.pauseOnLostFocus = false;
                mc.options.renderDistance().set(4);
                mc.options.fov().set(50);
                mc.options.hideGui = true;
                var settings = new LevelSettings("Companion interaction checks", GameType.CREATIVE, false,
                        Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
                phase = 1;
                mc.createWorldOpenFlows().createFreshLevel("heritage-" + System.currentTimeMillis(), settings,
                        new WorldOptions(7234,false,false), access -> access.registryOrThrow(Registries.WORLD_PRESET)
                        .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
                return;
            }
            if (mc.player == null || mc.level == null || mc.gameMode == null || mc.screen != null) return;
            if (phase == 1) {
                phase = 2;
                var server = mc.getSingleplayerServer();
                UUID ownerId = mc.player.getUUID();
                server.execute(() -> {
                    try {
                        var player = server.getPlayerList().getPlayer(ownerId);
                        var level = player.serverLevel();
                        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,server);
                        level.setDayTime(12850);
                        for (var pos : BlockPos.betweenClosed(-22,-60,-26,22,-60,7)) {
                            boolean shore = pos.getZ() > 1 || pos.getZ() >= -1 && Math.abs(pos.getX()) <= 1;
                            var ground = shore ? Blocks.ANDESITE : Blocks.WATER;
                            level.setBlock(pos, ground.defaultBlockState(), 2);
                        }
                        player.connection.teleport(0.4,-59,2.85,172,22);
                        var doll = com.customdoll.magua.init.ModEntities.TWO_I_DOLL.get().create(level);
                        doll.initialize(ownerId,new ItemStack(com.customdoll.magua.init.ModItems.TWO_I_DOLL.get()));
                        doll.moveTo(0,-59,0,3,0); level.addFreshEntity(doll); magua=doll.getUUID();
                        var second = com.customdoll.sishier.init.ModEntities.TWO_I_DOLL.get().create(level);
                        second.initialize(ownerId,new ItemStack(com.customdoll.sishier.init.ModItems.TWO_I_DOLL.get()));
                        second.moveTo(2.5,-59,2.5,20,0); level.addFreshEntity(second); sishier=second.getUUID();
                    } catch(Throwable e) { failure.set(e); }
                });
                return;
            }
            elapsed++;
            Entity first = find(mc,magua), second=find(mc,sishier);
            if (phase==2 && first!=null && second!=null && elapsed>25) {
                mc.gameMode.attack(mc.player,first);
                elapsed=0; phase=3;
            } else if (phase==3 && elapsed>25 && DollSeasideClient.hasSound() && DollSeasideClient.renderedSeasideFrames()>0) {
                try (var shot=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                    shot.writeToFile(mc.gameDirectory.toPath().resolve("magua-seaside.png"));
                }
                mc.gameMode.attack(mc.player,first);
                mc.gameMode.attack(mc.player,second);
                elapsed=0; phase=4;
            } else if (phase==4 && elapsed>12 && DollPipeClient.hasSound()) {
                check(DollSeasideClient.activeCount()==1 && DollPipeClient.activeCount()==1,"one simultaneous session per doll");
                var server=mc.getSingleplayerServer();
                server.execute(()->{
                    try {
                        var owner=server.getPlayerList().getPlayers().getFirst();
                        var doll=(com.customdoll.magua.content.entity.DollEntity)owner.serverLevel().getEntity(magua);
                        check(doll!=null && doll.reclaim(owner),"owner recalls performing Magua");
                    } catch(Throwable e) { failure.set(e); }
                });
                elapsed=0; phase=5;
            } else if (phase==5 && elapsed>120 && !DollPipeClient.hasSound() && !DollSeasideClient.hasSound()) {
                done=true;
                LogUtils.getLogger().info("HERITAGE SCENE CLIENT CHECKS PASSED: both player attacks; Magua rendered alongside tracked music; overlap suppression, pipe playback, natural completion and recall cleanup");
                mc.stop();
            }
        } catch(Throwable e) {done=true;LogUtils.getLogger().error("HERITAGE SCENE CLIENT CHECKS FAILED phase="+phase,e);mc.stop();}
    }

    private static Entity find(Minecraft mc,UUID id) {
        if (id!=null) for(var entity:mc.level.entitiesForRendering()) if(id.equals(entity.getUUID())) return entity;
        return null;
    }
    private static void check(boolean value,String reason) {if(!value)throw new AssertionError(reason);}
}

