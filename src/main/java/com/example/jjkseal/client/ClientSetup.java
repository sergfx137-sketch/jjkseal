package com.example.jjkseal.client;

import com.example.jjkseal.JJKSeal;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = JJKSeal.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    public static final KeyMapping ABILITY = new KeyMapping("key.jjkseal.ability",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.jjkseal");

    public static final KeyMapping MENU = new KeyMapping("key.jjkseal.menu",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.jjkseal");

    @SubscribeEvent
    public static void setup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory.ANIMATION_DATA_FACTORY
                .registerFactory(ClientPose.LAYER, 42, player -> new dev.kosmx.playerAnim.api.layered.ModifierLayer<>()));
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        event.register(ABILITY);
        event.register(MENU);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(JJKSeal.CURSE.get(), ctx -> new SimpleGeoRenderer<>(ctx, "curse", 0.6F));
        event.registerEntityRenderer(JJKSeal.SUKUNA.get(), ctx -> new SimpleGeoRenderer<>(ctx, "sukuna", 0.5F));
        event.registerEntityRenderer(JJKSeal.GOJO.get(), ctx -> new SimpleGeoRenderer<>(ctx, "gojo", 0.5F));
        event.registerEntityRenderer(JJKSeal.MAHORAGA.get(), MahoragaRenderer::new);
        event.registerEntityRenderer(JJKSeal.CUBE_KEEPER.get(), KeeperRenderer::new);
    }
}
