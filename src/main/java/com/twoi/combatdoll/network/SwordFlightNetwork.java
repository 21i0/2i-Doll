package com.twoi.combatdoll.network;

import com.twoi.combatdoll.TwoICombatDollMod;
import com.twoi.combatdoll.combat.SwordFlightController;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import java.util.UUID;

/** Clients send seven bounded buttons, never a coordinate, speed or ability value. */
public final class SwordFlightNetwork {
    private SwordFlightNetwork(){ }
    public static void register(PayloadRegistrar registrar){
        registrar.playToServer(Input.TYPE,Input.CODEC,(p,c)->c.enqueueWork(()->{
            if(c.player() instanceof ServerPlayer player)SwordFlightController.input(player,p.buttons,p.toggle);
        }));
        registrar.playToClient(State.TYPE,State.CODEC,(p,c)->c.enqueueWork(()->
                com.twoi.combatdoll.client.SwordFlightClient.receive(p)));
    }
    public static void send(ServerPlayer player,boolean active){
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,new State(player.getId(),player.getUUID(),active));
    }
    public static void send(ServerPlayer viewer,ServerPlayer player,boolean active){
        PacketDistributor.sendToPlayer(viewer,new State(player.getId(),player.getUUID(),active));
    }
    public record Input(int buttons,boolean toggle) implements CustomPacketPayload {
        public static final Type<Input> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(TwoICombatDollMod.MODID,"sword_flight_input"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Input> CODEC=StreamCodec.of((b,p)->{b.writeByte(p.buttons);b.writeBoolean(p.toggle);},b->new Input(b.readUnsignedByte(),b.readBoolean()));
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record State(int id,UUID uuid,boolean active) implements CustomPacketPayload {
        public static final Type<State> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(TwoICombatDollMod.MODID,"sword_flight_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf,State> CODEC=StreamCodec.of((b,p)->{b.writeVarInt(p.id);b.writeUUID(p.uuid);b.writeBoolean(p.active);},b->new State(b.readVarInt(),b.readUUID(),b.readBoolean()));
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
}
