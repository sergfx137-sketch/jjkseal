package com.example.jjkseal;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Set;

/** Обычный предмет, а не блок, поэтому поставить его нельзя. */
public class PrisonCubeItem extends Item {
    public PrisonCubeItem(Properties properties) { super(properties); }

    // ПКМ по блоку: выпустить пленника на этот блок
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        // иначе после освобождения следом сработал бы use() (самозапечатывание при Shift)
        if (ctx.getLevel().isClientSide) return InteractionResult.SUCCESS;
        if (!(ctx.getPlayer() instanceof ServerPlayer player)) return InteractionResult.PASS;
        if (!SealManager.isRealCube(player.server, ctx.getItemInHand())) return InteractionResult.PASS;
        SealData d = SealData.get(player.server);
        if (d.sealed == null) return InteractionResult.PASS;
        if (ctx.getLevel().dimension() == SealManager.PRISON) return InteractionResult.FAIL;

        BlockPos up = ctx.getClickedPos().above();
        ServerLevel level = (ServerLevel) ctx.getLevel();
        if (!level.getBlockState(up).getCollisionShape(level, up).isEmpty()) {
            player.displayClientMessage(Component.literal("Над блоком нет места"), true);
            return InteractionResult.FAIL;
        }
        if (!SealManager.release(player.server, level, Vec3.atBottomCenterOf(up))) {
            player.displayClientMessage(Component.literal("Пленник пока не загружен, попробуйте ещё раз"), true);
            return InteractionResult.FAIL;
        }
        return InteractionResult.SUCCESS;
    }

    // ПКМ в воздух: Shift = запечатать себя, иначе навести на игрока
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
        if (user instanceof ServerPlayer player) {
            if (player.isShiftKeyDown()) {
                SealManager.selfSeal(player, hand);
            } else {
                Vec3 start = player.getEyePosition();
                Vec3 look = player.getViewVector(1.0F).scale(16);
                AABB box = player.getBoundingBox().expandTowards(look).inflate(1);
                EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, start, start.add(look), box,
                        e -> e instanceof Player && !e.isSpectator(), 256);
                if (hit != null && hit.getEntity() instanceof ServerPlayer target && player.hasLineOfSight(target)) {
                    SealManager.tryUseOn(player, target, hand);
                }
            }
        }
        return InteractionResultHolder.sidedSuccess(user.getItemInHand(hand), level.isClientSide);
    }

    // выброшенный куб не пропадает, а из пустоты возвращается на спавн
    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) return false;
        if (!SealManager.isRealCube(level.getServer(), stack)) {
            entity.discard();
            return true;
        }
        entity.setUnlimitedLifetime();
        entity.setInvulnerable(true);
        if (entity.getY() < level.getMinBuildHeight() - 16 || level.dimension() == SealManager.PRISON) {
            ServerLevel home = level.getServer().overworld();
            BlockPos spawn = home.getSharedSpawnPos();
            entity.setDeltaMovement(Vec3.ZERO);
            entity.teleportTo(home, spawn.getX() + 0.5, spawn.getY() + 1, spawn.getZ() + 0.5, Set.of(), 0, 0);
            return true;
        }
        return false;
    }

    @Override
    public boolean isFoil(ItemStack stack) { return true; }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> text, TooltipFlag flag) {
        text.add(Component.literal("ПКМ по мобу: запечатать"));
        text.add(Component.literal("ПКМ по игроку: следить 5 секунд"));
        text.add(Component.literal("Shift + ПКМ в воздух: запечатать себя"));
        text.add(Component.literal("ПКМ по блоку: освободить"));
    }
}
