package com.example.jjkseal;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Пробуждение: открывается, когда персонаж прокачан полностью (уровень 30+, все характеристики 20,
 * все способности класса ранга 5). Даёт форму на 90 секунд: усиления, бесплатные способности,
 * перезарядка вдвое меньше и особенность класса.
 */
public final class Awakenings {
    private static final int DURATION = 1800;
    private static final Map<UUID, Long> UNTIL = new HashMap<>();
    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();

    public static void reset() {
        UNTIL.clear();
        COOLDOWN.clear();
    }

    static JJKClass cls(Player p) {
        try {
            return JJKClass.valueOf(Mana.playerClass(p));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static String title(JJKClass c) {
        return switch (c) {
            case INFINITY -> "Возвышение";
            case SLASHES -> "Король проклятий";
            case SHADOWS -> "Десять теней: пробуждение";
            case BLACK_FLASH -> "Перерождение";
            case NANAMI -> "Особый ранг";
            case MAKI -> "Предел небесного ограничения";
            case GETO -> "Максимальный рой";
            case HAKARI -> "Вечный джекпот";
            case TOJI -> "Небесный демон";
            case YUTA -> "Любовь Рики";
            default -> "Пробуждение";
        };
    }

    public static boolean unlocked(Player p) { return Mana.data(p).getBoolean("jjk_awake"); }

    public static void forceUnlock(ServerPlayer p) { Mana.data(p).putBoolean("jjk_awake", true); }

    public static boolean ready(Player p) {
        JJKClass c = cls(p);
        if (c == null || Progress.level(p) < 30) return false;
        for (Stat s : Stat.values()) if (Progress.stat(p, s) < Stat.MAX) return false;
        for (Ability a : Ability.of(c)) if (Progress.rank(p, a) < Ability.MAX_RANK) return false;
        return true;
    }

    public static boolean active(Player p) {
        return p instanceof ServerPlayer sp && UNTIL.getOrDefault(sp.getUUID(), 0L) > sp.server.overworld().getGameTime();
    }

    public static void unlock(ServerPlayer p) {
        if (unlocked(p)) return;
        JJKClass c = cls(p);
        if (c == null || !ready(p)) {
            p.displayClientMessage(Component.literal("Нужно: ур. 30+, все характеристики 20, все способности класса ранга 5"), true);
            return;
        }
        forceUnlock(p);
        p.server.getPlayerList().broadcastSystemMessage(
                Component.literal(p.getName().getString() + " достиг пробуждения: " + title(c) + "!"), false);
        p.sendSystemMessage(Component.literal("Нажмите X, чтобы войти в форму (90 с, стоит 100 ПЭ)"));
    }

    /** Клавиша X: войти в форму или выйти из неё. */
    public static void toggle(ServerPlayer p) {
        if (!Abilities.canContinue(p)) return;
        JJKClass c = cls(p);
        if (c == null || !unlocked(p)) {
            p.displayClientMessage(Component.literal("Пробуждение ещё не открыто (меню V)"), true);
            return;
        }
        if (active(p)) {
            UNTIL.remove(p.getUUID());
            end(p);
            return;
        }
        long now = p.server.overworld().getGameTime();
        long cd = COOLDOWN.getOrDefault(p.getUUID(), 0L) - now;
        if (cd > 0) {
            p.displayClientMessage(Component.literal("Пробуждение: перезарядка " + (cd / 20 + 1) + " с"), true);
            return;
        }
        if (!Progress.hasCe(p, 100)) {
            p.displayClientMessage(Component.literal("Не хватает проклятой энергии: нужно 100"), true);
            return;
        }
        Progress.spendCe(p, 100);
        UNTIL.put(p.getUUID(), now + DURATION);
        COOLDOWN.put(p.getUUID(), now + DURATION + 6000);
        start(p, c);
    }

    private static void start(ServerPlayer p, JJKClass c) {
        ServerLevel level = p.serverLevel();
        p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("ПРОБУЖДЕНИЕ")));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(title(c))));
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 1.5F, 1.4F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.getX(), p.getY() + 1, p.getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 150, 0.6, 1.2, 0.6, 0.4);
        if (c == JJKClass.INFINITY && !p.isCreative() && !p.isSpectator()) {
            p.getAbilities().mayfly = true;
            p.onUpdateAbilities();
        }
        if (c == JJKClass.SHADOWS) {
            Mahoraga m = JJKSeal.MAHORAGA.get().create(level);
            if (m != null) {
                m.moveTo(p.getX(), p.getY(), p.getZ() + 2, p.getYRot(), 0);
                m.setOwner(p, 5, DURATION);
                level.addFreshEntity(m);
            }
        }
    }

    private static void end(ServerPlayer p) {
        if (cls(p) == JJKClass.INFINITY && !p.isCreative() && !p.isSpectator()) {
            p.getAbilities().mayfly = false;
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        }
        p.displayClientMessage(Component.literal("Форма закончилась"), true);
    }

    private static Vector3f color(JJKClass c) {
        return switch (c) {
            case INFINITY -> new Vector3f(0.4F, 0.75F, 1.0F);
            case SLASHES -> new Vector3f(0.95F, 0.15F, 0.1F);
            case SHADOWS -> new Vector3f(0.15F, 0.1F, 0.3F);
            case BLACK_FLASH -> new Vector3f(0.9F, 0.05F, 0.05F);
            case YUTA -> new Vector3f(1.0F, 0.6F, 0.8F);
            default -> new Vector3f(0.8F, 0.8F, 1.0F);
        };
    }

    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        for (UUID id : new ArrayList<>(UNTIL.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) {
                UNTIL.remove(id);
                continue;
            }
            if (UNTIL.get(id) <= now || !p.isAlive()) {
                UNTIL.remove(id);
                end(p);
                continue;
            }
            if (server.getTickCount() % 5 != 0) continue;
            JJKClass c = cls(p);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 40, 2, true, false));
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 1, true, false));
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 1, true, false));
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 40, 1, true, false));
            Progress.regenCe(p, 2);
            if (c == JJKClass.INFINITY && !p.isCreative() && !p.isSpectator() && !p.getAbilities().mayfly) {
                p.getAbilities().mayfly = true;
                p.onUpdateAbilities();
            }
            ServerLevel level = p.serverLevel();
            DustParticleOptions dust = new DustParticleOptions(color(c), 1.6F);
            double base = server.getTickCount() * 0.25;
            for (int i = 0; i < 6; i++) {
                double a = base + i * Math.PI / 3;
                level.sendParticles(dust, p.getX() + Math.cos(a) * 1.1, p.getY() + 0.2 + i * 0.3, p.getZ() + Math.sin(a) * 1.1, 1, 0, 0, 0, 0);
            }
            level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 2, 0.4, 0.8, 0.4, 0.02);
        }
    }
}
