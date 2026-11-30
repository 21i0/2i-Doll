package com.twoi.combatdoll.compat;

import com.customdoll.piston.content.DollOwnership;
import com.customdoll.piston.init.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import java.util.ArrayList;
import java.util.List;

/** One-way recovery of retired inventory keys. No work UI, equipment or new deposits. */
public final class LegacyPistonDataRecovery {
    private static final String WORK="HuoshaiWork",HELD="HuoshaiHeldItem";
    private static final List<String> SLOTS=slots();
    private LegacyPistonDataRecovery(){ }
    private static List<String> slots(){
        var keys=new ArrayList<String>(36);
        keys.addAll(List.of("Tool","ToolAxe","ToolPickaxe","ToolHoe","ToolSword"));
        for(int i=0;i<4;i++)keys.add("Armor"+i);
        for(int i=0;i<27;i++)keys.add("Bag"+i);
        return List.copyOf(keys);
    }
    private static CompoundTag root(ItemStack doll){return doll.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();}
    public static boolean hasPending(ItemStack doll){
        if(doll.isEmpty())return false;
        var root=root(doll);if(root.contains(HELD,Tag.TAG_COMPOUND))return true;
        var work=root.getCompound(WORK);
        return SLOTS.stream().anyMatch(key->work.contains(key,Tag.TAG_COMPOUND));
    }
    /** Called only from the actual held doll's ordinary use. Shift-use stays deployment/weapon recall. */
    public static boolean claim(Player player,ItemStack doll){
        if(!doll.is(ModItems.TWO_I_DOLL.get())||!hasPending(doll))return false;
        if(player.level().isClientSide)return true;
        if(!player.isAlive()||player.isSpectator()||!player.getUUID().equals(DollOwnership.get(doll)))return true;
        if(player.getMainHandItem()!=doll&&player.getOffhandItem()!=doll)return true;
        var root=root(doll);var work=root.getCompound(WORK);
        // No Tool-kind fallback: legacy Tool is a single real slot, not four tools.
        for(int i=-1;i<SLOTS.size();i++){
            String key=i<0?HELD:SLOTS.get(i);var source=i<0?root:work;
            if(!source.contains(key,Tag.TAG_COMPOUND))continue;
            ItemStack decoded=ItemStack.parseOptional(player.registryAccess(),source.getCompound(key));
            // Missing providers or invalid components keep their original bytes for later recovery.
            if(decoded.isEmpty())continue;
            int slot=player.getInventory().getFreeSlot();
            if(slot<0){player.displayClientMessage(Component.translatable("message.piston.legacy_full"),true);return true;}
            int count=Math.min(decoded.getCount(),Math.min(64,decoded.getMaxStackSize()));
            if(count<1)continue;
            ItemStack returned=decoded.copyWithCount(count);decoded.shrink(count);
            if(decoded.isEmpty())source.remove(key);else source.put(key,decoded.save(player.registryAccess()));
            if(i>=0)root.put(WORK,work);
            // Both source doll and destination are in the same authoritative player inventory.
            // Consume this exact source key before delivery; never spawn a dropped duplicate.
            doll.set(DataComponents.CUSTOM_DATA,CustomData.of(root));
            player.getInventory().setItem(slot,returned);player.getInventory().setChanged();
            player.displayClientMessage(Component.translatable("message.piston.legacy_recovered",returned.getHoverName(),count),true);
            return true;
        }
        player.displayClientMessage(Component.translatable("message.piston.legacy_unresolved"),true);
        return true;
    }
}
