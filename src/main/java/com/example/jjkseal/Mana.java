package com.example.jjkseal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Уровень маны и класс игрока. Сохраняются после смерти (тег PlayerPersisted). */
public final class Mana {
    private static CompoundTag data(Player player) {
        CompoundTag root = player.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static int level(Player player) { return data(player).getInt("jjk_mana"); }

    public static void set(ServerPlayer player, int value) {
        data(player).putInt("jjk_mana", Math.max(0, value));
        player.displayClientMessage(Component.literal("Уровень маны: " + level(player)), true);
    }

    public static void add(ServerPlayer player, int amount) { set(player, level(player) + amount); }

    public static String playerClass(Player player) { return data(player).getString("jjk_class"); }

    public static void setClass(Player player, String id) { data(player).putString("jjk_class", id); }

    /** Сколько секунд куб нельзя поднять: 50+ = 10 с, 100+ = 30 с, далее +5 с за каждые 100. */
    public static int dropSeconds(int level) {
        if (level >= 100) return 30 + (level / 100 - 1) * 5;
        return level >= 50 ? 10 : 0;
    }

    /** Шанс саморазпечатывания в процентах: больше 100 = 1%, 200 = 2%, 300 = 3% ... */
    public static int escapeChance(int level) {
        return level > 100 ? Math.min(100, level / 100) : 0;
    }
}
