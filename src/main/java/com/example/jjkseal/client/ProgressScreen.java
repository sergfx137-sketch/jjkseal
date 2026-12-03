package com.example.jjkseal.client;

import com.example.jjkseal.Ability;
import com.example.jjkseal.JJKClass;
import com.example.jjkseal.Network;
import com.example.jjkseal.Progress;
import com.example.jjkseal.Stat;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Меню на V: вкладки «Способности» и «Характеристики». */
public class ProgressScreen extends Screen {
    private CompoundTag data;
    private boolean statsTab;
    private int page = -1; // номер просматриваемого класса

    public ProgressScreen(CompoundTag data) {
        super(Component.literal("Прокачка"));
        this.data = data;
    }

    public void update(CompoundTag newData) {
        data = newData;
        rebuildWidgets();
    }

    private int top() { return Math.max(2, height / 2 - 120); }

    @Override
    protected void init() {
        if (page < 0) {
            for (JJKClass c : JJKClass.values()) {
                if (c.name().equals(data.getString("class"))) page = c.ordinal();
            }
            page = Math.max(0, page);
        }
        int x = width / 2;
        int y = top() + 40;

        boolean awake = data.getBoolean("awake");
        Button awaken = button(awake ? "Пробуждение: открыто" : "Пробудить", width - 134, 6, 128,
                () -> send(Network.AWAKEN, 0));
        awaken.active = data.getBoolean("ready") && !awake;
        awaken.setTooltip(Tooltip.create(Component.literal("Условия: уровень 30+, все характеристики 20, все способности класса ранга 5.\n"
                + "Даёт форму на 90 с (клавиша X): сильные усиления, способности без ПЭ, перезарядка вдвое меньше.")));
        Button abilities = button("Способности", x - 105, y, 100, () -> { statsTab = false; rebuildWidgets(); });
        Button stats = button("Характеристики", x + 5, y, 100, () -> { statsTab = true; rebuildWidgets(); });
        abilities.active = statsTab;
        stats.active = !statsTab;
        y += 28;

        if (statsTab) {
            for (Stat s : Stat.values()) {
                Button plus = button("+", x + 85, y, 20, () -> send(Network.UPGRADE_STAT, s.ordinal()));
                plus.active = data.getInt("points") > 0 && data.getInt("stat_" + s.name()) < Stat.MAX;
                plus.setTooltip(Tooltip.create(Component.literal(s.description + " (1 очко)")));
                y += 24;
            }
        } else {
            int count = JJKClass.values().length;
            button("<", x - 105, y, 20, () -> { page = (page + count - 1) % count; rebuildWidgets(); });
            button(">", x + 85, y, 20, () -> { page = (page + 1) % count; rebuildWidgets(); });
            y += 36;
            JJKClass shown = JJKClass.values()[page];
            boolean mine = shown.name().equals(data.getString("class"));
            List<Ability> list = Ability.of(shown);
            for (Ability a : list) {
                boolean unlocked = data.getInt("level") >= a.requiredLevel;
                boolean selected = a.name().equals(data.getString("selected"));
                int rank = data.getInt("rank_" + a.name());
                String label = (selected ? "> " : "") + a.title
                        + (unlocked ? " [" + rank + "/" + Ability.MAX_RANK + "]" : " (ур. " + a.requiredLevel + ")");
                Component tip = Component.literal(a.description + "\nНужен уровень: " + a.requiredLevel
                        + "\nПерезарядка: " + a.cooldownTicks(Math.max(1, rank)) / 20 + " с"
                        + "\n" + a.rankPerks()
                        + (mine ? "" : "\nЭто способность другого класса"));

                Button pick = button(label, x - 105, y, 186, () -> send(Network.SELECT_ABILITY, a.ordinal()));
                pick.active = mine && unlocked && !selected;
                pick.setTooltip(Tooltip.create(tip));

                Button plus = button("+", x + 85, y, 20, () -> send(Network.UPGRADE_ABILITY, a.ordinal()));
                plus.active = mine && unlocked && rank < Ability.MAX_RANK && data.getInt("points") >= 2;
                plus.setTooltip(Tooltip.create(Component.literal("Ранг выше: +20% урона, +10% радиуса и длительности,\n-7% перезарядки, больше частиц (2 очка)")));
                y += 22;
            }
        }
    }

    private Button button(String text, int x, int y, int w, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(text), b -> action.run())
                .bounds(x, y, w, 20).build());
    }

    private void send(int action, int index) {
        Network.CHANNEL.sendToServer(new Network.MenuAction(action, index));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        int x = width / 2;
        int y = top();
        int level = data.getInt("level");
        g.drawCenteredString(font, "Уровень " + level + "  (опыт " + data.getInt("xp") + "/"
                + Progress.xpNeeded(level) + ")", x, y + 4, 0xFFFFFF);
        g.drawCenteredString(font, "Очки прокачки: " + data.getInt("points"), x, y + 16, 0xFFD54F);
        g.drawCenteredString(font, "Мана: " + data.getInt("mana"), x, y + 28, 0x80D8FF);
        if (statsTab) {
            int row = y + 74;
            for (Stat s : Stat.values()) {
                g.drawString(font, s.title + ": " + data.getInt("stat_" + s.name()) + "/" + Stat.MAX,
                        x - 105, row, 0xFFFFFF);
                row += 24;
            }
        } else {
            g.drawCenteredString(font, JJKClass.values()[page].title, x, y + 74, 0xCE93D8);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    // повторное нажатие V закрывает меню
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (ClientSetup.MENU.isActiveAndMatches(InputConstants.getKey(key, scan))) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
