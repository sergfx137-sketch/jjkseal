package com.example.jjkseal;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.Level;

/** Проклятые орудия и расходуемые предметы. */
public final class CursedWeapons {
    /** Меч расщепления души: к каждому удару добавляет урон, который не гасится бронёй. */
    public static class SplitSoulKatana extends SwordItem {
        public SplitSoulKatana(Properties p) { super(JJKTier.CURSED, 4, -2.0F, p.rarity(Rarity.RARE)); }

        @Override
        public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            if (!target.level().isClientSide) {
                target.invulnerableTime = 0;
                target.hurt(attacker.damageSources().magic(), 4.0F);
                ((ServerLevel) target.level()).sendParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX(),
                        target.getY() + 1, target.getZ(), 12, 0.3, 0.5, 0.3, 0.05);
            }
            return super.hurtEnemy(stack, target, attacker);
        }
    }

    /** Обратное копьё небес: пробивает «Бесконечность» и снимает эффекты с цели. */
    public static class InvertedSpear extends SwordItem {
        public InvertedSpear(Properties p) { super(JJKTier.CURSED, 5, -2.2F, p.rarity(Rarity.EPIC)); }

        @Override
        public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            if (!target.level().isClientSide) {
                if (target instanceof ServerPlayer tp) Abilities.INFINITY.remove(tp.getUUID());
                target.removeAllEffects();
                ((ServerLevel) target.level()).sendParticles(ParticleTypes.ENCHANTED_HIT, target.getX(),
                        target.getY() + 1, target.getZ(), 20, 0.3, 0.5, 0.3, 0.2);
            }
            return super.hurtEnemy(stack, target, attacker);
        }
    }

    /** Игривое облако: тяжёлая дубина, сильно отбрасывает. */
    public static class PlayfulCloud extends SwordItem {
        public PlayfulCloud(Properties p) { super(JJKTier.CURSED, 8, -3.1F, p.rarity(Rarity.RARE)); }

        @Override
        public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            if (!target.level().isClientSide) {
                target.knockback(1.6, attacker.getX() - target.getX(), attacker.getZ() - target.getZ());
                ((ServerLevel) target.level()).sendParticles(ParticleTypes.EXPLOSION, target.getX(),
                        target.getY() + 1, target.getZ(), 1, 0, 0, 0, 0);
            }
            return super.hurtEnemy(stack, target, attacker);
        }
    }

    /** Палец Сукуны: съесть, чтобы получить много опыта. */
    public static class CursedFinger extends Item {
        public CursedFinger(Properties p) { super(p.rarity(Rarity.EPIC).stacksTo(20).fireResistant()); }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer sp) {
                if (Progress.selected(sp) == null) {
                    sp.displayClientMessage(Component.literal("Сначала выберите класс в книге"), true);
                    return InteractionResultHolder.fail(stack);
                }
                Progress.addXp(sp, 100);
                Progress.givePoints(sp, 1);
                sp.displayClientMessage(Component.literal("Вы поглотили палец: +100 опыта, +1 очко"), true);
                stack.shrink(1);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public boolean isFoil(ItemStack stack) { return true; }
    }

    /** Шар проклятия: полностью восстанавливает проклятую энергию. */
    public static class CurseOrb extends Item {
        public CurseOrb(Properties p) { super(p.stacksTo(16)); }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer sp) {
                if (Progress.selected(sp) == null) {
                    sp.displayClientMessage(Component.literal("Сначала выберите класс в книге"), true);
                    return InteractionResultHolder.fail(stack);
                }
                Progress.regenCe(sp, Progress.maxCe(sp));
                Mana.add(sp, 1);
                sp.displayClientMessage(Component.literal("Проклятая энергия восстановлена"), true);
                stack.shrink(1);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }
}
