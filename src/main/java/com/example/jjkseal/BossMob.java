package com.example.jjkseal;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Боссы: Тоджи, Гето, Махито и Джого, у каждого своя тактика. */
public class BossMob extends Monster implements GeoEntity {
    public enum Kind {
        TOJI("toji", "Тоджи Фусигуро", BossEvent.BossBarColor.WHITE),
        GETO("geto", "Гето Сугуру", BossEvent.BossBarColor.PURPLE),
        MAHITO("mahito", "Махито", BossEvent.BossBarColor.BLUE),
        JOGO("jogo", "Джого", BossEvent.BossBarColor.RED);

        public final String model;
        public final String title;
        final BossEvent.BossBarColor color;

        Kind(String model, String title, BossEvent.BossBarColor color) {
            this.model = model;
            this.title = title;
            this.color = color;
        }
    }

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Kind kind;
    private final ServerBossEvent bossEvent;

    public BossMob(EntityType<? extends Monster> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        this.bossEvent = new ServerBossEvent(Component.literal(kind.title), kind.color, BossEvent.BossBarOverlay.PROGRESS);
        xpReward = 150;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes(Kind kind) {
        AttributeSupplier.Builder b = Monster.createMonsterAttributes().add(Attributes.FOLLOW_RANGE, 40.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5D);
        return switch (kind) {
            case TOJI -> b.add(Attributes.MAX_HEALTH, 260.0D).add(Attributes.ATTACK_DAMAGE, 16.0D)
                    .add(Attributes.MOVEMENT_SPEED, 0.42D).add(Attributes.ARMOR, 4.0D);
            case GETO -> b.add(Attributes.MAX_HEALTH, 300.0D).add(Attributes.ATTACK_DAMAGE, 10.0D)
                    .add(Attributes.MOVEMENT_SPEED, 0.3D).add(Attributes.ARMOR, 4.0D);
            case MAHITO -> b.add(Attributes.MAX_HEALTH, 340.0D).add(Attributes.ATTACK_DAMAGE, 12.0D)
                    .add(Attributes.MOVEMENT_SPEED, 0.34D).add(Attributes.ARMOR, 2.0D);
            case JOGO -> b.add(Attributes.MAX_HEALTH, 320.0D).add(Attributes.ATTACK_DAMAGE, 12.0D)
                    .add(Attributes.MOVEMENT_SPEED, 0.28D).add(Attributes.ARMOR, 3.0D);
        };
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2D, false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    private boolean ally(LivingEntity e) {
        return e == this || e instanceof BossMob || e instanceof Sukuna || e instanceof Curse
                || e instanceof GojoNpc || e instanceof NpcCharacter;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bossEvent.setProgress(getHealth() / getMaxHealth());
        LivingEntity t = getTarget();
        if (t == null || !t.isAlive()) return;
        double d = distanceTo(t);
        ServerLevel level = (ServerLevel) level();
        switch (kind) {
            case TOJI -> {
                if (tickCount % 50 == 0 && d > 4 && d < 16) {
                    Vec3 dir = t.position().subtract(position()).normalize();
                    setDeltaMovement(dir.x * 1.3, 0.25, dir.z * 1.3);
                    hurtMarked = true;
                    level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.5, getZ(), 15, 0.3, 0.2, 0.3, 0.05);
                }
                if (tickCount % 140 == 0 && d < 6) {
                    swing(InteractionHand.MAIN_HAND);
                    t.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1));
                    t.hurt(damageSources().mobAttack(this), 6.0F);
                }
            }
            case GETO -> {
                if (tickCount % 200 == 0 && level.getEntitiesOfClass(Curse.class, getBoundingBox().inflate(24)).size() < 6) {
                    for (int i = 0; i < 3; i++) {
                        JJKSeal.CURSE.get().spawn(level, blockPosition().offset(i * 2 - 2, 0, 2), MobSpawnType.MOB_SUMMONED);
                    }
                    level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 1, getZ(), 40, 1, 1, 1, 0.1);
                }
                if (tickCount % 360 == 0 && d < 26) dragon(level, t, d);
            }
            case MAHITO -> {
                if (tickCount % 100 == 0 && d < 12) {
                    swing(InteractionHand.MAIN_HAND);
                    t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 1));
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 160, 1));
                    t.addEffect(new MobEffectInstance(MobEffects.HUNGER, 160, 1));
                    heal(10.0F);
                    level.sendParticles(ParticleTypes.SOUL, t.getX(), t.getY() + 1, t.getZ(), 30, 0.4, 0.6, 0.4, 0.05);
                }
            }
            case JOGO -> {
                if (tickCount % 80 == 0 && d < 28) volley(level, t);
                if (tickCount % 320 == 0) volcano(level);
            }
        }
    }

    private void dragon(ServerLevel level, LivingEntity target, double distance) {
        Vec3 dir = target.position().subtract(position()).normalize();
        Set<UUID> hit = new HashSet<>();
        for (int i = 1; i <= Math.min(26, distance + 2); i++) {
            Vec3 pos = position().add(0, 1.5, 0).add(dir.scale(i));
            level.sendParticles(ParticleTypes.DRAGON_BREATH, pos.x, pos.y, pos.z, 6, 0.4, 0.4, 0.4, 0.02);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(1.5),
                    x -> !ally(x) && x.isAlive())) {
                if (hit.add(e.getUUID())) e.hurt(damageSources().mobAttack(this), 14.0F);
            }
        }
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2.0F, 1.2F);
    }

    private void volley(ServerLevel level, LivingEntity target) {
        Vec3 c = target.position();
        for (int i = 1; i <= 8; i++) {
            Vec3 p = position().add(0, 2, 0).add(c.subtract(position()).scale(i / 8.0));
            level.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 8, 0.2, 0.2, 0.2, 0.02);
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 1, c.z, 1, 0.5, 0.3, 0.5, 0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(3),
                x -> !ally(x) && x.isAlive())) {
            e.setSecondsOnFire(4);
            e.hurt(damageSources().mobAttack(this), 12.0F);
        }
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 2.0F, 0.8F);
    }

    private void volcano(ServerLevel level) {
        for (int i = 0; i < 60; i++) {
            double a = i * Math.PI / 30;
            level.sendParticles(ParticleTypes.LAVA, getX() + Math.cos(a) * 6, getY() + 0.3, getZ() + Math.sin(a) * 6, 2, 0.1, 0.4, 0.1, 0);
            level.sendParticles(ParticleTypes.FLAME, getX() + Math.cos(a) * 3, getY() + 0.3, getZ() + Math.sin(a) * 3, 2, 0.1, 0.8, 0.1, 0.02);
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(6), x -> !ally(x) && x.isAlive())) {
            e.setSecondsOnFire(5);
            e.hurt(damageSources().mobAttack(this), 10.0F);
            Vec3 away = e.position().subtract(position()).normalize();
            e.setDeltaMovement(away.x * 1.5, 0.6, away.z * 1.5);
            e.hurtMarked = true;
        }
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 3.0F, 0.5F);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(GeoUtil.controller(this, kind.model));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
