package com.customdoll.fenghua.content;

import com.customdoll.fenghua.DollMod;
import com.customdoll.fenghua.content.blockentity.DollDisplayBlockEntity;
import com.customdoll.fenghua.content.entity.DollEntity;
import com.customdoll.fenghua.init.ModItems;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;

@EventBusSubscriber(modid = DollMod.MODID)
public final class DollProtection {
    @SubscribeEvent public static void adjustCrank(AttackEntityEvent event) {
        if (!(event.getTarget() instanceof DollEntity doll) || !event.getEntity().isShiftKeyDown()
                || !ModList.get().isLoaded("create")) return;
        doll.adjustCrank(event.getEntity());
        // Keep the client swing and attack packet available to the server.
        if (!doll.level().isClientSide) event.setCanceled(true);
    }

    @SubscribeEvent public static void breakBlock(BlockEvent.BreakEvent event) {
        if (event.getLevel().getBlockEntity(event.getPos()) instanceof DollDisplayBlockEntity display
                && !DollOwnership.mayUse(display.copyDoll(), event.getPlayer())) {
            event.setCanceled(true);
            DollOwnership.deny(event.getPlayer());
        }
    }
    @SubscribeEvent public static void equipped(LivingEquipmentChangeEvent event) {
        if (!event.getEntity().level().isClientSide && event.getEntity() instanceof Player p
                && event.getTo().is(ModItems.TWO_I_DOLL.get()) && DollOwnership.mayUse(event.getTo(), p))
            DollOwnership.claim(event.getTo(), p);
    }
}
