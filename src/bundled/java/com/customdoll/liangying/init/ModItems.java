package com.customdoll.liangying.init;
import com.customdoll.liangying.DollMod;
public final class ModItems {
public static final net.neoforged.neoforge.registries.DeferredRegister.Items ITEMS = net.neoforged.neoforge.registries.DeferredRegister.createItems(DollMod.MODID);
 public static final net.neoforged.neoforge.registries.DeferredItem<com.customdoll.liangying.content.item.DollItem> TWO_I_DOLL = ITEMS.register("liangying_doll", com.customdoll.liangying.content.item.DollItem::new);
}