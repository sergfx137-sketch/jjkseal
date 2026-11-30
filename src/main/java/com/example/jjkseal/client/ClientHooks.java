package com.example.jjkseal.client;

import net.minecraft.client.Minecraft;

public final class ClientHooks {
    public static void openClassScreen() {
        Minecraft.getInstance().setScreen(new ClassScreen());
    }
}
