package com.example.jjkseal.client;

import com.example.jjkseal.Ability;
import com.example.jjkseal.JJKSeal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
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

    private static String animationName(Ability a) {
        return switch (a) {
            case BLUE -> "blue";
            case RED -> "red";
            case PURPLE -> "purple";
            case SLASH, CLEAVE, SHRINE, BEGONE, BURST, ELEPHANT, THRUST, TOOL_STORM, RATIO, COLLAPSE, SHUTTER, COPY, RIKA_FIST, SWARM -> "slash";
            case FLASH, DIVERGENT -> "punch";
            case FUGA, NUE, DOLL, NAILS, HAIRPIN, CHAIN, KNIFE, MAXIMUM_DRAGON, PURE_LOVE -> "bow";
            case DOGS, MAHORAGA -> "summon";
            case VOID, VOID_QUICK, SHRINE_DOMAIN, SHRINE_QUICK, SHADOW_QUICK, SHADOW_DOMAIN, YUJI_QUICK, YUJI_DOMAIN -> "domain";
            default -> "cast";
        };
    }

    /** Настоящая анимация тела, если установлен PlayerAnimator; иначе false и работают позы рук. */
    private static boolean playAnimation(UUID id, Ability a) {
        return ModList.get().isLoaded("player_animator") && ClientAnim.play(id, animationName(a));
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
