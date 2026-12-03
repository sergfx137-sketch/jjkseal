package com.example.jjkseal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.PacketDistributor;

import java.util.UUID;

/** Уровень, опыт, очки прокачки, характеристики и ранги способностей. */
public final class Progress {
    private static final int ABILITY_COST = 2;
    private static final UUID STRENGTH_ID = UUID.fromString("5c0f6a52-1d1b-4c4b-9a55-0b6f3a1e0001");
    private static final UUID HEALTH_ID = UUID.fromString("5c0f6a52-1d1b-4c4b-9a55-0b6f3a1e0002");
    private static final UUID SPEED_ID = UUID.fromString("5c0f6a52-1d1b-4c4b-9a55-0b6f3a1e0003");

    public static int level(Player p) { return Math.max(1, Mana.data(p).getInt("jjk_level")); }
    public static int xp(Player p) { return Mana.data(p).getInt("jjk_xp"); }
    public static int xpNeeded(int level) { return 10 + level * 5; }
    public static int points(Player p) { return Mana.data(p).getInt("jjk_points"); }
    public static int stat(Player p, Stat s) { return Mana.data(p).getInt("jjk_stat_" + s.name()); }
    public static int rank(Player p, Ability a) { return Math.max(1, Mana.data(p).getInt("jjk_rank_" + a.name())); }

    /** Выбранная способность текущего класса (по умолчанию первая); null, если книгу не использовали. */
    public static Ability selected(Player p) {
        JJKClass type;
        try {
            type = JJKClass.valueOf(Mana.playerClass(p));
        } catch (IllegalArgumentException e) {
            return null;
        }
        for (Ability a : Ability.of(type)) {
            if (a.name().equals(Mana.data(p).getString("jjk_ability")) && level(p) >= a.requiredLevel) return a;
        }
        return Ability.of(type).get(0);
    }

    /** Команда «/123 123»: максимум всего. */
    public static void maxAll(ServerPlayer p) {
        CompoundTag d = Mana.data(p);
        d.putInt("jjk_level", 1000);
        d.putInt("jjk_xp", 0);
        d.putInt("jjk_points", 100000);
        for (Stat s : Stat.values()) d.putInt("jjk_stat_" + s.name(), Stat.MAX);
        for (Ability a : Ability.values()) d.putInt("jjk_rank_" + a.name(), Ability.MAX_RANK);
        d.putFloat("jjk_ce", maxCe(p));
        apply(p);
        p.setHealth(p.getMaxHealth());
        sync(p);
    }

    // ---------- проклятая энергия ----------
    public static int maxCe(Player p) { return 100 + 8 * level(p); }

    public static float ce(Player p) {
        CompoundTag d = Mana.data(p);
        return d.contains("jjk_ce") ? Math.min(d.getFloat("jjk_ce"), maxCe(p)) : maxCe(p);
    }

    public static boolean hasCe(Player p, float cost) { return ce(p) >= cost; }

    public static void spendCe(Player p, float cost) { Mana.data(p).putFloat("jjk_ce", Math.max(0, ce(p) - cost)); }

    public static void regenCe(Player p, float amount) {
        Mana.data(p).putFloat("jjk_ce", Math.min(maxCe(p), ce(p) + amount));
    }

    /** Награда за враждебного моба: +1 очко прокачки и опыт. */
    public static void rewardKill(ServerPlayer p, float mobMaxHealth) {
        CompoundTag data = Mana.data(p);
        data.putInt("jjk_points", points(p) + 1);
        addXp(p, Math.max(1, Math.min(100, (int) (mobMaxHealth / 4))));
    }

    public static void addXp(ServerPlayer p, int amount) {
        int level = level(p);
        int xp = xp(p) + amount;
        while (xp >= xpNeeded(level) && level < 1000) {
            xp -= xpNeeded(level);
            level++;
            Mana.data(p).putInt("jjk_points", points(p) + 2);
            p.sendSystemMessage(Component.literal("Новый уровень: " + level + " (+2 очка прокачки)"));
            for (Ability a : Ability.values()) {
                if (a.requiredLevel == level && a.owner.name().equals(Mana.playerClass(p))) {
                    p.sendSystemMessage(Component.literal("Открыта способность: " + a.title));
                }
            }
        }
        Mana.data(p).putInt("jjk_level", level);
        Mana.data(p).putInt("jjk_xp", xp);
    }

    /** Команда админа: установить уровень (очки выдаются отдельно). */
    public static void setLevel(ServerPlayer p, int level) {
        Mana.data(p).putInt("jjk_level", Math.max(1, Math.min(1000, level)));
        Mana.data(p).putInt("jjk_xp", 0);
        sync(p);
    }

    /** Команда админа: добавить очки прокачки. */
    public static void givePoints(ServerPlayer p, int amount) {
        Mana.data(p).putInt("jjk_points", Math.min(1000000, points(p) + amount));
        sync(p);
    }

    /** Обновляет меню, если оно открыто у игрока. */
    private static void sync(ServerPlayer p) {
        Network.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Network.MenuData(snapshot(p), false));
    }

    public static void upgradeStat(ServerPlayer p, Stat s) {
        if (points(p) < 1 || stat(p, s) >= Stat.MAX) return;
        Mana.data(p).putInt("jjk_points", points(p) - 1);
        Mana.data(p).putInt("jjk_stat_" + s.name(), stat(p, s) + 1);
        apply(p);
    }

    public static void upgradeAbility(ServerPlayer p, Ability a) {
        if (!a.owner.name().equals(Mana.playerClass(p)) || level(p) < a.requiredLevel) return;
        if (points(p) < ABILITY_COST || rank(p, a) >= Ability.MAX_RANK) return;
        Mana.data(p).putInt("jjk_points", points(p) - ABILITY_COST);
        Mana.data(p).putInt("jjk_rank_" + a.name(), rank(p, a) + 1);
    }

    public static void select(ServerPlayer p, Ability a) {
        if (!a.owner.name().equals(Mana.playerClass(p)) || level(p) < a.requiredLevel) return;
        Mana.data(p).putString("jjk_ability", a.name());
    }

    /** Накладывает характеристики на игрока. */
    public static void apply(ServerPlayer p) {
        modifier(p.getAttribute(Attributes.ATTACK_DAMAGE), STRENGTH_ID, stat(p, Stat.STRENGTH),
                AttributeModifier.Operation.ADDITION);
        modifier(p.getAttribute(Attributes.MAX_HEALTH), HEALTH_ID, stat(p, Stat.HEALTH) * 2.0,
                AttributeModifier.Operation.ADDITION);
        modifier(p.getAttribute(Attributes.MOVEMENT_SPEED), SPEED_ID, stat(p, Stat.SPEED) * 0.02,
                AttributeModifier.Operation.MULTIPLY_TOTAL);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    private static void modifier(AttributeInstance attr, UUID id, double value, AttributeModifier.Operation op) {
        if (attr == null) return;
        attr.removeModifier(id);
        if (value > 0) attr.addPermanentModifier(new AttributeModifier(id, "jjkseal stat", value, op));
    }

    /** Данные для меню на клиенте. */
    public static CompoundTag snapshot(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        t.putString("class", Mana.playerClass(p));
        Ability selected = selected(p);
        t.putString("selected", selected == null ? "" : selected.name());
        t.putInt("level", level(p));
        t.putInt("xp", xp(p));
        t.putInt("points", points(p));
        t.putInt("mana", Mana.level(p));
        t.putBoolean("awake", Awakenings.unlocked(p));
        t.putBoolean("ready", Awakenings.ready(p));
        for (Stat s : Stat.values()) t.putInt("stat_" + s.name(), stat(p, s));
        for (Ability a : Ability.values()) t.putInt("rank_" + a.name(), rank(p, a));
        return t;
    }
}
