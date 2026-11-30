package com.customdoll.yemen.init;
import com.customdoll.yemen.DollMod;
public final class ModItems {
public static final net.neoforged.neoforge.registries.DeferredRegister.Items ITEMS = net.neoforged.neoforge.registries.DeferredRegister.createItems(DollMod.MODID);
 public static final net.neoforged.neoforge.registries.DeferredItem<com.customdoll.yemen.content.item.DollItem> TWO_I_DOLL = ITEMS.register("yemen_doll", com.customdoll.yemen.content.item.DollItem::new);
}