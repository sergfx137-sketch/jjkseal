package com.example.jjkseal.client;

import com.example.jjkseal.Ability;
import com.example.jjkseal.JJKSeal;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

/** Работа с PlayerAnimator. Класс загружается только если мод PlayerAnimator установлен. */
public final class ClientAnim {
    public static final ResourceLocation LAYER = new ResourceLocation(JJKSeal.MODID, "animation");

    public static void register() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, 42, player -> new ModifierLayer<>());
    }

    @SuppressWarnings("unchecked")
    public static boolean play(UUID id, String name) {
        try {
            Player player = Minecraft.getInstance().level.getPlayerByUUID(id);
            if (!(player instanceof AbstractClientPlayer client)) return false;
            var layer = PlayerAnimationAccess.getPlayerAssociatedData(client).get(LAYER);
            var animation = PlayerAnimationRegistry.getAnimation(new ResourceLocation(JJKSeal.MODID, name));
            if (!(layer instanceof ModifierLayer<?> modifier) || animation == null) return false;
            ((ModifierLayer<IAnimation>) modifier).setAnimation(new KeyframeAnimationPlayer(animation));
            return true;
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }
}
