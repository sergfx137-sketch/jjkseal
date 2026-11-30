package com.example.jjkseal;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class Abilities {
    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();
    public static final Map<UUID, Long> INFINITY = new HashMap<>();
    public static final Map<UUID, Long> FLASH = new HashMap<>();

    public static void reset() {
        COOLDOWN.clear();
        INFINITY.clear();
        FLASH.clear();
    }

    public static boolean active(Map<UUID, Long> map, ServerPlayer p) {
        return map.getOrDefault(p.getUUID(), 0L) > p.server.overworld().getGameTime();
    }

    public static void use(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator() || SealManager.isSealed(p)) return;
        JJKClass type;
        try {
            type = JJKClass.valueOf(Mana.playerClass(p));
        } catch (IllegalArgumentException e) {
            p.displayClientMessage(Component.literal("Сначала выберите класс в книге"), true);
            return;
        }
        long now = p.server.overworld().getGameTime();
        long left = COOLDOWN.getOrDefault(p.getUUID(), 0L) - now;
        if (left > 0) {
            p.displayClientMessage(Component.literal("Перезарядка: " + (left / 20 + 1) + " с"), true);
            return;
        }
        ServerLevel level = p.serverLevel();
        float bonus = Math.min(20.0F, Mana.level(p) / 25.0F);

        switch (type) {
            case INFINITY -> {
                INFINITY.put(p.getUUID(), now + 160);
                for (LivingEntity e : nearby(p, 6)) {
                    Vec3 push = e.position().subtract(p.position()).normalize().scale(2);
                    e.setDeltaMovement(push.x, 0.5, push.z);
                    e.hurtMarked = true;
                }
                level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 80, 1, 1, 1, 0.2);
            }
            case SLASHES -> {
                Vec3 look = p.getViewVector(1.0F);
                for (LivingEntity e : nearby(p, 8)) {
                    Vec3 to = e.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize();
                    if (look.dot(to) > 0.7 && p.hasLineOfSight(e)) {
                        e.hurt(p.damageSources().playerAttack(p), 8 + bonus);
                        level.sendParticles(ParticleTypes.SWEEP_ATTACK, e.getX(), e.getY() + 1, e.getZ(), 5, 0.5, 0.5, 0.5, 0);
                    }
                }
            }
            case SHADOWS -> {
                for (int i = -1; i <= 1; i += 2) {
                    Wolf wolf = EntityType.WOLF.create(level);
                    if (wolf == null) continue;
                    wolf.moveTo(p.getX() + i, p.getY(), p.getZ(), p.getYRot(), 0);
                    wolf.tame(p);
                    wolf.getPersistentData().putLong("jjk_expire", now + 400);
                    level.addFreshEntity(wolf);
                    level.sendParticles(ParticleTypes.LARGE_SMOKE, wolf.getX(), wolf.getY(), wolf.getZ(), 20, 0.3, 0.3, 0.3, 0);
                }
            }
            case BOOGIE -> {
                LivingEntity t = lookTarget(p, 24);
                if (t == null || t instanceof CubeKeeper || SealManager.isSealed(t)) { noTarget(p); return; }
                Vec3 a = p.position();
                Vec3 b = t.position();
                t.stopRiding();
                p.stopRiding();
                p.teleportTo(b.x, b.y, b.z);
                t.teleportTo(a.x, a.y, a.z);
            }
            case BLACK_FLASH -> FLASH.put(p.getUUID(), now + 200);
            case STRAW_DOLL -> {
                LivingEntity t = lookTarget(p, 32);
                if (t == null) { noTarget(p); return; }
                t.hurt(p.damageSources().indirectMagic(p, p), 10 + bonus);
                level.sendParticles(ParticleTypes.CRIT, t.getX(), t.getY() + 1, t.getZ(), 40, 0.3, 0.5, 0.3, 0.3);
            }
            case SPEECH -> {
                for (LivingEntity e : nearby(p, 10)) {
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 9));
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 4));
                }
            }
        }
        COOLDOWN.put(p.getUUID(), now + type.cooldownSeconds * 20L);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1, 0.7F);
        p.displayClientMessage(Component.literal(type.title), true);
    }

    private static void noTarget(ServerPlayer p) {
        p.displayClientMessage(Component.literal("Нет цели"), true);
    }

    private static List<LivingEntity> nearby(ServerPlayer p, double r) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r),
                e -> e != p && e.isAlive() && !(e instanceof CubeKeeper));
    }

    private static LivingEntity lookTarget(ServerPlayer p, double range) {
        Vec3 start = p.getEyePosition();
        Vec3 look = p.getViewVector(1.0F).scale(range);
        AABB box = p.getBoundingBox().expandTowards(look).inflate(1);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, start, start.add(look), box,
                e -> e instanceof LivingEntity && !e.isSpectator(), range * range);
        if (hit != null && hit.getEntity() instanceof LivingEntity l && p.hasLineOfSight(l)) return l;
        return null;
    }
}
