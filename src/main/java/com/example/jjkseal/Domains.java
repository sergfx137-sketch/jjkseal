package com.example.jjkseal;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Расширения территории. Мир не изменяется: граница нарисована частицами. */
public final class Domains {
    private static final class Domain {
        Abilities.Cast cast;
        ServerLevel level;
        Vec3 center;
        double radius;
        int duration;
        int age;
        final Set<UUID> trapped = new HashSet<>();
    }

    private static final Map<UUID, Domain> ACTIVE = new HashMap<>();

    public static void reset() { ACTIVE.clear(); }

    public static boolean isActive(ServerPlayer p, Ability ability) {
        Domain d = ACTIVE.get(p.getUUID());
        return d != null && d.cast.ability() == ability;
    }

    /** Мгновенная территория (0.2 с у Годжо, около секунды у Сукуны). */
    static void quick(Abilities.Cast c) {
        ServerPlayer p = c.p();
        ServerLevel level = p.serverLevel();
        Vec3 center = p.position();
        double radius = c.size(12);
        announce(c, center, radius);
        sphere(level, center, radius, particle(c.ability()), 250);
        switch (c.ability()) {
            case VOID_QUICK -> {
                for (LivingEntity e : Abilities.nearby(p, radius)) {
                    stun(e, c.time(100));
                    Abilities.damage(c, e, c.hit(8));
                }
            }
            case SHRINE_QUICK -> {
                // 0.2 с замаха и три волны разрезов
                for (int wave = 0; wave < 3; wave++) {
                    Scheduler.later(4 + wave * 10, () -> {
                        if (!Abilities.canContinue(p) || p.serverLevel() != level) return;
                        for (LivingEntity e : Abilities.nearby(p, radius)) {
                            Abilities.damage(c, e, c.hit(10));
                            Abilities.particles(level, e, ParticleTypes.SWEEP_ATTACK, c.particles(4));
                        }
                    });
                }
            }
            case YUJI_QUICK -> {
                for (LivingEntity e : Abilities.nearby(p, radius)) {
                    stun(e, c.time(40));
                    Abilities.damage(c, e, c.hit(20));
                    Abilities.particles(level, e, ParticleTypes.SOUL, c.particles(8));
                }
            }
            default -> {}
        }
    }

    /** Длительная территория вокруг точки применения. */
    static void open(Abilities.Cast c) {
        Domain d = new Domain();
        d.cast = c;
        d.level = c.p().serverLevel();
        d.center = c.p().position();
        boolean incomplete = c.ability() == Ability.SHADOW_QUICK;
        d.radius = c.size(incomplete ? 9 : c.ability() == Ability.SHRINE_DOMAIN ? 18 : 14);
        d.duration = c.time(incomplete ? 120 : 200);
        if (closed(c.ability())) {
            for (LivingEntity e : Abilities.around(c.p(), d.center, d.radius)) {
                if (e.position().distanceTo(d.center) <= d.radius) d.trapped.add(e.getUUID());
            }
        }
        ACTIVE.put(c.p().getUUID(), d);
        announce(c, d.center, d.radius);
    }

    public static void tick(MinecraftServer server) {
        for (UUID owner : new ArrayList<>(ACTIVE.keySet())) {
            Domain d = ACTIVE.get(owner);
            if (d == null) continue;
            ServerPlayer p = d.cast.p();
            // территория рушится, если хозяин погиб, вышел или покинул её
            if (server.getPlayerList().getPlayer(owner) != p || !Abilities.canContinue(p)
                    || p.serverLevel() != d.level || p.position().distanceTo(d.center) > d.radius + 3
                    || d.age >= d.duration) {
                ACTIVE.remove(owner);
                continue;
            }
            if (d.age % 5 == 0) hold(d);
            if (d.age % 10 == 0) pulse(d);
            d.age++;
        }
    }

    private static boolean closed(Ability a) {
        return a == Ability.VOID || a == Ability.SHADOW_DOMAIN || a == Ability.YUJI_DOMAIN;
    }

    /** Не выпускает пойманных за границу закрытой территории. */
    private static void hold(Domain d) {
        for (UUID id : d.trapped) {
            if (!(d.level.getEntity(id) instanceof LivingEntity e) || !Abilities.valid(d.cast.p(), e)
                    || SealManager.isSealed(e)) continue;
            Vec3 offset = e.position().subtract(d.center);
            double distance = offset.length();
            if (distance > d.radius && distance < d.radius + 12) {
                Vec3 back = d.center.add(offset.normalize().scale(d.radius - 1.5));
                e.teleportTo(back.x, Math.max(back.y, d.center.y), back.z);
            }
        }
    }

    private static void pulse(Domain d) {
        Abilities.Cast c = d.cast;
        ServerPlayer p = c.p();
        sphere(d.level, d.center, d.radius, particle(c.ability()), 120);
        List<LivingEntity> inside = Abilities.around(p, d.center, d.radius).stream()
                .filter(e -> e.position().distanceTo(d.center) <= d.radius && !SealManager.isSealed(e))
                .toList();
        if (c.ability() == Ability.SHRINE_DOMAIN) {
            // случайные разрезы по всему куполу
            for (int i = 0; i < 10; i++) {
                double rx = (d.level.random.nextDouble() - 0.5) * d.radius * 1.6;
                double ry = d.level.random.nextDouble() * d.radius * 0.6;
                double rz = (d.level.random.nextDouble() - 0.5) * d.radius * 1.6;
                d.level.sendParticles(ParticleTypes.SWEEP_ATTACK, d.center.x + rx, d.center.y + ry, d.center.z + rz,
                        1, 0, 0, 0, 0);
            }
        }
        for (LivingEntity e : inside) {
            switch (c.ability()) {
                case VOID -> {
                    stun(e, 30);
                    Abilities.damage(c, e, c.hit(4));
                }
                case SHRINE_DOMAIN -> {
                    Abilities.damage(c, e, c.hit(7));
                    Abilities.particles(d.level, e, ParticleTypes.SWEEP_ATTACK, c.particles(3));
                }
                case SHADOW_QUICK, SHADOW_DOMAIN -> {
                    Abilities.effect(e, MobEffects.MOVEMENT_SLOWDOWN, 30, 3);
                    Abilities.effect(e, MobEffects.DARKNESS, 60, 0);
                    Abilities.damage(c, e, c.hit(c.ability() == Ability.SHADOW_DOMAIN ? 4 : 2));
                }
                case YUJI_DOMAIN -> {
                    Abilities.damage(c, e, c.hit(6));
                    Abilities.particles(d.level, e, ParticleTypes.SOUL, c.particles(3));
                }
                default -> {}
            }
        }
        if (c.ability() == Ability.SHADOW_QUICK || c.ability() == Ability.SHADOW_DOMAIN
                || c.ability() == Ability.YUJI_DOMAIN) {
            Abilities.effect(p, MobEffects.DAMAGE_BOOST, 40, c.rank() >= 4 ? 1 : 0);
            Abilities.effect(p, MobEffects.MOVEMENT_SPEED, 40, 1);
        }
        // полный сад теней призывает волка каждые 3 секунды
        if (c.ability() == Ability.SHADOW_DOMAIN && d.age % 60 == 0) {
            Abilities.wolf(c, p.position(), d.duration - d.age);
        }
    }

    private static void stun(LivingEntity e, int ticks) {
        Abilities.effect(e, MobEffects.MOVEMENT_SLOWDOWN, ticks, 9);
        Abilities.effect(e, MobEffects.WEAKNESS, ticks, 9);
        Abilities.effect(e, MobEffects.DIG_SLOWDOWN, ticks, 4);
        Abilities.effect(e, MobEffects.BLINDNESS, ticks, 0);
    }

    private static ParticleOptions particle(Ability a) {
        return switch (a.owner) {
            case INFINITY -> ParticleTypes.END_ROD;
            case SLASHES -> ParticleTypes.FLAME;
            case SHADOWS -> ParticleTypes.SQUID_INK;
            default -> ParticleTypes.SOUL_FIRE_FLAME;
        };
    }

    /** Равномерно расставляет частицы по сфере. */
    private static void sphere(ServerLevel level, Vec3 center, double radius, ParticleOptions particle, int count) {
        for (int i = 0; i < count; i++) {
            double y = 1 - 2 * (i + 0.5) / count;
            double ring = Math.sqrt(1 - y * y);
            double angle = i * 2.399963;
            level.sendParticles(particle, center.x + Math.cos(angle) * ring * radius, center.y + y * radius,
                    center.z + Math.sin(angle) * ring * radius, 1, 0, 0, 0, 0);
        }
    }

    private static void announce(Abilities.Cast c, Vec3 center, double radius) {
        ServerLevel level = c.p().serverLevel();
        for (ServerPlayer viewer : level.players()) {
            if (viewer.position().distanceTo(center) > radius * 2) continue;
            viewer.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(c.ability().title)));
            viewer.connection.send(new ClientboundSetTitleTextPacket(Component.literal("Расширение территории")));
        }
        level.playSound(null, center.x, center.y, center.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 3, 0.5F);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 3, 0.6F);
        // территория расходится от центра за полсекунды, потом остаётся тёмный купол
        for (int step = 1; step <= 10; step++) {
            final int s = step;
            Scheduler.later(step, () -> sphere(level, center, radius * s / 10, particle(c.ability()), 60 + s * 14));
        }
        for (int i = 0; i < 60; i++) {
            double ang = i * Math.PI / 30;
            level.sendParticles(ParticleTypes.SQUID_INK, center.x + Math.cos(ang) * radius * 0.5, center.y + 0.1,
                    center.z + Math.sin(ang) * radius * 0.5, 1, 0, 0.3, 0, 0.02);
        }
    }
}
