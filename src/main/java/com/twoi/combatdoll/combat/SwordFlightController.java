package com.twoi.combatdoll.combat;

import com.twoi.combatdoll.TwoICombatDollMod;
import com.twoi.combatdoll.item.SwordWeaponItem;
import com.twoi.combatdoll.network.SwordFlightNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;

/** Temporary flight lease tied to the actual feet stack; no game mode or permanent ability grant. */
@EventBusSubscriber(modid=TwoICombatDollMod.MODID)
public final class SwordFlightController {
    public static final String RESTORE_KEY="twoi_sword_flight_restore";
    public static final int FORWARD=1,BACK=2,LEFT=4,RIGHT=8,UP=16,DOWN=32,FAST=64;
    private static final Map<ServerPlayer,Lease> ACTIVE=new IdentityHashMap<>();
    private static final Map<ServerPlayer,Long> TOGGLE_AT=new WeakHashMap<>();
    private static final class Lease {
        final UUID weapon;final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension;
        final boolean mayfly,flying;final int mode;int buttons;long inputAt,lastPacket=-1;
        Lease(ServerPlayer player,UUID weapon){this.weapon=weapon;dimension=player.level().dimension();mayfly=player.getAbilities().mayfly;flying=player.getAbilities().flying;mode=player.gameMode.getGameModeForPlayer().getId();}
    }
    private SwordFlightController(){ }
    public static ItemStack feet(Player player){return player.getItemBySlot(EquipmentSlot.FEET);}
    public static boolean equipped(Player player){return feet(player).getItem() instanceof SwordWeaponItem;}
    public static boolean active(Player player){
        return player.level().isClientSide()?com.twoi.combatdoll.client.SwordFlightClient.active(player):ACTIVE.containsKey(player);
    }
    public static boolean permitted(Player player){
        if(!equipped(player)||!player.isAlive()||player.isRemoved()||player.isSpectator()||player.isPassenger()
                ||player.isFallFlying()||player.isSleeping())return false;
        var binding=WeaponData.tag(feet(player));
        return !binding.hasUUID("owner")||binding.getUUID("owner").equals(player.getUUID());
    }
    public static void input(ServerPlayer player,int buttons,boolean toggle){
        if((buttons&~127)!=0)return;
        long clock=player.getServer().getTickCount();
        if(toggle){
            long previous=TOGGLE_AT.getOrDefault(player,Long.MIN_VALUE/2);
            if(clock-previous<8)return;
            TOGGLE_AT.put(player,clock);
            if(ACTIVE.containsKey(player)){stop(player);return;}
            if(!permitted(player)||Chronostasis.frozen(player)){SwordFlightNetwork.send(player,false);return;}
            var stack=feet(player);UUID id=WeaponData.ensure(stack);
            var own=WeaponData.tag(stack);own.putUUID("owner",player.getUUID());WeaponData.write(stack,own);
            Lease lease=new Lease(player,id);ACTIVE.put(player,lease);
            CompoundTag restore=new CompoundTag();restore.putBoolean("mayfly",lease.mayfly);restore.putBoolean("flying",lease.flying);restore.putInt("mode",lease.mode);
            player.getPersistentData().put(RESTORE_KEY,restore);
            player.getAbilities().mayfly=true;player.getAbilities().flying=true;player.onUpdateAbilities();
            player.fallDistance=0;player.setDeltaMovement(Vec3.ZERO);player.getInventory().setChanged();
            SwordFlightNetwork.send(player,true);
        }
        Lease lease=ACTIVE.get(player);if(lease==null)return;
        // At most one accepted input update per server tick, even for a modified client.
        if(lease.lastPacket==clock)return;
        lease.lastPacket=clock;lease.buttons=buttons;lease.inputAt=clock;
    }
    public static Vec3 velocity(Player player){
        int buttons;
        if(player.level().isClientSide())buttons=com.twoi.combatdoll.client.SwordFlightClient.buttons();
        else {
            Lease lease=ACTIVE.get(player);if(lease==null)return Vec3.ZERO;
            buttons=player.getServer().getTickCount()-lease.inputAt>10?0:lease.buttons;
        }
        return velocity(player.getYRot(),buttons);
    }
    /** A direction calculation shared by prediction and authority, with no accumulated momentum. */
    public static Vec3 velocity(float yaw,int buttons){
        int forward=((buttons&FORWARD)!=0?1:0)-((buttons&BACK)!=0?1:0);
        int strafe=((buttons&LEFT)!=0?1:0)-((buttons&RIGHT)!=0?1:0);
        int up=((buttons&UP)!=0?1:0)-((buttons&DOWN)!=0?1:0);
        double radians=yaw*Math.PI/180;
        Vec3 vector=new Vec3(strafe*Math.cos(radians)-forward*Math.sin(radians),up,
                forward*Math.cos(radians)+strafe*Math.sin(radians));
        if(vector.lengthSqr()>1)vector=vector.normalize();
        return vector.scale((buttons&FAST)!=0?.65:.42);
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        long clock=event.getServer().getTickCount();
        for(var player:List.copyOf(ACTIVE.keySet())){
            if(player.getServer()!=event.getServer())continue;
            Lease lease=ACTIVE.get(player);
            if(!permitted(player)||!Objects.equals(lease.weapon,WeaponData.identity(feet(player)))||player.level().dimension()!=lease.dimension){stop(player);continue;}
            player.fallDistance=0;
            // Normal flying permission avoids vanilla floating kicks; local travel is still collision-based.
            if(!player.getAbilities().mayfly||!player.getAbilities().flying){player.getAbilities().mayfly=true;player.getAbilities().flying=true;player.onUpdateAbilities();}
            player.setDeltaMovement(Chronostasis.frozen(player)?Vec3.ZERO:velocity(player));
        }
    }
    public static void stop(ServerPlayer player){
        Lease lease=ACTIVE.remove(player);
        if(lease!=null)restore(player,lease.mayfly,lease.flying,lease.mode);
        else recoverOrphan(player);
        player.fallDistance=0;player.setDeltaMovement(Vec3.ZERO);SwordFlightNetwork.send(player,false);
    }
    private static void restore(ServerPlayer player,boolean previousMayfly,boolean previousFlying,int previousMode){
        var abilities=player.getAbilities();
        boolean modeFlight=player.isCreative()||player.isSpectator();
        boolean sameMode=player.gameMode.getGameModeForPlayer().getId()==previousMode;
        abilities.mayfly=modeFlight||sameMode&&previousMayfly;
        abilities.flying=player.isSpectator()||(abilities.mayfly&&sameMode&&previousFlying);
        player.getPersistentData().remove(RESTORE_KEY);player.onUpdateAbilities();
    }
    public static void recoverOrphan(ServerPlayer player){
        if(!player.getPersistentData().contains(RESTORE_KEY))return;
        var restore=player.getPersistentData().getCompound(RESTORE_KEY);
        restore(player,restore.getBoolean("mayfly"),restore.getBoolean("flying"),restore.getInt("mode"));
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event){if(event.getEntity() instanceof ServerPlayer player){recoverOrphan(player);SwordFlightNetwork.send(player,false);}}
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){if(event.getEntity() instanceof ServerPlayer player){stop(player);TOGGLE_AT.remove(player);}}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event){if(event.getEntity() instanceof ServerPlayer player)stop(player);}
    @SubscribeEvent public static void clone(PlayerEvent.Clone event){
        if(event.getOriginal() instanceof ServerPlayer original)stop(original);
        if(event.getEntity() instanceof ServerPlayer player)recoverOrphan(player);
    }
    @SubscribeEvent public static void track(PlayerEvent.StartTracking event){if(event.getEntity() instanceof ServerPlayer viewer&&event.getTarget() instanceof ServerPlayer player)SwordFlightNetwork.send(viewer,player,active(player));}
    @SubscribeEvent public static void stopping(ServerStoppingEvent event){for(var player:List.copyOf(ACTIVE.keySet()))if(player.getServer()==event.getServer())stop(player);}
}
