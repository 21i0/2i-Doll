package com.twoi.combatdoll.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.twoi.combatdoll.compat.RetiredCompanionData;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Defensive renderer registration only; inert markers have tracking range zero. */
public final class RetiredCompanionRenderer extends EntityRenderer<RetiredCompanionData.ArchivedEntity> {
    public RetiredCompanionRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(RetiredCompanionData.ArchivedEntity entity, float yaw, float partialTick,
                                 PoseStack pose, MultiBufferSource buffers, int light) {
        // Intentionally no super call: do not draw a model, name tag or leash.
    }
    @Override public ResourceLocation getTextureLocation(RetiredCompanionData.ArchivedEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
