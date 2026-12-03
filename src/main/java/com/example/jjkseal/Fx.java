package com.example.jjkseal;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.joml.Vector3f;

/** Эффекты применения: у каждого класса свой цвет ауры и звук. */
public final class Fx {
    static void aura(ServerPlayer p, Ability a) {
        ServerLevel level = p.serverLevel();
        Vector3f color = switch (a.owner) {
            case INFINITY -> new Vector3f(0.35F, 0.7F, 1.0F);
            case SLASHES -> new Vector3f(0.9F, 0.1F, 0.1F);
            case SHADOWS -> new Vector3f(0.1F, 0.05F, 0.2F);
            case BOOGIE -> new Vector3f(0.9F, 0.65F, 0.2F);
            case BLACK_FLASH -> new Vector3f(0.05F, 0.05F, 0.05F);
            case STRAW_DOLL -> new Vector3f(0.95F, 0.4F, 0.55F);
            case SPEECH -> new Vector3f(0.9F, 0.9F, 0.3F);
            case NANAMI -> new Vector3f(0.9F, 0.8F, 0.4F);
            case MAKI -> new Vector3f(0.2F, 0.7F, 0.4F);
            case GETO -> new Vector3f(0.3F, 0.2F, 0.45F);
            case HAKARI -> new Vector3f(0.9F, 0.3F, 0.9F);
            case TOJI -> new Vector3f(0.2F, 0.2F, 0.25F);
            case YUTA -> new Vector3f(0.95F, 0.95F, 1.0F);
        };
        ParticleOptions dust = new DustParticleOptions(color, 1.4F);
        for (int i = 0; i < 40; i++) {
            double ang = i * 0.5;
            level.sendParticles(dust, p.getX() + Math.cos(ang) * 1.2, p.getY() + i * 0.05, p.getZ() + Math.sin(ang) * 1.2,
                    1, 0, 0, 0, 0);
            level.sendParticles(dust, p.getX() + Math.cos(ang + Math.PI) * 1.2, p.getY() + i * 0.05,
                    p.getZ() + Math.sin(ang + Math.PI) * 1.2, 1, 0, 0, 0, 0);
        }
        if (a.owner == JJKClass.BLACK_FLASH) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 40, 0.6, 0.8, 0.6, 0.4);
        }
        SoundEvent sound = switch (a.owner) {
            case INFINITY -> SoundEvents.BEACON_POWER_SELECT;
            case SLASHES -> SoundEvents.PLAYER_ATTACK_SWEEP;
            case SHADOWS -> SoundEvents.WARDEN_SONIC_CHARGE;
            case BLACK_FLASH -> SoundEvents.LIGHTNING_BOLT_THUNDER;
            default -> SoundEvents.ENDERMAN_TELEPORT;
        };
        level.playSound(null, p.getX(), p.getY(), p.getZ(), sound, SoundSource.PLAYERS, 1.0F, 1.0F);
    }
}
