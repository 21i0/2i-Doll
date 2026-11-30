package com.twoi.combatdoll.client;

import com.twoi.combatdoll.TwoICombatDollMod;
import com.twoi.combatdoll.combat.SwordFlightController;
import com.twoi.combatdoll.network.SwordFlightNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

/** Event-only input: changed buttons or a five-tick heartbeat, no per-frame network traffic. */
@EventBusSubscriber(modid=TwoICombatDollMod.MODID,value=Dist.CLIENT)
public final class SwordFlightClient {
    private static final Set<UUID> ACTIVE=new HashSet<>();
    private static net.minecraft.client.multiplayer.ClientLevel level;
    private static int tick,lastJump=-100,lastSentTick,lastButtons=-1,buttons;
    private static boolean jumpWasDown;
    private SwordFlightClient(){ }
    public static void receive(SwordFlightNetwork.State state){
        currentLevel();if(state.active())ACTIVE.add(state.uuid());else ACTIVE.remove(state.uuid());
    }
    public static boolean active(Player player){return ACTIVE.contains(player.getUUID())&&SwordFlightController.equipped(player);}
    public static int buttons(){return buttons;}
    private static void currentLevel(){
        var current=Minecraft.getInstance().level;
        if(level!=current){ACTIVE.clear();level=current;lastJump=-100;lastButtons=-1;jumpWasDown=false;buttons=0;}
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Pre event){
        currentLevel();tick++;
        var mc=Minecraft.getInstance();var player=mc.player;
        if(player==null||mc.getConnection()==null)return;
        if(!SwordFlightController.equipped(player)){ACTIVE.remove(player.getUUID());buttons=0;lastJump=-100;jumpWasDown=false;return;}
        boolean input=mc.screen==null&&!mc.isPaused();
        boolean jump=input&&mc.options.keyJump.isDown();
        boolean toggle=false;
        if(jump&&!jumpWasDown){
            if(tick-lastJump<=7){toggle=true;lastJump=-100;}else lastJump=tick;
        }
        jumpWasDown=jump;
        buttons=0;
        if(input){
            if(mc.options.keyUp.isDown())buttons|=SwordFlightController.FORWARD;
            if(mc.options.keyDown.isDown())buttons|=SwordFlightController.BACK;
            if(mc.options.keyLeft.isDown())buttons|=SwordFlightController.LEFT;
            if(mc.options.keyRight.isDown())buttons|=SwordFlightController.RIGHT;
            if(jump)buttons|=SwordFlightController.UP;
            if(mc.options.keyShift.isDown())buttons|=SwordFlightController.DOWN;
            if(mc.options.keySprint.isDown())buttons|=SwordFlightController.FAST;
        }
        if(toggle||active(player)&&(buttons!=lastButtons||tick-lastSentTick>=5)){
            PacketDistributor.sendToServer(new SwordFlightNetwork.Input(buttons,toggle));lastButtons=buttons;lastSentTick=tick;
        }
    }
}
