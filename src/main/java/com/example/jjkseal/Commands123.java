package com.example.jjkseal;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = JJKSeal.MODID)
public final class Commands123 {
    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var d = event.getDispatcher();

        d.register(Commands.literal("123").requires(s -> s.hasPermission(2))
                // /123 — админ насильно распечатывает себя
                .executes(c -> breakOut(c, c.getSource().getPlayerOrException()))
                .then(Commands.literal("free").then(Commands.argument("player", EntityArgument.player())
                        .executes(c -> breakOut(c, EntityArgument.getPlayer(c, "player")))))
                .then(Commands.literal("npc").executes(Commands123::npc))
                .then(Commands.literal("book").then(Commands.argument("player", EntityArgument.player())
                        .executes(c -> {
                            SealManager.giveBook(EntityArgument.getPlayer(c, "player"));
                            return 1;
                        })))
                .then(Commands.literal("mana").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("level", IntegerArgumentType.integer(0, 100000))
                                .executes(c -> {
                                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                    int level = IntegerArgumentType.getInteger(c, "level");
                                    Mana.set(p, level);
                                    reply(c, "Мана " + p.getName().getString() + ": " + level);
                                    return 1;
                                }))))
                .then(Commands.literal("level").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("level", IntegerArgumentType.integer(1, 1000))
                                .executes(c -> {
                                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                    Progress.setLevel(p, IntegerArgumentType.getInteger(c, "level"));
                                    reply(c, "Уровень " + p.getName().getString() + ": " + Progress.level(p));
                                    p.sendSystemMessage(Component.literal("Ваш уровень: " + Progress.level(p)));
                                    return 1;
                                }))))
                .then(Commands.literal("points").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, 100000))
                                .executes(c -> {
                                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                    int amount = IntegerArgumentType.getInteger(c, "amount");
                                    Progress.givePoints(p, amount);
                                    reply(c, p.getName().getString() + ": +" + amount + " очков, всего " + Progress.points(p));
                                    p.sendSystemMessage(Component.literal("Вы получили очки прокачки: " + amount));
                                    return 1;
                                }))))
                .then(Commands.literal("resetcube").executes(Commands123::resetCube))
                .then(Commands.literal("123")
                        .executes(c -> everything(c, c.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> everything(c, EntityArgument.getPlayer(c, "player"))))));

        d.register(Commands.literal("mana").executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            int level = Mana.level(p);
            reply(c, "Уровень маны: " + level + ", шанс вырваться: " + Mana.escapeChance(level) + "% в минуту");
            return level;
        }));

        d.register(Commands.literal("unsealme").executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            SealData data = SealData.get(p.server);
            if (!SealManager.isSealed(p) || !data.selfSealed) {
                reply(c, "Выйти так можно, только если вы запечатали себя сами");
                return 0;
            }
            return SealManager.breakOut(p, false) ? 1 : 0;
        }));
    }

    private static int breakOut(CommandContext<CommandSourceStack> c, ServerPlayer p) throws CommandSyntaxException {
        if (SealManager.breakOut(p, false)) return 1;
        reply(c, "Этот игрок не запечатан (или уже освобождается)");
        return 0;
    }

    /** /123 123: максимальный уровень, очки, ранги, пробуждение и все предметы мода. */
    private static int everything(CommandContext<CommandSourceStack> c, ServerPlayer p) {
        Progress.maxAll(p);
        Awakenings.forceUnlock(p);
        Mana.set(p, 1000);
        int given = 0;
        for (net.minecraft.world.item.Item item : net.minecraftforge.registries.ForgeRegistries.ITEMS) {
            net.minecraft.resources.ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item);
            if (id == null || !id.getNamespace().equals(JJKSeal.MODID) || id.getPath().equals("prison_cube")) continue;
            net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(item);
            stack.setCount(Math.min(stack.getMaxStackSize(), 8));
            if (!p.getInventory().add(stack)) p.drop(stack, false);
            given++;
        }
        boolean cube = SealManager.giveCube(p);
        reply(c, p.getName().getString() + ": уровень 1000, очки 100000, все характеристики и ранги на максимуме, "
                + "пробуждение открыто, выдано предметов: " + given + (cube ? ", куб запечатывания" : ""));
        p.sendSystemMessage(Component.literal("Вы получили максимум. Выберите класс в книге, затем V и X."));
        return 1;
    }

    private static int npc(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        JJKSeal.CUBE_KEEPER.get().spawn(p.serverLevel(), p.blockPosition(), MobSpawnType.COMMAND);
        return 1;
    }

    // если куб потерялся: освободить пленника и разрешить выдать новый
    private static int resetCube(CommandContext<CommandSourceStack> c) {
        var server = c.getSource().getServer();
        SealData data = SealData.get(server);
        if (data.sealed != null) {
            var pos = data.returnPos;
            if (!SealManager.release(server, SealManager.readLevel(server, pos), SealManager.readPos(pos))) {
                data.clearSeal();
            }
        }
        data.cubeId = java.util.UUID.randomUUID();
        data.issued = false;
        data.setDirty();
        reply(c, "Старый куб уничтожен, хранитель может выдать новый");
        return 1;
    }

    private static void reply(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), false);
    }
}
