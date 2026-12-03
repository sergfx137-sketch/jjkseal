package com.example.jjkseal.client;

import com.example.jjkseal.JJKSeal;
import com.example.jjkseal.Network;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = JJKSeal.MODID, value = Dist.CLIENT)
public final class ClientTick {
    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        while (ClientSetup.ABILITY.consumeClick()) {
            Network.CHANNEL.sendToServer(new Network.UseAbility());
        }
        while (ClientSetup.AWAKEN.consumeClick()) {
            Network.CHANNEL.sendToServer(new Network.AwakenUse());
        }
        while (ClientSetup.REVERSE.consumeClick()) {
            Network.CHANNEL.sendToServer(new Network.ReverseTech());
        }
        while (ClientSetup.MENU.consumeClick()) {
            Network.CHANNEL.sendToServer(new Network.MenuAction(Network.OPEN_MENU, 0));
        }
    }
}
