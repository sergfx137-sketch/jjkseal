package com.example.jjkseal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class SealManager {
    public static final ResourceKey<Level> PRISON =
            ResourceKey.create(Registries.DIMENSION, new ResourceLocation(JJKSeal.MODID, "prison"));

    private static final int GAZE_TICKS = 100;   // 5 секунд
    private static final double RANGE = 16.0D;
    private static final int ESCAPE_ROLL = 1200; // бросок шанса раз в минуту

    private record Gaze(UUID target, InteractionHand hand, int ticks) {}
    private static final Map<UUID, Gaze> GAZES = new HashMap<>();

    /** true, пока мод сам перемещает существо */
    public static boolean moving;
    private static boolean animating;

    public static void reset() {
        GAZES.clear();
        moving = false;
        animating = false;
    }

    public static boolean isSealed(Entity e) {
        if (e.getServer() == null) return false;
        return e.getUUID().equals(SealData.get(e.getServer()).sealed);
    }

    private static void msg(Player p, String text) { p.displayClientMessage(Component.literal(text), true); }

    // ---------- куб ----------
    public static boolean isRealCube(MinecraftServer server, ItemStack stack) {
        if (!stack.is(JJKSeal.PRISON_CUBE.get())) return false;
        CompoundTag tag = stack.getTag();
        SealData d = SealData.get(server);
        return d.issued && tag != null && tag.hasUUID("cube") && tag.getUUID("cube").equals(d.cubeId);
    }

    public static boolean giveCube(ServerPlayer player) {
        SealData d = SealData.get(player.server);
        if (d.issued) return false;
        d.issued = true;
        d.setDirty();
        ItemStack stack = new ItemStack(JJKSeal.PRISON_CUBE.get());
        stack.getOrCreateTag().putUUID("cube", d.cubeId);
        if (!player.getInventory().add(stack)) player.drop(stack, false);
        return true;
    }

    // ---------- запечатывание ----------
    public static boolean canSeal(Entity target) {
        return target instanceof LivingEntity living && living.isAlive()
                && !(target instanceof ArmorStand) && !(target instanceof EnderDragon)
                && !(target instanceof CubeKeeper)
                && !(target instanceof Player p && p.isSpectator());
    }

    /** Мобы запечатываются сразу, за игроком нужно следить 5 секунд. */
    public static void tryUseOn(ServerPlayer user, LivingEntity target, InteractionHand hand) {
        if (!isRealCube(user.server, user.getItemInHand(hand))) { msg(user, "Это подделка куба"); return; }
        if (SealData.get(user.server).sealed != null) { msg(user, "В кубе уже кто-то есть"); return; }
        if (!canSeal(target) || user.level().dimension() == PRISON) { msg(user, "Это нельзя запечатать"); return; }

        if (target instanceof ServerPlayer) {
            Gaze old = GAZES.get(user.getUUID());
            if (old == null || !old.target().equals(target.getUUID())) {
                GAZES.put(user.getUUID(), new Gaze(target.getUUID(), hand, 0));
                msg(user, "Не сводите глаз с цели 5 секунд!");
            }
        } else {
            Scheduler.later(1, () -> seal(user, target, hand, false));
        }
    }

    public static void selfSeal(ServerPlayer user, InteractionHand hand) {
        if (!isRealCube(user.server, user.getItemInHand(hand))) { msg(user, "Это подделка куба"); return; }
        if (SealData.get(user.server).sealed != null) { msg(user, "В кубе уже кто-то есть"); return; }
        if (user.level().dimension() == PRISON) return;
        Scheduler.later(1, () -> seal(user, user, hand, true));
    }

    private static void seal(ServerPlayer user, LivingEntity target, InteractionHand hand, boolean self) {
        MinecraftServer server = user.server;
        SealData d = SealData.get(server);
        ItemStack cube = user.getItemInHand(hand);
        if (d.sealed != null || !isRealCube(server, cube) || !target.isAlive() || !user.isAlive()) return;
        ServerLevel prison = server.getLevel(PRISON);
        if (prison == null) { msg(user, "Измерение куба не загружено"); return; }

        ServerLevel from = (ServerLevel) target.level();
        Vec3 origin = target.position();
        buildBox(prison);
        effects(from, origin, SoundEvents.PORTAL_TRIGGER);

        d.returnPos = writePos(from, origin);
        String name = target.getName().getString();
        boolean isPlayer = target instanceof ServerPlayer;
        UUID id = target.getUUID();
        int targetMana = target instanceof Player p ? Mana.level(p) : 0;
        if (target instanceof Mob mob) mob.setPersistenceRequired();

        // сначала куб остаётся в обычном мире, потом существо уходит внутрь
        int seconds = Mana.dropSeconds(targetMana);
        if (self || seconds > 0) {
            ItemStack dropped = cube.copy();
            user.setItemInHand(hand, ItemStack.EMPTY);
            ItemEntity item = new ItemEntity(user.level(), user.getX(), user.getY() + 0.5, user.getZ(), dropped);
            item.setDeltaMovement(0, 0.1, 0);
            item.setPickUpDelay(Math.min(32000, Math.max(40, seconds * 20)));
            item.setUnlimitedLifetime();
            item.setInvulnerable(true);
            item.setGlowingTag(true);
            user.level().addFreshEntity(item);
            if (seconds > 0) msg(user, "Куб выпал из рук! Поднять можно через " + seconds + " с");
        }

        target.stopRiding();
        target.ejectPassengers();
        move(target, prison, new Vec3(8.5, 65, 8.5));

        d.sealed = id;
        d.sealedName = name;
        d.sealedIsPlayer = isPlayer;
        d.selfSealed = self;
        d.sealedTicks = 0;
        d.setDirty();
        server.getPlayerList().broadcastSystemMessage(Component.literal(name + " запечатан(а) в кубе!"), false);
        if (self && isPlayer) user.sendSystemMessage(Component.literal("Чтобы выйти самому: /unsealme"));
    }

    public static void move(Entity e, ServerLevel level, Vec3 pos) {
        moving = true;
        try {
            e.teleportTo(level, pos.x, pos.y, pos.z, Set.of(), e.getYRot(), e.getXRot());
            e.fallDistance = 0;
        } finally {
            moving = false;
        }
    }

    private static void buildBox(ServerLevel level) {
        level.setChunkForced(0, 0, true); // чтобы моб внутри оставался загружен
        for (int x = 2; x <= 14; x++)
            for (int y = 64; y <= 76; y++)
                for (int z = 2; z <= 14; z++) {
                    boolean wall = x == 2 || x == 14 || y == 64 || y == 76 || z == 2 || z == 14;
                    BlockPos p = new BlockPos(x, y, z);
                    if (wall) level.setBlockAndUpdate(p, JJKSeal.VOID_WALL.get().defaultBlockState());
                    else level.removeBlock(p, false);
                }
    }

    // ---------- освобождение ----------
    public static boolean release(MinecraftServer server, ServerLevel dest, Vec3 pos) {
        SealData d = SealData.get(server);
        if (d.sealed == null || animating) return false;
        if (d.sealedIsPlayer) {
            ServerPlayer p = server.getPlayerList().getPlayer(d.sealed);
            if (p == null) d.pending.put(d.sealed.toString(), writePos(dest, pos));
            else move(p, dest, pos);
        } else {
            ServerLevel prison = server.getLevel(PRISON);
            Entity e = prison == null ? null : prison.getEntity(d.sealed);
            if (e == null) return false;
            move(e, dest, pos);
        }
        String name = d.sealedName;
        d.clearSeal();
        effects(dest, pos, SoundEvents.ENDERMAN_TELEPORT);
        server.getPlayerList().broadcastSystemMessage(Component.literal(name + " освобождён(а) из куба"), false);
        return true;
    }

    /** Анимация 3 секунды, затем возврат туда, где запечатали. */
    public static boolean breakOut(ServerPlayer player, boolean reward) {
        if (!isSealed(player) || animating) return false;
        animating = true;
        title(player, "ПЕЧАТЬ ТРЕЩИТ...");
        for (int i = 1; i <= 60; i += 2) {
            final int step = i;
            Scheduler.later(step, () -> {
                if (!isSealed(player) || player.hasDisconnected()) return;
                ServerLevel level = player.serverLevel();
                for (int arm = 0; arm < 3; arm++) {
                    double a = step * 0.3 + arm * Math.PI * 2 / 3;
                    double r = 2.5 - step / 30.0;
                    level.sendParticles(ParticleTypes.END_ROD, player.getX() + Math.cos(a) * r,
                            player.getY() + step / 25.0, player.getZ() + Math.sin(a) * r, 3, 0, 0, 0, 0);
                }
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 1, player.getZ(),
                        20, 0.5, 1, 0.5, 0.1);
                if (step % 10 == 1) level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 0.5F + step / 40.0F);
            });
        }
        Scheduler.later(64, () -> {
            animating = false;
            SealData d = SealData.get(player.server);
            if (!isSealed(player) || player.hasDisconnected()) return;
            ServerLevel dest = readLevel(player.server, d.returnPos);
            Vec3 pos = readPos(d.returnPos);
            release(player.server, dest, pos);
            dest.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y + 1, pos.z, 1, 0, 0, 0, 0);
            dest.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 1, pos.z, 200, 0.3, 0.5, 0.3, 0.5);
            effects(dest, pos, SoundEvents.LIGHTNING_BOLT_THUNDER);
            title(player, "ПЕЧАТЬ СЛОМАНА");
            if (reward) reward(player);
        });
        return true;
    }

    private static void reward(ServerPlayer player) {
        var adv = player.server.getAdvancements().getAdvancement(new ResourceLocation(JJKSeal.MODID, "strongest"));
        if (adv != null) player.getAdvancements().award(adv, "done");
        giveBook(player);
    }

    public static void giveBook(ServerPlayer player) {
        ItemStack book = new ItemStack(JJKSeal.CLASS_BOOK.get());
        if (!player.getInventory().add(book)) player.drop(book, false);
    }

    // ---------- каждый тик ----------
    public static void tick(MinecraftServer server) {
        tickGazes(server);
        tickDummies(server);
        SealData d = SealData.get(server);
        if (d.sealed == null || !d.sealedIsPlayer || animating) return;
        ServerPlayer p = server.getPlayerList().getPlayer(d.sealed);
        ServerLevel prison = server.getLevel(PRISON);
        if (p == null || prison == null || !p.isAlive()) return;

        // сбежать другим способом нельзя
        boolean inside = p.level().dimension() == PRISON && p.getX() > 2 && p.getX() < 15
                && p.getZ() > 2 && p.getZ() < 15 && p.getY() >= 64 && p.getY() < 77;
        if (!inside) move(p, prison, new Vec3(8.5, 65, 8.5));
        if (p.tickCount % 100 == 0) p.getFoodData().eat(20, 1.0F);

        d.sealedTicks++;
        d.setDirty();
        if (d.sealedTicks % ESCAPE_ROLL == 0) {
            int chance = Mana.escapeChance(Mana.level(p));
            if (chance > 0 && p.getRandom().nextInt(100) < chance) breakOut(p, true);
        }
    }

    /** Неподвижные проклятия в кубе для фарма: возвращаются, пока в измерении есть игрок. */
    private static final int DUMMIES = 6;

    private static void tickDummies(MinecraftServer server) {
        if (server.getTickCount() % 100 != 0) return;
        ServerLevel prison = server.getLevel(PRISON);
        if (prison == null || prison.players().isEmpty()) return;
        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(2, 64, 2, 15, 77, 15);
        int have = prison.getEntitiesOfClass(Curse.class, box, c -> c.getTags().contains("jjk_dummy")).size();
        for (int i = have; i < DUMMIES; i++) {
            Curse c = JJKSeal.CURSE.get().create(prison);
            if (c == null) return;
            double x = 3.5 + prison.random.nextInt(11);
            double z = 3.5 + prison.random.nextInt(11);
            c.moveTo(x, 65, z, prison.random.nextFloat() * 360F, 0);
            c.setNoAi(true);
            c.setPersistenceRequired();
            c.addTag("jjk_dummy");
            prison.addFreshEntity(c);
        }
    }

    private static void tickGazes(MinecraftServer server) {
        for (var entry : new HashMap<>(GAZES).entrySet()) {
            UUID userId = entry.getKey();
            Gaze g = entry.getValue();
            ServerPlayer user = server.getPlayerList().getPlayer(userId);
            ServerPlayer target = server.getPlayerList().getPlayer(g.target());
            if (user == null || target == null || !canSeal(target) || SealData.get(server).sealed != null
                    || !isRealCube(server, user.getItemInHand(g.hand())) || !isWatching(user, target)) {
                GAZES.remove(userId);
                if (user != null) msg(user, "Запечатывание прервано");
                continue;
            }
            int t = g.ticks() + 1;
            if (t >= GAZE_TICKS) {
                GAZES.remove(userId);
                seal(user, target, g.hand(), false);
            } else {
                GAZES.put(userId, new Gaze(g.target(), g.hand(), t));
                if (t % 5 == 0) {
                    msg(user, String.format("Запечатывание: %.1f с", (GAZE_TICKS - t) / 20.0));
                    msg(target, "Вас пытаются запечатать!");
                    target.serverLevel().sendParticles(ParticleTypes.PORTAL, target.getX(), target.getY() + 1,
                            target.getZ(), 10, 0.4, 0.8, 0.4, 0.1);
                }
            }
        }
    }

    private static boolean isWatching(ServerPlayer user, ServerPlayer target) {
        if (!user.isAlive() || user.level() != target.level() || user.distanceTo(target) > RANGE) return false;
        Vec3 to = target.getBoundingBox().getCenter().subtract(user.getEyePosition()).normalize();
        return user.getViewVector(1.0F).dot(to) > 0.95 && user.hasLineOfSight(target);
    }

    // ---------- вспомогательное ----------
    public static CompoundTag writePos(ServerLevel level, Vec3 pos) {
        CompoundTag t = new CompoundTag();
        t.putString("dim", level.dimension().location().toString());
        t.putDouble("x", pos.x);
        t.putDouble("y", pos.y);
        t.putDouble("z", pos.z);
        return t;
    }

    public static ServerLevel readLevel(MinecraftServer server, CompoundTag t) {
        ServerLevel l = server.getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(t.getString("dim"))));
        return l != null ? l : server.overworld();
    }

    public static Vec3 readPos(CompoundTag t) {
        return new Vec3(t.getDouble("x"), t.getDouble("y"), t.getDouble("z"));
    }

    private static void effects(ServerLevel level, Vec3 pos, SoundEvent sound) {
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.x, pos.y + 1, pos.z, 80, 0.5, 1, 0.5, 0.2);
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private static void title(ServerPlayer p, String text) {
        p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(text)));
    }
}
