package com.example.jjkseal;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.level.Level;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Божественный генерал Махорага: адаптируется к любому типу урона. */
public class Mahoraga extends IronGolem implements GeoEntity {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private UUID ownerId;
    private final Map<String, Integer> adapt = new HashMap<>();

    public Mahoraga(EntityType<? extends IronGolem> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() {
        return IronGolem.createAttributes().add(Attributes.MAX_HEALTH, 300.0D)
                .add(Attributes.ATTACK_DAMAGE, 20.0D).add(Attributes.MOVEMENT_SPEED, 0.32D);
    }

    public void setOwner(ServerPlayer owner, int rank, int lifeTicks) {
        ownerId = owner.getUUID();
        setPlayerCreated(true);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(200 + 50 * rank);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(15 + 5 * rank);
        setHealth(getMaxHealth());
        setPersistenceRequired();
        getPersistentData().putLong("jjk_expire", owner.server.overworld().getGameTime() + lifeTicks);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return super.hurt(source, amount);
        if (source.getEntity() != null && source.getEntity().getUUID().equals(ownerId)) return false;
        String key = source.type().msgId();
        int n = adapt.merge(key, 1, Integer::sum);
        // каждое повторное попадание того же типа урона слабее; потолок снижения 90%
        float reduction = Math.min(0.9F, 0.25F * (n - 1));
        if (n == 2 || n == 5) {
            ServerPlayer owner = owner();
            if (owner != null) owner.displayClientMessage(Component.literal("Махорага адаптируется: " + key
                    + " (-" + (int) (Math.min(0.9F, 0.25F * n) * 100) + "%)"), true);
            ((net.minecraft.server.level.ServerLevel) level()).sendParticles(ParticleTypes.END_ROD,
                    getX(), getY() + 2.5, getZ(), 40, 0.6, 0.8, 0.6, 0.1);
        }
        return super.hurt(source, amount * (1 - reduction));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            if (getAttackTick() > 0) return state.setAndContinue(RawAnimation.begin().thenPlay("animation.mahoraga.attack"));
            if (state.isMoving()) return state.setAndContinue(RawAnimation.begin().thenLoop("animation.mahoraga.walk"));
            return state.setAndContinue(RawAnimation.begin().thenLoop("animation.mahoraga.idle"));
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    private int attackTicks;

    // голем рассылает событие 4 при ударе: по нему запускаем анимацию на клиенте
    @Override
    public void handleEntityEvent(byte id) {
        if (id == 4) attackTicks = 12;
        super.handleEntityEvent(id);
    }

    private int getAttackTick() { return attackTicks; }

    private ServerPlayer owner() {
        return ownerId == null || getServer() == null ? null : getServer().getPlayerList().getPlayer(ownerId);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (attackTicks > 0) attackTicks--;
        if (level().isClientSide) return;
        ServerPlayer owner = owner();
        if (owner == null || !owner.isAlive()) { discard(); return; }
        var level = (net.minecraft.server.level.ServerLevel) level();
        if (tickCount % 10 == 0 && (getTarget() == null || !getTarget().isAlive())) {
            LivingEntity t = owner.getLastHurtByMob() != null ? owner.getLastHurtByMob() : owner.getLastHurtMob();
            if (t == null || !t.isAlive() || t == this) {
                t = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(20),
                        e -> e instanceof Enemy && e.isAlive()).stream().findFirst().orElse(null);
            }
            if (t != null && t != owner) setTarget(t);
        }
    }
}
