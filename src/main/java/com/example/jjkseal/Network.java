package com.example.jjkseal;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Network {
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(JJKSeal.MODID, "main"), () -> "1", "1"::equals, "1"::equals);

    public record ChooseClass(int index) {}
    public record UseAbility() {}

    public static void register() {
        CHANNEL.registerMessage(0, ChooseClass.class,
                (m, buf) -> buf.writeVarInt(m.index()),
                buf -> new ChooseClass(buf.readVarInt()),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        ServerPlayer p = ctx.get().getSender();
                        // сервер проверяет, что книга действительно в руке
                        if (p == null || m.index() < 0 || m.index() >= JJKClass.values().length) return;
                        if (!p.getMainHandItem().is(JJKSeal.CLASS_BOOK.get())
                                && !p.getOffhandItem().is(JJKSeal.CLASS_BOOK.get())) return;
                        JJKClass type = JJKClass.values()[m.index()];
                        Mana.setClass(p, type.name());
                        p.sendSystemMessage(Component.literal("Ваш класс: " + type.title + ". " + type.description));
                    });
                    ctx.get().setPacketHandled(true);
                });
        CHANNEL.registerMessage(1, UseAbility.class,
                (m, buf) -> {},
                buf -> new UseAbility(),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        ServerPlayer p = ctx.get().getSender();
                        if (p != null) Abilities.use(p);
                    });
                    ctx.get().setPacketHandled(true);
                });
    }
}
