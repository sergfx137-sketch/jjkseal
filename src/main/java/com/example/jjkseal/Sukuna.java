package com.example.jjkseal;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Босс: Рёмен Сукуна. Рубит разрезами вблизи и бросает Фугу издалека. */
public class Sukuna extends Monster implements GeoEntity {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(Component.literal("Рёмен Сукуна"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);

    public Sukuna(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 200;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 400.0D).add(Attributes.ATTACK_DAMAGE, 14.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D).add(Attributes.ARMOR, 6.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6D).add(Attributes.FOLLOW_RANGE, 40.0D);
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

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bossEvent.setProgress(getHealth() / getMaxHealth());
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) return;
        double distance = distanceTo(target);
        if (tickCount % 70 == 0 && distance < 14) slash(target);
        if (tickCount % 300 == 0 && distance > 6 && distance < 32) fuga(target);
    }

    private boolean ally(LivingEntity e) {
        return e == this || e instanceof Sukuna || e instanceof GojoNpc || e instanceof Curse || e instanceof BossMob;
    }

    private void slash(LivingEntity target) {
        ServerLevel level = (ServerLevel) level();
        swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        Vec3 dir = target.position().subtract(position()).normalize();
        for (int i = 1; i <= 12; i++) {
            Vec3 p = position().add(0, 1.2, 0).add(dir.scale(i));
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.x, p.y, p.z, 2, 0.3, 0.5, 0.3, 0);
            level.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 4, 0.3, 0.5, 0.3, 0.1);
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(14),
                x -> !ally(x) && x.isAlive())) {
            Vec3 to = e.position().subtract(position()).normalize();
            if (dir.dot(to) > 0.6) e.hurt(damageSources().mobAttack(this), 10.0F);
        }
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.0F, 0.6F);
    }

    /** Огненная стрела: взрыв в месте, где стоит цель. */
    private void fuga(LivingEntity target) {
        ServerLevel level = (ServerLevel) level();
        Vec3 c = target.position();
        for (int i = 1; i <= 8; i++) {
            Vec3 p = position().add(0, 1.5, 0).add(c.subtract(position()).scale(i / 8.0));
            level.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 10, 0.2, 0.2, 0.2, 0.02);
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 1, c.z, 2, 1, 0.5, 1, 0);
        level.sendParticles(ParticleTypes.LAVA, c.x, c.y + 1, c.z, 40, 2, 1, 2, 0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(5),
                x -> !ally(x) && x.isAlive())) {
            e.setSecondsOnFire(6);
            e.hurt(damageSources().mobAttack(this), 18.0F);
        }
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 3.0F, 0.7F);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(GeoUtil.controller(this, "sukuna"));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
