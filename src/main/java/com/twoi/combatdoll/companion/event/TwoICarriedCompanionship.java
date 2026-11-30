package com.twoi.combatdoll.companion.event;

import com.twoi.combatdoll.companion.UselessStretcherMod;
import com.twoi.combatdoll.companion.content.entity.TwoIDollMemory;
import com.twoi.combatdoll.companion.content.entity.TwoICompanionshipData;
import com.twoi.combatdoll.companion.compat.TwoICuriosCompat;
import com.twoi.combatdoll.companion.content.item.TwoIDollItem;
import com.twoi.combatdoll.companion.init.ModItems;
import com.twoi.combatdoll.companion.init.StretcherComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Equipped dolls, checked every five seconds. Only an earned reward updates the bond component. */
@EventBusSubscriber(modid = UselessStretcherMod.MODID)
public final class TwoICarriedCompanionship {
    private TwoICarriedCompanionship() { }
    private static final EquipmentSlot[] CARRIED_SLOTS =
            {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD};

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()) return;
        long time = player.level().getGameTime();
        if (time % TwoICompanionshipData.CHECK_INTERVAL != 0) return;
        // A stable item ID selects server SavedData; ticking never rewrites item memory.
        for (EquipmentSlot slot : CARRIED_SLOTS) {
            sampleCarried(player, player.getItemBySlot(slot), time);
        }
        if (net.neoforged.fml.ModList.get().isLoaded("curios")) TwoICuriosCompat.sampleEquipped(player, time);
    }

    /** Shared with optional Curios slots; SavedData rejects a second sample of one ID in the same tick. */
    public static void sampleCarried(ServerPlayer player, ItemStack stack, long time) {
        if (!stack.is(ModItems.TWO_I_DOLL.get())) return;
        com.twoi.combatdoll.companion.content.entity.LegacyTwoIData.importComponents(stack);
        // Legacy stacks bind to their first holder. Carrying someone else's doll earns no bond.
        java.util.UUID owner = stack.get(StretcherComponents.TWO_I_OWNER.get());
        if (owner == null) stack.set(StretcherComponents.TWO_I_OWNER.get(), player.getUUID());
        else if (!owner.equals(player.getUUID())) return;
        java.util.UUID id = TwoIDollItem.ensureIdentity(stack);
        TwoIDollMemory memory = stack.getOrDefault(StretcherComponents.TWO_I_MEMORY.get(), TwoIDollMemory.empty());
        var data = TwoICompanionshipData.get(player.serverLevel().getServer());
        var sample = data.sample(id, memory, time);
        if (sample.awarded()) {
            stack.set(StretcherComponents.TWO_I_BOND.get(), Math.min(100, TwoIDollItem.getBond(stack) + 1));
            player.displayClientMessage(Component.translatable("msg.two_i_combat_doll.two_i.companionship"), true);
        }
    }
}
