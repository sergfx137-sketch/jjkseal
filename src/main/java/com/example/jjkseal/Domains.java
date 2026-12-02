package com.example.jjkseal;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Расширения территории. Закрытые (бездна, сад теней, территория Юдзи) строят купол из настоящих блоков,
 * Гробница зла красит землю. После окончания все блоки возвращаются на место.
 */
public final class Domains {
    private static final int FLAGS = 2 | 16 | 32;

    private static final class Domain {
        Abilities.Cast cast;
        ServerLevel level;
        Vec3 center;
        double radius;
        int duration;
        int age;
        boolean ended;
        boolean shell;
        final Set<UUID> trapped = new HashSet<>();
        final Map<BlockPos, BlockState> saved = new LinkedHashMap<>();
        List<Map.Entry<BlockPos, BlockState>> pending = new ArrayList<>();
    }

    private static final Map<UUID, Domain> ACTIVE = new HashMap<>();
    private static final Set<Domain> LIVE = new HashSet<>();

    public static void reset() {
        ACTIVE.clear();
        LIVE.clear();
    }

    /** При остановке сервера сразу возвращает все блоки. */
    public static void shutdown() {
        for (Domain d : new ArrayList<>(LIVE)) {
            d.ended = true;
            restoreNow(d);
        }
        ACTIVE.clear();
        LIVE.clear();
    }

    public static boolean isActive(ServerPlayer p, Ability ability) {
        Domain d = ACTIVE.get(p.getUUID());
        return d != null && d.cast.ability() == ability;
    }

    // ---------- быстрая территория ----------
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

    // ---------- длительная территория ----------
    static void open(Abilities.Cast c) {
        ServerPlayer p = c.p();
        Domain old = ACTIVE.remove(p.getUUID());
        if (old != null) end(old);

        Domain d = new Domain();
        d.cast = c;
        d.level = p.serverLevel();
        BlockPos origin = p.blockPosition();
        d.center = Vec3.atCenterOf(origin);
        Ability a = c.ability();
        boolean incomplete = a == Ability.SHADOW_QUICK;
        d.radius = c.size(incomplete ? 9 : a == Ability.SHRINE_DOMAIN ? 18 : 14);
        d.duration = c.time(incomplete ? 120 : 200);
        d.shell = closed(a);

        List<BlockPos> targets = null;
        Block block = null;
        if (d.shell) {
            targets = shell(d, origin);
            block = a == Ability.VOID ? JJKSeal.DOMAIN_VOID.get() : JJKSeal.DOMAIN_SHADOW.get();
            // тех, кто стоит у самой границы, переносим внутрь, чтобы не оказались в стене
            for (LivingEntity e : d.level.getEntitiesOfClass(LivingEntity.class, new AABB(origin).inflate(d.radius + 3))) {
                Vec3 offset = e.position().subtract(d.center);
                if (offset.length() > d.radius - 3 && offset.length() < d.radius + 2) {
                    Vec3 in = d.center.add(offset.normalize().scale(d.radius - 5));
                    e.teleportTo(in.x, in.y, in.z);
                }
            }
            for (LivingEntity e : d.level.getEntitiesOfClass(LivingEntity.class, new AABB(origin).inflate(d.radius))) {
                if (e.position().distanceTo(d.center) <= d.radius - 2) d.trapped.add(e.getUUID());
            }
        } else if (a == Ability.SHRINE_DOMAIN) {
            targets = floor(d, origin);
            block = JJKSeal.DOMAIN_SHRINE.get();
        }
        if (targets != null) {
            LIVE.add(d);
            BlockState state = block.defaultBlockState();
            final List<BlockPos> list = targets;
            int per = Math.max(1, (int) Math.ceil(list.size() / 20.0));
            for (int i = 0; i < 20; i++) {
                final int from = i * per;
                final int to = Math.min(list.size(), from + per);
                if (from >= to) break;
                Scheduler.later(1 + i, () -> {
                    if (d.ended) return;
                    for (int k = from; k < to; k++) place(d, list.get(k), state);
                });
            }
        }
        ACTIVE.put(p.getUUID(), d);
        announce(c, d.center, d.radius);
    }

    private static boolean closed(Ability a) {
        return a == Ability.VOID || a == Ability.SHADOW_DOMAIN || a == Ability.YUJI_DOMAIN;
    }

    /** Оболочка толщиной 2 блока, строится снизу вверх. */
    private static List<BlockPos> shell(Domain d, BlockPos origin) {
        List<BlockPos> list = new ArrayList<>();
        int r = (int) Math.ceil(d.radius);
        double outer = d.radius * d.radius;
        double inner = (d.radius - 2) * (d.radius - 2);
        for (int x = -r; x <= r; x++)
            for (int y = -r; y <= r; y++)
                for (int z = -r; z <= r; z++) {
                    double dist = x * x + y * y + z * z;
                    if (dist <= outer && dist >= inner) list.add(origin.offset(x, y, z));
                }
        list.sort(Comparator.comparingInt(BlockPos::getY));
        return list;
    }

    /** Верхний слой земли в круге, расходится волной от центра. */
    private static List<BlockPos> floor(Domain d, BlockPos origin) {
        List<BlockPos> list = new ArrayList<>();
        int r = (int) Math.ceil(d.radius);
        for (int x = -r; x <= r; x++)
            for (int z = -r; z <= r; z++) {
                if (x * x + z * z > d.radius * d.radius) continue;
                int wx = origin.getX() + x;
                int wz = origin.getZ() + z;
                if (!d.level.isLoaded(new BlockPos(wx, origin.getY(), wz))) continue;
                int y = d.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz) - 1;
                if (Math.abs(y - origin.getY()) <= 6) list.add(new BlockPos(wx, y, wz));
            }
        list.sort(Comparator.comparingDouble(pos -> pos.distSqr(origin)));
        return list;
    }

    private static void place(Domain d, BlockPos pos, BlockState state) {
        if (!d.level.isLoaded(pos)) return;
        BlockState old = d.level.getBlockState(pos);
        if (old == state || old.hasBlockEntity() || old.getDestroySpeed(d.level, pos) < 0) return;
        d.saved.put(pos.immutable(), old);
        d.level.setBlock(pos, state, FLAGS);
    }

    private static void end(Domain d) {
        if (d == null) return;
        d.ended = true;
        if (!LIVE.contains(d)) return;
        List<Map.Entry<BlockPos, BlockState>> list = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockState> e : d.saved.entrySet()) list.add(Map.entry(e.getKey(), e.getValue()));
        d.saved.clear();
        Collections.reverse(list);
        d.pending = list;
        int per = Math.max(1, (int) Math.ceil(list.size() / 10.0));
        if (list.isEmpty()) LIVE.remove(d);
        for (int i = 0; i < 10; i++) {
            final int from = i * per;
            final int to = Math.min(list.size(), from + per);
            if (from >= to) break;
            final boolean last = to >= list.size();
            Scheduler.later(1 + i, () -> {
                for (int k = from; k < to; k++) d.level.setBlock(list.get(k).getKey(), list.get(k).getValue(), FLAGS);
                if (last) LIVE.remove(d);
            });
        }
    }

    private static void restoreNow(Domain d) {
        for (Map.Entry<BlockPos, BlockState> e : d.saved.entrySet()) d.level.setBlock(e.getKey(), e.getValue(), FLAGS);
        for (Map.Entry<BlockPos, BlockState> e : d.pending) d.level.setBlock(e.getKey(), e.getValue(), FLAGS);
        d.saved.clear();
        d.pending = new ArrayList<>();
    }

    // ---------- каждый тик ----------
    public static void tick(MinecraftServer server) {
        for (UUID owner : new ArrayList<>(ACTIVE.keySet())) {
            Domain d = ACTIVE.get(owner);
            if (d == null) continue;
            ServerPlayer p = d.cast.p();
            // территория рушится, если хозяин погиб, вышел или покинул её
            if (server.getPlayerList().getPlayer(owner) != p || !Abilities.canContinue(p)
                    || p.serverLevel() != d.level || p.position().distanceTo(d.center) > d.radius + 3
                    || d.age >= d.duration) {
                end(ACTIVE.remove(owner));
                continue;
            }
            if (d.shell && d.age % 5 == 0) hold(d);
            if (d.age % 10 == 0) pulse(d);
            d.age++;
        }
    }

    /** Не выпускает пойманных за границу закрытой территории. */
    private static void hold(Domain d) {
        for (UUID id : d.trapped) {
            if (!(d.level.getEntity(id) instanceof LivingEntity e) || !Abilities.valid(d.cast.p(), e)
                    || SealManager.isSealed(e)) continue;
            Vec3 offset = e.position().subtract(d.center);
            if (offset.length() > d.radius - 2 && offset.length() < d.radius + 12) {
                Vec3 back = d.center.add(offset.normalize().scale(d.radius - 4));
                e.teleportTo(back.x, back.y, back.z);
            }
        }
    }

    private static void pulse(Domain d) {
        Abilities.Cast c = d.cast;
        ServerPlayer p = c.p();
        Ability a = c.ability();
        if (!d.shell) sphere(d.level, d.center, d.radius, particle(a), 120);
        // оформление внутри
        for (int i = 0; i < 30; i++) {
            double rx = (d.level.random.nextDouble() - 0.5) * d.radius * 1.6;
            double ry = (d.level.random.nextDouble() - 0.2) * d.radius * 0.8;
            double rz = (d.level.random.nextDouble() - 0.5) * d.radius * 1.6;
            ParticleOptions fx = a == Ability.VOID ? ParticleTypes.END_ROD
                    : a == Ability.SHRINE_DOMAIN ? (i % 3 == 0 ? ParticleTypes.SWEEP_ATTACK : ParticleTypes.ASH)
                    : a == Ability.YUJI_DOMAIN ? ParticleTypes.SOUL : ParticleTypes.SQUID_INK;
            d.level.sendParticles(fx, d.center.x + rx, d.center.y + ry, d.center.z + rz, 1, 0, 0, 0, 0);
        }
        List<LivingEntity> inside = Abilities.around(p, d.center, d.radius).stream()
                .filter(e -> e.position().distanceTo(d.center) <= d.radius && !SealManager.isSealed(e))
                .toList();
        for (LivingEntity e : inside) {
            switch (a) {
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
                    Abilities.damage(c, e, c.hit(a == Ability.SHADOW_DOMAIN ? 4 : 2));
                }
                case YUJI_DOMAIN -> {
                    Abilities.damage(c, e, c.hit(6));
                    Abilities.particles(d.level, e, ParticleTypes.SOUL, c.particles(3));
                }
                default -> {}
            }
        }
        if (a == Ability.SHADOW_QUICK || a == Ability.SHADOW_DOMAIN || a == Ability.YUJI_DOMAIN) {
            Abilities.effect(p, MobEffects.DAMAGE_BOOST, 40, c.rank() >= 4 ? 1 : 0);
            Abilities.effect(p, MobEffects.MOVEMENT_SPEED, 40, 1);
        }
        if (a == Ability.SHADOW_DOMAIN && d.age % 60 == 0) Abilities.wolf(c, p.position(), d.duration - d.age);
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
        for (int step = 1; step <= 10; step++) {
            final int s = step;
            Scheduler.later(step, () -> sphere(level, center, radius * s / 10, particle(c.ability()), 60 + s * 14));
        }
    }
}
