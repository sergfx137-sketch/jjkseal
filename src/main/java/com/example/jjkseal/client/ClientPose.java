package com.example.jjkseal.client;

import com.example.jjkseal.Ability;
import com.example.jjkseal.JJKSeal;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Позы рук игрока при применении способностей. */
@Mod.EventBusSubscriber(modid = JJKSeal.MODID, value = Dist.CLIENT)
public final class ClientPose {
    private static final Map<UUID, long[]> POSES = new HashMap<>();

    public static void set(UUID player, int ability) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Ability a = Ability.values()[ability];
        if (playAnimation(player, a)) return;
        boolean domain = a.name().contains("VOID") || a.name().contains("SHRINE_") || a.name().contains("SHADOW_")
                || a.name().contains("YUJI_");
        POSES.put(player, new long[]{ability, mc.level.getGameTime() + (domain ? 50 : 18)});
    }

    public static final ResourceLocation LAYER = new ResourceLocation(JJKSeal.MODID, "animation");

    private static String animationName(Ability a) {
        return switch (a) {
            case BLUE -> "blue";
            case RED -> "red";
            case PURPLE -> "purple";
            case SLASH, CLEAVE, SHRINE, BEGONE, BURST, ELEPHANT -> "slash";
            case FLASH, DIVERGENT -> "punch";
            case FUGA, NUE, DOLL, NAILS, HAIRPIN -> "bow";
            case DOGS, MAHORAGA -> "summon";
            case VOID, VOID_QUICK, SHRINE_DOMAIN, SHRINE_QUICK, SHADOW_QUICK, SHADOW_DOMAIN, YUJI_QUICK, YUJI_DOMAIN -> "domain";
            default -> "cast";
        };
    }

    /** Запускает настоящую анимацию тела (PlayerAnimator). false, если её нет: тогда работают позы рук. */
    @SuppressWarnings("unchecked")
    private static boolean playAnimation(UUID id, Ability a) {
        try {
            Player player = Minecraft.getInstance().level.getPlayerByUUID(id);
            if (!(player instanceof AbstractClientPlayer client)) return false;
            var layer = PlayerAnimationAccess.getPlayerAssociatedData(client).get(LAYER);
            var animation = PlayerAnimationRegistry.getAnimation(new ResourceLocation(JJKSeal.MODID, animationName(a)));
            if (!(layer instanceof ModifierLayer<?> modifier) || animation == null) return false;
            ((ModifierLayer<IAnimation>) modifier).setAnimation(new KeyframeAnimationPlayer(animation));
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    @SubscribeEvent
    public static void pre(RenderLivingEvent.Pre<?, ?> event) {
        if (!(event.getEntity() instanceof Player p)) return;
        long[] pose = POSES.get(p.getUUID());
        Minecraft mc = Minecraft.getInstance();
        if (pose == null || mc.level == null) return;
        if (mc.level.getGameTime() > pose[1]) { POSES.remove(p.getUUID()); return; }
        if (!(event.getRenderer().getModel() instanceof PlayerModel<?> model)) return;
        switch (Ability.values()[(int) pose[0]]) {
            case BLUE, RED, PURPLE, FUGA, NUE, DOLL, HAIRPIN, NAILS, DOGS, DAZE -> {
                model.rightArmPose = ArmPose.BOW_AND_ARROW;
                model.leftArmPose = ArmPose.BOW_AND_ARROW;
            }
            case SLASH, CLEAVE, SHRINE, DIVERGENT, BEGONE, BURST, FLASH, ELEPHANT -> {
                model.rightArmPose = ArmPose.THROW_SPEAR;
                model.leftArmPose = ArmPose.EMPTY;
            }
            case VOID, VOID_QUICK, SHRINE_DOMAIN, SHRINE_QUICK, SHADOW_QUICK, SHADOW_DOMAIN, YUJI_QUICK, YUJI_DOMAIN, MAHORAGA -> {
                model.rightArmPose = ArmPose.SPYGLASS;
                model.leftArmPose = ArmPose.CROSSBOW_HOLD;
            }
            default -> {
                model.rightArmPose = ArmPose.CROSSBOW_HOLD;
                model.leftArmPose = ArmPose.CROSSBOW_HOLD;
            }
        }
    }
}
