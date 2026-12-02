package com.example.jjkseal.client;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;

public final class ClientHooks {
    public static void openClassScreen() {
        Minecraft.getInstance().setScreen(new ClassScreen());
    }

    public static void hud(com.example.jjkseal.Network.Hud m) { ClientHud.set(m); }

    public static void pose(java.util.UUID player, int ability) { ClientPose.set(player, ability); }

    /** Открывает меню прокачки или обновляет уже открытое. */
    public static void menuData(CompoundTag data, boolean open) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof ProgressScreen screen) screen.update(data);
        else if (open && mc.screen == null) mc.setScreen(new ProgressScreen(data));
    }
}
