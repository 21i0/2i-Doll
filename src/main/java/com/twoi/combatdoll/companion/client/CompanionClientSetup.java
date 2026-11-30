package com.twoi.combatdoll.companion.client;
import com.twoi.combatdoll.compat.StretcherCompanionBridge;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;
@EventBusSubscriber(modid="two_i_combat_doll",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class CompanionClientSetup {
 private static KeyMapping recall;

 @SubscribeEvent public static void keys(RegisterKeyMappingsEvent event){
  if (StretcherCompanionBridge.installed()) return;
  recall = new KeyMapping("key.two_i_combat_doll.two_i_remote_reclaim", InputConstants.Type.KEYSYM,
          GLFW.GLFW_KEY_B, "key.categories.two_i_combat_doll");
  event.register(recall);
 }

 static boolean consumeRecall() { return recall != null && recall.consumeClick(); }

 @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e){e.registerBlockEntityRenderer(com.twoi.combatdoll.companion.init.ModBlockEntities.TWO_I_DOLL_DISPLAY.get(),com.twoi.combatdoll.companion.client.render.TwoIDollDisplayRenderer::new);}
 @SubscribeEvent public static void curios(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e){if(net.neoforged.fml.ModList.get().isLoaded("curios"))e.enqueueWork(com.twoi.combatdoll.companion.client.render.TwoIDollCurioRenderer::register);}
}
