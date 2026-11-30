package com.customdoll.piston;
import com.customdoll.piston.init.*;
import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.IEventBus;
@Mod(DollMod.MODID)
public final class DollMod {
 public static final String MODID = "piston";
 public DollMod(IEventBus bus) {
  com.twoi.combatdoll.compat.LegacyPistonWorkArea.register(bus);
  // Registry aliases are passive save compatibility, not the retired r40 work system.
  if (!net.neoforged.fml.ModList.get().isLoaded("huoshai")) {
   var oldDoll=net.minecraft.resources.ResourceLocation.parse("huoshai:huoshai_doll");
   var doll=net.minecraft.resources.ResourceLocation.parse("piston:piston_doll");
   var oldDisplay=net.minecraft.resources.ResourceLocation.parse("huoshai:huoshai_display");
   var display=net.minecraft.resources.ResourceLocation.parse("piston:piston_display");
   ModItems.ITEMS.addAlias(oldDoll,doll);
   ModEntities.ENTITIES.addAlias(oldDoll,doll);
   ModBlocks.BLOCKS.addAlias(oldDisplay,display);
   ModBlockEntities.BLOCK_ENTITIES.addAlias(oldDisplay,display);
  }
  bus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) -> {
   if (net.neoforged.fml.ModList.get().isLoaded("curios"))
    event.enqueueWork(com.customdoll.piston.compat.DollCuriosCompat::register);
  });
  ModBlocks.BLOCKS.register(bus); ModItems.ITEMS.register(bus); ModBlockEntities.BLOCK_ENTITIES.register(bus);
  ModEntities.ENTITIES.register(bus); ModEntities.SOUNDS.register(bus); bus.addListener(ModEntities::attributes);
  bus.addListener((net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent event) -> {
   if (event.getTabKey().equals(net.minecraft.world.item.CreativeModeTabs.TOOLS_AND_UTILITIES)) event.accept(ModItems.TWO_I_DOLL.get());
  });
 }
}
