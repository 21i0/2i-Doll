package com.twoi.combatdoll.item;

import com.twoi.combatdoll.combat.WeaponData;
import com.twoi.combatdoll.combat.WeaponKind;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import java.util.List;

/** One real weapon stack, also accepted by the vanilla boots slot. No invisible duplicate mount. */
public final class SwordWeaponItem extends ArcanaWeaponItem implements Equipable {
    public SwordWeaponItem(){super(WeaponKind.SWORD);}
    @Override public EquipmentSlot getEquipmentSlot(){return EquipmentSlot.FEET;}
    @Override public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack){
        var id=ResourceLocation.fromNamespaceAndPath("two_i_combat_doll","triune_sword_boots");
        return ItemAttributeModifiers.builder()
                .add(Attributes.ARMOR,new AttributeModifier(id,3,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.FEET)
                .add(Attributes.ARMOR_TOUGHNESS,new AttributeModifier(id,3,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.FEET)
                .add(Attributes.KNOCKBACK_RESISTANCE,new AttributeModifier(id,.1,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.FEET).build();
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        var stack=player.getItemInHand(hand);
        var binding=WeaponData.tag(stack);
        if(binding.hasUUID("owner")&&!binding.getUUID("owner").equals(player.getUUID())){
            if(!level.isClientSide)player.displayClientMessage(Component.translatable("message.two_i_combat_doll.owner_only"),true);
            return InteractionResultHolder.fail(stack);
        }
        return player.isShiftKeyDown()?swapWithEquipmentSlot(this,level,player,hand):super.use(level,player,hand);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
        lines.add(Component.translatable("item.two_i_combat_doll.triune_sword.tooltip"));
        lines.add(Component.translatable("item.two_i_combat_doll.triune_sword.flight"));
    }
}
