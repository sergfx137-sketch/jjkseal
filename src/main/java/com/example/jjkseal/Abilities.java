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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Abilities {
    private static final Map<String, Long> COOLDOWN = new HashMap<>();
    public static final Map<UUID, Long> INFINITY = new HashMap<>();
    public static final Map<UUID, Long> FLASH = new HashMap<>();
    public static final Map<UUID, Float> FLASH_POWER = new HashMap<>();
    /** true, пока урон наносит способность (чтобы он не тратил Чёрную вспышку) */
    public static boolean casting;

    public static void reset() {
        COOLDOWN.clear();
        INFINITY.clear();
        FLASH.clear();
        FLASH_POWER.clear();
        Domains.reset();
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
        if (!Awakenings.active(p) && !Progress.hasCe(p, ability.cost())) {
            say(p, "Не хватает проклятой энергии: нужно " + ability.cost());
            return;
        }
        if (!cast(p, ability, now)) {
            say(p, "Нет цели");
            return;
        }
        COOLDOWN.put(key, now + ability.cooldownTicks(Progress.rank(p, ability)) / (Awakenings.active(p) ? 2 : 1));
        if (!Awakenings.active(p)) Progress.spendCe(p, ability.cost());
        sendHud(p);
        Fx.aura(p, ability);
        Network.CHANNEL.send(net.minecraftforge.network.PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p),
                new Network.Pose(p.getUUID(), ability.ordinal()));
        say(p, ability.title);
    }

    /** Параметры одного применения: чем выше ранг, тем больше урон, радиус и длительность. */
    record Cast(ServerPlayer p, Ability ability, int rank, float power, float bonus) {
        double size(double base) { return base * (1 + 0.1 * (rank - 1)); }
        int time(int base) { return (int) size(base); }
        float hit(float base) { return (base + bonus) * power; }
        int particles(int base) { return base * rank; }
    }

    private static boolean cast(ServerPlayer p, Ability ability, long now) {
        ServerLevel level = p.serverLevel();
        int rank = Progress.rank(p, ability);
        // ранг способности, характеристика «Техника» и мана усиливают урон
        float power = (1 + 0.2F * (rank - 1)) * (1 + 0.05F * Progress.stat(p, Stat.TECHNIQUE))
                * (Awakenings.active(p) ? 1.5F : 1.0F);
        Cast c = new Cast(p, ability, rank, power, Math.min(20.0F, Mana.level(p) / 25.0F));
        Vec3 look = p.getViewVector(1.0F);

        switch (ability) {
            case BARRIER -> {
                INFINITY.put(p.getUUID(), now + c.time(160));
                for (LivingEntity e : nearby(p, c.size(6))) push(e, away(p, e).scale(c.size(2)), 0.5);
                burst(c, p.position(), ParticleTypes.END_ROD);
            }
            case BLUE -> {
                Vec3 center = p.getEyePosition().add(look.scale(8));
                for (LivingEntity e : around(p, center, c.size(8))) {
                    Vec3 pull = center.subtract(e.position()).scale(0.25);
                    push(e, pull, pull.y);
                    damage(c, e, c.hit(7));
                }
                burst(c, center, ParticleTypes.SOUL_FIRE_FLAME);
            }
            case RED -> {
                for (LivingEntity e : nearby(p, c.size(10))) {
                    push(e, away(p, e).scale(c.size(3.5)), 0.8);
                    damage(c, e, c.hit(12));
                }
                burst(c, p.position(), ParticleTypes.FLAME);
            }
            case PURPLE -> purple(c);
            case SLASH -> cone(c, c.size(8), 0.7, c.hit(8), ParticleTypes.SWEEP_ATTACK);
            case CLEAVE -> {
                LivingEntity t = lookTarget(p, c.size(8));
                if (t == null) return false;
                damage(c, t, c.hit(8 + Math.min(30, t.getMaxHealth() * 0.15F)));
                burst(c, t.position(), ParticleTypes.SWEEP_ATTACK);
            }
            case SHRINE -> {
                for (int i = 0; i < c.time(100) / 10; i++) {
                    Scheduler.later(1 + i * 10, () -> {
                        if (!canContinue(p)) return;
                        for (LivingEntity e : nearby(p, c.size(9))) {
                            damage(c, e, (4 + c.bonus() / 2) * c.power());
                            particles(p.serverLevel(), e, ParticleTypes.SWEEP_ATTACK, 3);
                        }
                    });
                }
            }
            case FUGA -> fuga(c);
            case DOGS -> {
                int count = 2 + (rank - 1) / 2;
                for (int i = 0; i < count; i++) wolf(c, p.position().add(i - count / 2.0, 0, 0), c.time(400));
            }
            case NUE -> {
                LivingEntity t = lookTarget(p, c.size(32));
                if (t == null) return false;
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                if (bolt != null) {
                    bolt.moveTo(t.position());
                    bolt.setVisualOnly(true);
                    level.addFreshEntity(bolt);
                }
                damage(c, t, c.hit(13));
                // на высоких рангах молния перескакивает на соседей
                if (rank > 1) for (LivingEntity e : around(p, t.position(), rank)) {
                    if (e != t) damage(c, e, c.hit(13) * 0.5F);
                }
            }
            case ELEPHANT -> {
                for (LivingEntity e : nearby(p, c.size(10))) {
                    push(e, away(p, e).scale(c.size(2)), 0.4);
                    effect(e, MobEffects.MOVEMENT_SLOWDOWN, c.time(100), 2);
                    damage(c, e, c.hit(8));
                }
                burst(c, p.position(), ParticleTypes.SPLASH);
            }
            case SWAP -> {
                LivingEntity t = lookTarget(p, c.size(24));
                if (t == null) return false;
                Vec3 a = p.position();
                Vec3 b = t.position();
                t.stopRiding();
                p.stopRiding();
                p.teleportTo(b.x, b.y, b.z);
                t.teleportTo(a.x, a.y, a.z);
                if (rank > 1) effect(t, MobEffects.MOVEMENT_SLOWDOWN, 20 * rank, 2);
            }
            case DAZE -> {
                for (LivingEntity e : nearby(p, c.size(10))) {
                    effect(e, MobEffects.BLINDNESS, c.time(100), 0);
                    effect(e, MobEffects.MOVEMENT_SLOWDOWN, c.time(100), 2);
                    damage(c, e, 4 * c.power());
                }
                burst(c, p.position(), ParticleTypes.CLOUD);
            }
            case BROTHER -> {
                effect(p, MobEffects.DAMAGE_BOOST, c.time(300), rank >= 4 ? 2 : 1);
                effect(p, MobEffects.MOVEMENT_SPEED, c.time(300), 1);
            }
            case FLASH -> {
                FLASH.put(p.getUUID(), now + c.time(200));
                FLASH_POWER.put(p.getUUID(), 2.5F + 0.25F * (rank - 1));
            }
            case DIVERGENT -> {
                push(p, look.scale(c.size(1.8)), 0.35);
                for (LivingEntity e : around(p, p.position().add(look.scale(3)), c.size(4))) damage(c, e, c.hit(9));
                burst(c, p.position(), ParticleTypes.CRIT);
            }
            case ZONE -> {
                effect(p, MobEffects.DAMAGE_BOOST, c.time(300), rank >= 4 ? 2 : 1);
                effect(p, MobEffects.MOVEMENT_SPEED, c.time(300), 1);
                effect(p, MobEffects.DAMAGE_RESISTANCE, c.time(300), rank >= 4 ? 1 : 0);
                burst(c, p.position(), ParticleTypes.ELECTRIC_SPARK);
            }
            case DOLL -> {
                LivingEntity t = lookTarget(p, c.size(32));
                if (t == null) return false;
                damage(c, t, c.hit(10));
                burst(c, t.position(), ParticleTypes.CRIT);
            }
            case NAILS -> cone(c, c.size(20), 0.93 - 0.02 * (rank - 1), c.hit(7), ParticleTypes.CRIT);
            case HAIRPIN -> {
                LivingEntity t = lookTarget(p, c.size(32));
                if (t == null) return false;
                Vec3 center = t.position();
                for (LivingEntity e : around(p, center, c.size(5))) damage(c, e, c.hit(14));
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 1, center.z, rank, 1, 0.5, 1, 0);
            }
            case FREEZE -> {
                for (LivingEntity e : nearby(p, c.size(10))) {
                    effect(e, MobEffects.MOVEMENT_SLOWDOWN, 60 + 20 * rank, 9);
                    effect(e, MobEffects.WEAKNESS, 60 + 20 * rank, 4);
                }
                burst(c, p.position(), ParticleTypes.CLOUD);
            }
            case BEGONE -> {
                for (LivingEntity e : nearby(p, c.size(8))) {
                    push(e, away(p, e).scale(c.size(3)), 0.6);
                    damage(c, e, 5 * c.power());
                }
                burst(c, p.position(), ParticleTypes.CLOUD);
            }
            case BURST -> {
                for (LivingEntity e : nearby(p, c.size(8))) {
                    damage(c, e, c.hit(15));
                    burst(c, e.position(), ParticleTypes.EXPLOSION);
                }
            }
            case MAHORAGA -> {
                Mahoraga m = JJKSeal.MAHORAGA.get().create(level);
                if (m == null) return false;
                m.moveTo(p.getX() + look.x * 3, p.getY(), p.getZ() + look.z * 3, p.getYRot(), 0);
                m.setOwner(p, rank, c.time(800));
                level.addFreshEntity(m);
                burst(c, m.position(), ParticleTypes.SQUID_INK);
                burst(c, m.position(), ParticleTypes.END_ROD);
                level.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.WARDEN_EMERGE, SoundSource.PLAYERS, 2, 0.6F);
            }
            case RATIO -> {
                LivingEntity t = lookTarget(p, c.size(10));
                if (t == null) return false;
                damage(c, t, c.hit(6) + t.getMaxHealth() * 0.1F);
                burst(c, t.position(), ParticleTypes.CRIT);
                particles(level, t, ParticleTypes.SWEEP_ATTACK, 1);
            }
            case OVERTIME -> {
                effect(p, MobEffects.DAMAGE_BOOST, c.time(300), 1);
                effect(p, MobEffects.MOVEMENT_SPEED, c.time(300), 0);
                effect(p, MobEffects.DAMAGE_RESISTANCE, c.time(300), 0);
                burst(c, p.position(), ParticleTypes.ELECTRIC_SPARK);
            }
            case COLLAPSE -> {
                Vec3 center = p.position().add(new Vec3(look.x, 0, look.z).normalize().scale(6));
                for (LivingEntity e : around(p, center, c.size(7))) {
                    damage(c, e, c.hit(18));
                    push(e, new Vec3(0, 0, 0), 0.9);
                }
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 0.5, center.z, 1 + rank / 2, 2, 0.3, 2, 0);
            }
            case THRUST -> {
                push(p, look.scale(c.size(2.2)), 0.2);
                for (LivingEntity e : around(p, p.position().add(look.scale(2.5)), c.size(3))) damage(c, e, c.hit(10));
                burst(c, p.position(), ParticleTypes.SWEEP_ATTACK);
            }
            case TOOL_STORM -> {
                for (int i = 0; i < 3; i++) {
                    Scheduler.later(1 + i * 4, () -> {
                        if (canContinue(p)) cone(c, c.size(12), 0.85, c.hit(5), ParticleTypes.CRIT);
                    });
                }
            }
            case HEAVEN_RAGE -> {
                effect(p, MobEffects.DAMAGE_BOOST, c.time(400), 2);
                effect(p, MobEffects.MOVEMENT_SPEED, c.time(400), 1);
                effect(p, MobEffects.DAMAGE_RESISTANCE, c.time(400), 1);
                effect(p, MobEffects.JUMP, c.time(400), 1);
                burst(c, p.position(), ParticleTypes.ELECTRIC_SPARK);
            }
            case SWARM -> cone(c, c.size(10), 0.6, c.hit(9), ParticleTypes.SQUID_INK);
            case MAXIMUM_DRAGON -> beam(c, c.time(24), 1.5, c.hit(22), ParticleTypes.DRAGON_BREATH);
            case ABSORB -> {
                p.heal(10 + rank * 2);
                Progress.regenCe(p, 40);
                effect(p, MobEffects.ABSORPTION, 300, 1);
                burst(c, p.position(), ParticleTypes.SOUL);
            }
            case SLOT -> {
                switch (p.getRandom().nextInt(4)) {
                    case 0 -> {
                        effect(p, MobEffects.DAMAGE_BOOST, c.time(400), 1);
                        p.sendSystemMessage(Component.literal("Слот: сила!"));
                    }
                    case 1 -> {
                        effect(p, MobEffects.MOVEMENT_SPEED, c.time(400), 2);
                        p.sendSystemMessage(Component.literal("Слот: скорость!"));
                    }
                    case 2 -> {
                        effect(p, MobEffects.DAMAGE_RESISTANCE, c.time(400), 1);
                        p.sendSystemMessage(Component.literal("Слот: защита!"));
                    }
                    default -> {
                        effect(p, MobEffects.REGENERATION, c.time(400), 1);
                        p.sendSystemMessage(Component.literal("Слот: регенерация!"));
                    }
                }
                burst(c, p.position(), ParticleTypes.FIREWORK);
            }
            case SHUTTER -> {
                push(p, look.scale(c.size(1.6)), 0.15);
                cone(c, c.size(6), 0.5, c.hit(11), ParticleTypes.CLOUD);
            }
            case JACKPOT -> {
                p.heal(p.getMaxHealth());
                effect(p, MobEffects.REGENERATION, 200, 3);
                effect(p, MobEffects.ABSORPTION, 800, 3);
                effect(p, MobEffects.DAMAGE_RESISTANCE, 400, 1);
                burst(c, p.position(), ParticleTypes.FIREWORK);
                level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1, 1);
            }
            case CHAIN -> {
                LivingEntity t = lookTarget(p, c.size(16));
                if (t == null) return false;
                line(level, p.getEyePosition(), t.position().add(0, 1, 0), ParticleTypes.CRIT);
                push(t, p.position().subtract(t.position()).scale(0.4), 0.3);
                damage(c, t, c.hit(7));
            }
            case KNIFE -> {
                LivingEntity t = lookTarget(p, c.size(24));
                if (t == null) return false;
                line(level, p.getEyePosition(), t.position().add(0, 1, 0), ParticleTypes.CRIT);
                damage(c, t, c.hit(9));
                effect(t, MobEffects.WITHER, 60, 0);
            }
            case SHADOW_STEP -> {
                effect(p, MobEffects.INVISIBILITY, c.time(160), 0);
                effect(p, MobEffects.MOVEMENT_SPEED, c.time(160), 2);
                burst(c, p.position(), ParticleTypes.LARGE_SMOKE);
            }
            case COPY -> {
                cone(c, c.size(8), 0.6, c.hit(8), ParticleTypes.SOUL);
                p.heal(3);
            }
            case RIKA_FIST -> {
                LivingEntity t = lookTarget(p, c.size(12));
                if (t == null) return false;
                damage(c, t, c.hit(20));
                push(t, look.scale(2.5), 0.5);
                burst(c, t.position(), ParticleTypes.SOUL);
                level.sendParticles(ParticleTypes.HEART, t.getX(), t.getY() + 1.5, t.getZ(), 6, 0.4, 0.4, 0.4, 0);
            }
            case PURE_LOVE -> {
                beam(c, c.time(30), 2.5, c.hit(34), ParticleTypes.END_ROD);
                level.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.5, p.getZ(), 10, 0.6, 0.6, 0.6, 0.1);
            }
            case VOID_QUICK, SHRINE_QUICK, YUJI_QUICK -> Domains.quick(c);
            case VOID, SHRINE_DOMAIN, SHADOW_QUICK, SHADOW_DOMAIN, YUJI_DOMAIN -> Domains.open(c);
        }
        if (ability.selfOnly()) {
            if (rank >= 3) effect(p, MobEffects.REGENERATION, 100, 1);
            if (rank >= 5) effect(p, MobEffects.ABSORPTION, 400, 1);
        }
        return true;
    }

    /** Мгновенный луч: каждого задевает один раз. */
    private static void beam(Cast c, int range, double width, float amount, ParticleOptions particle) {
        ServerPlayer p = c.p();
        ServerLevel level = p.serverLevel();
        Vec3 start = p.getEyePosition();
        Vec3 dir = p.getViewVector(1.0F);
        Set<UUID> hit = new HashSet<>();
        for (int i = 1; i <= range; i++) {
            Vec3 pos = start.add(dir.scale(i));
            level.sendParticles(particle, pos.x, pos.y, pos.z, c.particles(6), width / 3, width / 3, width / 3, 0.02);
            for (LivingEntity e : around(p, pos, width)) {
                if (hit.add(e.getUUID())) damage(c, e, amount);
            }
        }
    }

    static void line(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions particle) {
        int n = (int) from.distanceTo(to) * 2 + 1;
        for (int i = 0; i <= n; i++) {
            Vec3 pos = from.lerp(to, (double) i / n);
            level.sendParticles(particle, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
        }
    }

    static boolean canContinue(ServerPlayer p) {
        return !p.hasDisconnected() && p.isAlive() && !p.isSpectator() && !SealManager.isSealed(p);
    }

    static void wolf(Cast c, Vec3 pos, int ticks) {
        ServerLevel level = c.p().serverLevel();
        Wolf wolf = EntityType.WOLF.create(level);
        if (wolf == null) return;
        wolf.moveTo(pos.x, pos.y, pos.z, c.p().getYRot(), 0);
        wolf.tame(c.p());
        wolf.getPersistentData().putLong("jjk_expire", c.p().server.overworld().getGameTime() + ticks);
        wolf.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, ticks, c.rank() - 1));
        level.addFreshEntity(wolf);
        burst(c, pos, ParticleTypes.LARGE_SMOKE);
    }

    /** Летит вперёд сквозь всё и задевает каждого один раз. Блоки не ломает. */
    private static void purple(Cast c) {
        ServerPlayer p = c.p();
        ServerLevel level = p.serverLevel();
        Vec3 start = p.getEyePosition();
        Vec3 dir = p.getViewVector(1.0F);
        double width = c.size(2.0);
        Set<UUID> hit = new HashSet<>();
        for (int i = 1; i <= c.time(36); i++) {
            Vec3 pos = start.add(dir.scale(i * 1.3 + 1));
            Scheduler.later(i, () -> {
                if (!canContinue(p) || p.serverLevel() != level) return;
                level.sendParticles(ParticleTypes.DRAGON_BREATH, pos.x, pos.y, pos.z, c.particles(15),
                        width / 3, width / 3, width / 3, 0.01);
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.x, pos.y, pos.z, 20,
                        width / 2, width / 2, width / 2, 0.1);
                for (LivingEntity e : around(p, pos, width)) {
                    if (hit.add(e.getUUID())) damage(c, e, c.hit(28));
                }
            });
        }
    }

    /** Огненная стрела: летит до первой цели или стены и взрывается. */
    private static void fuga(Cast c) {
        ServerPlayer p = c.p();
        ServerLevel level = p.serverLevel();
        Vec3 start = p.getEyePosition();
        Vec3 dir = p.getViewVector(1.0F);
        float multiplier = Domains.isActive(p, Ability.SHRINE_DOMAIN) ? 2.0F : 1.0F;
        boolean[] done = {false};
        int steps = c.time(30);
        for (int i = 1; i <= steps; i++) {
            Vec3 from = start.add(dir.scale((i - 1) * 1.5));
            Vec3 to = start.add(dir.scale(i * 1.5));
            boolean last = i == steps;
            Scheduler.later(i, () -> {
                if (done[0] || !canContinue(p) || p.serverLevel() != level) return;
                level.sendParticles(ParticleTypes.FLAME, to.x, to.y, to.z, c.particles(10), 0.2, 0.2, 0.2, 0.02);
                boolean wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS;
                if (!wall && !last && around(p, to, 1.0).isEmpty()) return;
                done[0] = true;
                Vec3 center = wall ? from : to;
                double radius = c.size(5) * multiplier;
                for (LivingEntity e : around(p, center, radius)) {
                    e.setSecondsOnFire(4 + c.rank() * 2);
                    damage(c, e, c.hit(22) * multiplier);
                }
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z,
                        c.rank(), radius / 3, 0.5, radius / 3, 0);
                level.sendParticles(ParticleTypes.LAVA, center.x, center.y, center.z, c.particles(30),
                        radius / 2, 1, radius / 2, 0);
                level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE,
                        SoundSource.PLAYERS, 2, 0.7F);
            });
        }
    }

    /** Данные для панели на экране. */
    public static void sendHud(ServerPlayer p) {
        Ability sel = Progress.selected(p);
        if (sel == null) return;
        long now = p.server.overworld().getGameTime();
        long left = COOLDOWN.getOrDefault(p.getUUID() + ":" + sel.name(), 0L) - now;
        int level = Progress.level(p);
        Network.CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> p),
                new Network.Hud((int) Progress.ce(p), Progress.maxCe(p), (int) Math.max(0, left),
                        sel.cooldownTicks(Progress.rank(p, sel)), sel.title, level, Progress.xp(p),
                        Progress.xpNeeded(level), sel.cost()));
    }

    /** Обратная проклятая техника: лечение за проклятую энергию. */
    public static void reverse(ServerPlayer p) {
        if (!canContinue(p)) return;
        if (Mana.playerClass(p).isEmpty()) {
            say(p, "Сначала выберите класс в книге");
            return;
        }
        long now = p.server.overworld().getGameTime();
        String key = p.getUUID() + ":rct";
        long left = COOLDOWN.getOrDefault(key, 0L) - now;
        if (left > 0) {
            say(p, "Обратная техника: перезарядка " + (left / 20 + 1) + " с");
            return;
        }
        if (!Progress.hasCe(p, 40)) {
            say(p, "Не хватает проклятой энергии: нужно 40");
            return;
        }
        Progress.spendCe(p, 40);
        COOLDOWN.put(key, now + 400);
        effect(p, MobEffects.REGENERATION, 120, 3);
        p.removeEffect(MobEffects.POISON);
        p.removeEffect(MobEffects.WITHER);
        p.removeEffect(MobEffects.WEAKNESS);
        ServerLevel level = p.serverLevel();
        level.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.2, p.getZ(), 12, 0.5, 0.6, 0.5, 0.1);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1, p.getZ(), 30, 0.6, 0.8, 0.6, 0.1);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1, 1.6F);
        say(p, "Обратная проклятая техника");
        sendHud(p);
    }

    private static void say(ServerPlayer p, String text) {
        p.displayClientMessage(Component.literal(text), true);
    }

    static void damage(Cast c, LivingEntity e, float amount) {
        ServerPlayer p = c.p();
        casting = true;
        boolean hurt;
        try {
            hurt = e.hurt(p.damageSources().indirectMagic(p, p), amount);
        } finally {
            casting = false;
        }
        if (!hurt) return;
        if (c.rank() >= 3) {
            switch (c.ability().owner) {
                case INFINITY, BLACK_FLASH -> effect(e, MobEffects.MOVEMENT_SLOWDOWN, 60, 1);
                case SLASHES -> effect(e, MobEffects.WITHER, 60, 0);
                case SHADOWS -> effect(e, MobEffects.BLINDNESS, 60, 0);
                case BOOGIE -> effect(p, MobEffects.MOVEMENT_SPEED, 100, 0);
                case STRAW_DOLL -> effect(e, MobEffects.POISON, 100, 0);
                case SPEECH -> effect(e, MobEffects.WEAKNESS, 100, 0);
                case NANAMI, YUTA -> effect(e, MobEffects.WEAKNESS, 100, 0);
                case MAKI, TOJI, HAKARI -> effect(e, MobEffects.MOVEMENT_SLOWDOWN, 60, 1);
                case GETO -> effect(e, MobEffects.POISON, 100, 0);
            }
        }
        if (c.rank() >= 5) {
            switch (c.ability().owner) {
                case INFINITY -> effect(e, MobEffects.LEVITATION, 20, 1);
                case SLASHES -> p.heal(amount * 0.1F);
                case SHADOWS -> effect(e, MobEffects.WITHER, 60, 1);
                case BOOGIE -> effect(p, MobEffects.DAMAGE_RESISTANCE, 100, 0);
                case BLACK_FLASH -> effect(p, MobEffects.DAMAGE_BOOST, 100, 0);
                case STRAW_DOLL -> {
                    effect(e, MobEffects.WEAKNESS, 100, 1);
                    effect(e, MobEffects.GLOWING, 100, 0);
                }
                case SPEECH -> effect(e, MobEffects.DIG_SLOWDOWN, 100, 2);
                case NANAMI, MAKI, GETO, HAKARI, TOJI, YUTA -> p.heal(amount * 0.05F);
            }
        }
    }

    private static void cone(Cast c, double range, double minDot, float amount, ParticleOptions particle) {
        ServerPlayer p = c.p();
        Vec3 look = p.getViewVector(1.0F);
        for (LivingEntity e : nearby(p, range)) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize();
            if (look.dot(to) > minDot && p.hasLineOfSight(e)) {
                damage(c, e, amount);
                particles(p.serverLevel(), e, particle, c.particles(4));
            }
        }
    }

    static void particles(ServerLevel level, LivingEntity e, ParticleOptions particle, int count) {
        level.sendParticles(particle, e.getX(), e.getY() + 1, e.getZ(), count, 0.5, 0.5, 0.5, 0);
    }

    private static Vec3 away(ServerPlayer p, LivingEntity e) {
        return e.position().subtract(p.position()).normalize();
    }

    private static void push(LivingEntity e, Vec3 motion, double y) {
        e.setDeltaMovement(motion.x, y, motion.z);
        e.hurtMarked = true;
    }

    static void effect(LivingEntity e, MobEffect effect, int ticks, int amplifier) {
        e.addEffect(new MobEffectInstance(effect, ticks, amplifier));
    }

    private static void burst(Cast c, Vec3 pos, ParticleOptions particle) {
        c.p().serverLevel().sendParticles(particle, pos.x, pos.y + 1, pos.z, c.particles(30), 0.8, 0.8, 0.8, 0.1);
    }

    static boolean valid(ServerPlayer p, LivingEntity e) {
        return e != p && !(e instanceof Mahoraga) && !(e instanceof GojoNpc) && !(e instanceof NpcCharacter) && e.isAlive() && !e.isSpectator() && !(e instanceof CubeKeeper)
                && !(e instanceof TamableAnimal pet && pet.isOwnedBy(p));
    }

    static List<LivingEntity> nearby(ServerPlayer p, double r) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r),
                e -> valid(p, e));
    }

    static List<LivingEntity> around(ServerPlayer p, Vec3 center, double r) {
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
