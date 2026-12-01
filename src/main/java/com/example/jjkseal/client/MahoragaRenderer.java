package com.example.jjkseal.client;

import com.example.jjkseal.Mahoraga;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.IronGolemModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class MahoragaRenderer extends MobRenderer<Mahoraga, IronGolemModel<Mahoraga>> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/iron_golem/iron_golem.png");

    public MahoragaRenderer(EntityRendererProvider.Context context) {
        super(context, new IronGolemModel<>(context.bakeLayer(ModelLayers.IRON_GOLEM)), 1.0F);
    }

    @Override
    protected void scale(Mahoraga entity, PoseStack pose, float partialTick) { pose.scale(1.4F, 1.4F, 1.4F); }

    @Override
    public ResourceLocation getTextureLocation(Mahoraga entity) { return TEXTURE; }
}
