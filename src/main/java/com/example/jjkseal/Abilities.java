package com.example.jjkseal;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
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
    private static final Map<String, Long> COOLDOWN = new HashMap<>();
    public static final Map<UUID, Long> INFINITY = new HashMap<>();
    public static final Map<UUID, Long> FLASH = new HashMap<>();
    /** true, пока урон наносит способность (чтобы он не тратил Чёрную вспышку) */
    public static boolean casting;

    public static void reset() {
        COOLDOWN.clear();
        INFINITY.clear();
        FLASH.clear();
        casting = false;
    }

    public static boolean active(Map<UUID, Long> map, ServerPlayer p) {
        return map.getOrDefault(p.getUUID(), 0L) > p.server.overworld().getGameTime();
    }

    public static void use(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator() || SealManager.isSealed(p)) return;
        Ability ability = Progress.selected(p);
        if (ability == null) {
            say(p, "Сначала выберите класс в книге");
            return;
        }
        long now = p.server.overworld().getGameTime();
        String key = p.getUUID() + ":" + ability.name();
        long left = COOLDOWN.getOrDefault(key, 0L) - now;
        if (left > 0) {
            say(p, ability.title + ": перезарядка " + (left / 20 + 1) + " с");
            return;
        }
        if (!cast(p, ability, now)) {
            say(p, "Нет цели");
            return;
        }
        COOLDOWN.put(key, now + ability.cooldownSeconds * 20L);
        p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.PLAYERS, 1, 0.7F);
        say(p, ability.title);
    }

    private static boolean cast(ServerPlayer p, Ability ability, long now) {
        ServerLevel level = p.serverLevel();
        // ранг способности, характеристика «Техника» и мана усиливают урон
        float power = (1 + 0.2F * (Progress.rank(p, ability) - 1))
                * (1 + 0.05F * Progress.stat(p, Stat.TECHNIQUE));
        float bonus = Math.min(20.0F, Mana.level(p) / 25.0F);
        Vec3 look = p.getViewVector(1.0F);

        switch (ability) {
            case BARRIER -> {
                INFINITY.put(p.getUUID(), now + 160);
                for (LivingEntity e : nearby(p, 6)) push(e, away(p, e).scale(2), 0.5);
                burst(level, p.position(), ParticleTypes.END_ROD);
            }
            case BLUE -> {
                Vec3 center = p.getEyePosition().add(look.scale(8));
                for (LivingEntity e : around(p, center, 8)) {
                    Vec3 pull = center.subtract(e.position()).scale(0.25);
                    push(e, pull, pull.y);
                    damage(p, e, (7 + bonus) * power);
                }
                burst(level, center, ParticleTypes.SOUL_FIRE_FLAME);
            }
            case RED -> {
                for (LivingEntity e : nearby(p, 10)) {
                    damage(p, e, (12 + bonus) * power);
                    push(e, away(p, e).scale(3.5), 0.8);
                }
                burst(level, p.position(), ParticleTypes.FLAME);
            }
            case SLASH -> cone(p, 8, 0.7, (8 + bonus) * power, ParticleTypes.SWEEP_ATTACK);
            case CLEAVE -> {
                LivingEntity t = lookTarget(p, 8);
                if (t == null) return false;
                damage(p, t, (8 + bonus + Math.min(30, t.getMaxHealth() * 0.15F)) * power);
                burst(level, t.position(), ParticleTypes.SWEEP_ATTACK);
            }
            case SHRINE -> {
                for (int i = 0; i < 10; i++) {
                    Scheduler.later(1 + i * 10, () -> {
                        if (p.hasDisconnected() || !p.isAlive() || SealManager.isSealed(p)) return;
                        for (LivingEntity e : nearby(p, 9)) {
                            damage(p, e, (4 + bonus / 2) * power);
                            p.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK,
                                    e.getX(), e.getY() + 1, e.getZ(), 3, 0.5, 0.5, 0.5, 0);
                        }
                    });
                }
            }
            case DOGS -> {
                for (int i = -1; i <= 1; i += 2) {
                    Wolf wolf = EntityType.WOLF.create(level);
                    if (wolf == null) continue;
                    wolf.moveTo(p.getX() + i, p.getY(), p.getZ(), p.getYRot(), 0);
                    wolf.tame(p);
                    wolf.getPersistentData().putLong("jjk_expire", now + 400);
                    wolf.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 400, Progress.rank(p, ability) - 1));
                    level.addFreshEntity(wolf);
                    burst(level, wolf.position(), ParticleTypes.LARGE_SMOKE);
                }
            }
            case NUE -> {
                LivingEntity t = lookTarget(p, 32);
                if (t == null) return false;
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                if (bolt != null) {
                    bolt.moveTo(t.position());
                    bolt.setVisualOnly(true);
                    level.addFreshEntity(bolt);
                }
                damage(p, t, (13 + bonus) * power);
            }
            case ELEPHANT -> {
                for (LivingEntity e : nearby(p, 10)) {
                    damage(p, e, (8 + bonus) * power);
                    push(e, away(p, e).scale(2), 0.4);
                    effect(e, MobEffects.MOVEMENT_SLOWDOWN, 100, 2);
                }
                burst(level, p.position(), ParticleTypes.SPLASH);
            }
            case SWAP -> {
                LivingEntity t = lookTarget(p, 24);
                if (t == null || t instanceof CubeKeeper || SealManager.isSealed(t)) return false;
                Vec3 a = p.position();
                Vec3 b = t.position();
                t.stopRiding();
                p.stopRiding();
                p.teleportTo(b.x, b.y, b.z);
                t.teleportTo(a.x, a.y, a.z);
            }
            case DAZE -> {
                for (LivingEntity e : nearby(p, 10)) {
                    effect(e, MobEffects.BLINDNESS, 100, 0);
                    effect(e, MobEffects.MOVEMENT_SLOWDOWN, 100, 2);
                    damage(p, e, 4 * power);
                }
                burst(level, p.position(), ParticleTypes.CLOUD);
            }
            case BROTHER -> {
                effect(p, MobEffects.DAMAGE_BOOST, 300, 1);
                effect(p, MobEffects.MOVEMENT_SPEED, 300, 1);
            }
            case FLASH -> FLASH.put(p.getUUID(), now + 200);
            case DIVERGENT -> {
                push(p, look.scale(1.8), 0.35);
                for (LivingEntity e : around(p, p.position().add(look.scale(3)), 4)) {
                    damage(p, e, (9 + bonus) * power);
                }
                burst(level, p.position(), ParticleTypes.CRIT);
            }
            case ZONE -> {
                effect(p, MobEffects.DAMAGE_BOOST, 300, 1);
                effect(p, MobEffects.MOVEMENT_SPEED, 300, 1);
                effect(p, MobEffects.DAMAGE_RESISTANCE, 300, 1);
                burst(level, p.position(), ParticleTypes.ELECTRIC_SPARK);
            }
            case DOLL -> {
                LivingEntity t = lookTarget(p, 32);
                if (t == null) return false;
                damage(p, t, (10 + bonus) * power);
                burst(level, t.position(), ParticleTypes.CRIT);
            }
            case NAILS -> cone(p, 20, 0.93, (7 + bonus) * power, ParticleTypes.CRIT);
            case HAIRPIN -> {
                LivingEntity t = lookTarget(p, 32);
                if (t == null) return false;
                Vec3 center = t.position();
                for (LivingEntity e : around(p, center, 5)) damage(p, e, (14 + bonus) * power);
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 1, center.z, 1, 0, 0, 0, 0);
            }
            case FREEZE -> {
                for (LivingEntity e : nearby(p, 10)) {
                    effect(e, MobEffects.MOVEMENT_SLOWDOWN, 60 + 20 * Progress.rank(p, ability), 9);
                    effect(e, MobEffects.WEAKNESS, 80, 4);
                }
            }
            case BEGONE -> {
                for (LivingEntity e : nearby(p, 8)) {
                    damage(p, e, 5 * power);
                    push(e, away(p, e).scale(3), 0.6);
                }
            }
            case BURST -> {
                for (LivingEntity e : nearby(p, 8)) {
                    damage(p, e, (15 + bonus) * power);
                    burst(level, e.position(), ParticleTypes.EXPLOSION);
                }
            }
        }
        return true;
    }

    private static void say(ServerPlayer p, String text) {
        p.displayClientMessage(Component.literal(text), true);
    }

    private static void damage(ServerPlayer p, LivingEntity e, float amount) {
        casting = true;
        try {
            e.hurt(p.damageSources().indirectMagic(p, p), amount);
        } finally {
            casting = false;
        }
    }

    private static void cone(ServerPlayer p, double range, double minDot, float amount, ParticleOptions particle) {
        Vec3 look = p.getViewVector(1.0F);
        for (LivingEntity e : nearby(p, range)) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize();
            if (look.dot(to) > minDot && p.hasLineOfSight(e)) {
                damage(p, e, amount);
                p.serverLevel().sendParticles(particle, e.getX(), e.getY() + 1, e.getZ(), 8, 0.5, 0.5, 0.5, 0);
            }
        }
    }

    private static Vec3 away(ServerPlayer p, LivingEntity e) {
        return e.position().subtract(p.position()).normalize();
    }

    private static void push(LivingEntity e, Vec3 motion, double y) {
        e.setDeltaMovement(motion.x, y, motion.z);
        e.hurtMarked = true;
    }

    private static void effect(LivingEntity e, MobEffect effect, int ticks, int amplifier) {
        e.addEffect(new MobEffectInstance(effect, ticks, amplifier));
    }

    private static void burst(ServerLevel level, Vec3 pos, ParticleOptions particle) {
        level.sendParticles(particle, pos.x, pos.y + 1, pos.z, 40, 0.8, 0.8, 0.8, 0.1);
    }

    private static boolean valid(ServerPlayer p, LivingEntity e) {
        return e != p && e.isAlive() && !e.isSpectator() && !(e instanceof CubeKeeper)
                && !(e instanceof TamableAnimal pet && pet.isOwnedBy(p));
    }

    private static List<LivingEntity> nearby(ServerPlayer p, double r) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r),
                e -> valid(p, e));
    }

    private static List<LivingEntity> around(ServerPlayer p, Vec3 center, double r) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(r),
                e -> valid(p, e));
    }

    private static LivingEntity lookTarget(ServerPlayer p, double range) {
        Vec3 start = p.getEyePosition();
        Vec3 look = p.getViewVector(1.0F).scale(range);
        AABB box = p.getBoundingBox().expandTowards(look).inflate(1);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, start, start.add(look), box,
                e -> e instanceof LivingEntity l && valid(p, l), range * range);
        if (hit != null && hit.getEntity() instanceof LivingEntity l && p.hasLineOfSight(l)) return l;
        return null;
    }
}
