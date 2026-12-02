package com.example.jjkseal.client;

import com.example.jjkseal.JJKSeal;
import com.example.jjkseal.Mahoraga;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class MahoragaRenderer extends GeoEntityRenderer<Mahoraga> {
    public MahoragaRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(new ResourceLocation(JJKSeal.MODID, "mahoraga")));
        this.shadowRadius = 1.2F;
    }
}
