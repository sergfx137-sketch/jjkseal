package com.example.jjkseal;

import com.example.jjkseal.client.ClientHooks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Network {
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(JJKSeal.MODID, "main"), () -> "6", "6"::equals, "6"::equals);

    public static final int OPEN_MENU = 0;
    public static final int UPGRADE_STAT = 1;
    public static final int UPGRADE_ABILITY = 2;
    public static final int SELECT_ABILITY = 3;
    public static final int AWAKEN = 4;

    public record ChooseClass(int index) {}
    public record UseAbility() {}
    public record MenuAction(int action, int index) {}
    public record MenuData(CompoundTag data, boolean open) {}
    public record Hud(int ce, int maxCe, int cdLeft, int cdTotal, String name, int level, int xp, int xpNeed, int cost) {}
    public record ReverseTech() {}
    public record AwakenUse() {}
    public record Pose(java.util.UUID player, int ability) {}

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
                        p.sendSystemMessage(Component.literal("Ваш класс: " + type.title
                                + ". Меню прокачки: V, применить способность: R"));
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
        CHANNEL.registerMessage(2, MenuAction.class,
                (m, buf) -> {
                    buf.writeVarInt(m.action());
                    buf.writeVarInt(m.index());
                },
                buf -> new MenuAction(buf.readVarInt(), buf.readVarInt()),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        ServerPlayer p = ctx.get().getSender();
                        if (p != null) handle(p, m);
                    });
                    ctx.get().setPacketHandled(true);
                });
        CHANNEL.registerMessage(3, MenuData.class,
                (m, buf) -> {
                    buf.writeNbt(m.data());
                    buf.writeBoolean(m.open());
                },
                buf -> new MenuData(buf.readNbt(), buf.readBoolean()),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> ClientHooks.menuData(m.data(), m.open())));
                    ctx.get().setPacketHandled(true);
                });
        CHANNEL.registerMessage(4, Pose.class,
                (m, buf) -> {
                    buf.writeUUID(m.player());
                    buf.writeVarInt(m.ability());
                },
                buf -> new Pose(buf.readUUID(), buf.readVarInt()),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> ClientHooks.pose(m.player(), m.ability())));
                    ctx.get().setPacketHandled(true);
                });
        CHANNEL.registerMessage(5, Hud.class,
                (m, buf) -> {
                    buf.writeVarInt(m.ce());
                    buf.writeVarInt(m.maxCe());
                    buf.writeVarInt(m.cdLeft());
                    buf.writeVarInt(m.cdTotal());
                    buf.writeUtf(m.name());
                    buf.writeVarInt(m.level());
                    buf.writeVarInt(m.xp());
                    buf.writeVarInt(m.xpNeed());
                    buf.writeVarInt(m.cost());
                },
                buf -> new Hud(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readUtf(),
                        buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> ClientHooks.hud(m)));
                    ctx.get().setPacketHandled(true);
                });
        CHANNEL.registerMessage(6, ReverseTech.class,
                (m, buf) -> {},
                buf -> new ReverseTech(),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        ServerPlayer p = ctx.get().getSender();
                        if (p != null) Abilities.reverse(p);
                    });
                    ctx.get().setPacketHandled(true);
                });
        CHANNEL.registerMessage(7, AwakenUse.class,
                (m, buf) -> {},
                buf -> new AwakenUse(),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        ServerPlayer p = ctx.get().getSender();
                        if (p != null) Awakenings.toggle(p);
                    });
                    ctx.get().setPacketHandled(true);
                });
    }

    private static void handle(ServerPlayer p, MenuAction m) {
        // меню доступно только после использования книги (выбора класса)
        if (Progress.selected(p) == null) {
            p.displayClientMessage(Component.literal("Сначала используйте книгу классов"), true);
            return;
        }
        if (m.action() == AWAKEN) Awakenings.unlock(p);
        int i = m.index();
        if (m.action() == UPGRADE_STAT && i >= 0 && i < Stat.values().length) {
            Progress.upgradeStat(p, Stat.values()[i]);
        } else if (i >= 0 && i < Ability.values().length) {
            if (m.action() == UPGRADE_ABILITY) Progress.upgradeAbility(p, Ability.values()[i]);
            if (m.action() == SELECT_ABILITY) Progress.select(p, Ability.values()[i]);
        }
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),
                new MenuData(Progress.snapshot(p), m.action() == OPEN_MENU));
    }
}
