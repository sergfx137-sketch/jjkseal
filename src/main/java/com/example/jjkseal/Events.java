package com.example.jjkseal;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = JJKSeal.MODID)
public final class Events {
    @SubscribeEvent
    public static void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        Scheduler.tick();
        Domains.tick(server);
        SealManager.tick(server);
        if (server.getTickCount() % 10 == 0) removeCopies(server);
    }

    /** На сервере остаётся только одна копия куба; подделки и дубли удаляются. */
    private static void removeCopies(MinecraftServer server) {
        boolean found = false;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ItemStack carried = p.containerMenu.getCarried();
            if (carried.is(JJKSeal.PRISON_CUBE.get())) {
                if (!found && SealManager.isRealCube(server, carried)) found = true;
                else p.containerMenu.setCarried(ItemStack.EMPTY);
            }
            for (var inv : new net.minecraft.world.Container[]{p.getInventory(), p.getEnderChestInventory()}) {
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    ItemStack s = inv.getItem(i);
                    if (!s.is(JJKSeal.PRISON_CUBE.get())) continue;
                    if (!found && SealManager.isRealCube(server, s)) found = true;
                    else inv.setItem(i, ItemStack.EMPTY);
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void useOnEntity(PlayerInteractEvent.EntityInteract event) {
        if (!event.getItemStack().is(JJKSeal.PRISON_CUBE.get())) return;
        if (!(event.getTarget() instanceof LivingEntity target) || target instanceof CubeKeeper) return;
        if (event.getEntity() instanceof ServerPlayer p) SealManager.tryUseOn(p, target, event.getHand());
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void attack(LivingAttackEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        // пленник неуязвим, техника «Бесконечность» блокирует атаки
        if (SealManager.isSealed(e) || (e instanceof ServerPlayer p && event.getSource().getEntity() != null
                && Abilities.active(Abilities.INFINITY, p))) {
            event.setCanceled(true);
        }
    }

    // характеристика «Защита»
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void defense(LivingHurtEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setAmount(event.getAmount() * (1 - 0.02F * Progress.stat(p, Stat.DEFENSE)));
        }
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            Progress.apply(p);
            p.setHealth(p.getMaxHealth());
        }
    }

    @SubscribeEvent
    public static void hurt(LivingHurtEvent event) {
        if (event.getSource().getDirectEntity() instanceof ServerPlayer p && !Abilities.casting
                && Abilities.active(Abilities.FLASH, p)) {
            Abilities.FLASH.remove(p.getUUID());
            event.setAmount(event.getAmount() * Abilities.FLASH_POWER.getOrDefault(p.getUUID(), 2.5F));
            p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.FLASH,
                    event.getEntity().getX(), event.getEntity().getY() + 1, event.getEntity().getZ(), 1, 0, 0, 0, 0);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide) return;
        if (SealManager.isSealed(dead)) SealData.get(dead.getServer()).clearSeal();
        // монстр: +1 мана, +1 очко прокачки и опыт; игрок: +5 маны. Убийства волков идут хозяину
        Entity source = event.getSource().getEntity();
        if (source instanceof TamableAnimal pet) source = pet.getOwner();
        if (source instanceof ServerPlayer killer && killer != dead) {
            if (dead instanceof Player) Mana.add(killer, 5);
            else if (dead instanceof Enemy) {
                if (dead instanceof Sukuna) Progress.givePoints(killer, 10);
                Mana.add(killer, 1);
                Progress.rewardKill(killer, dead.getMaxHealth());
            }
        }
    }

    @SubscribeEvent
    public static void livingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide || !e.getPersistentData().contains("jjk_expire")) return;
        if (e.getServer().overworld().getGameTime() >= e.getPersistentData().getLong("jjk_expire")) e.discard();
    }

    @SubscribeEvent
    public static void travel(EntityTravelToDimensionEvent event) {
        if (!SealManager.moving && SealManager.isSealed(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void pearl(EntityTeleportEvent.EnderPearl event) {
        if (SealManager.isSealed(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void chorus(EntityTeleportEvent.ChorusFruit event) {
        if (SealManager.isSealed(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void place(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof Player p && !p.isCreative()
                && p.level().dimension() == SealManager.PRISON) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Progress.apply(p);
        SealData d = SealData.get(p.server);
        String key = p.getUUID().toString();
        if (d.pending.contains(key)) {
            var pos = d.pending.getCompound(key);
            d.pending.remove(key);
            d.setDirty();
            Scheduler.later(5, () -> SealManager.move(p, SealManager.readLevel(p.server, pos), SealManager.readPos(pos)));
        }
    }

    @SubscribeEvent
    public static void stopping(net.minecraftforge.event.server.ServerStoppingEvent event) {
        Domains.shutdown();
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        Scheduler.clear();
        SealManager.reset();
        Abilities.reset();
    }
}
