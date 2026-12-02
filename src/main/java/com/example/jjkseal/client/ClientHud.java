package com.example.jjkseal.client;

import com.example.jjkseal.Network;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** Панель на экране: проклятая энергия, выбранная способность, перезарядка, ранг и опыт. */
public final class ClientHud {
    private static int ce, maxCe, cdLeft, cdTotal, level, xp, xpNeed, cost;
    private static String name = "";
    private static long last;

    public static void set(Network.Hud m) {
        ce = m.ce();
        maxCe = Math.max(1, m.maxCe());
        cdLeft = m.cdLeft();
        cdTotal = Math.max(1, m.cdTotal());
        name = m.name();
        level = m.level();
        xp = m.xp();
        xpNeed = Math.max(1, m.xpNeed());
        cost = m.cost();
        last = System.currentTimeMillis();
    }

    private static String rank(int l) {
        if (l < 5) return "4 ранг";
        if (l < 10) return "3 ранг";
        if (l < 20) return "2 ранг";
        if (l < 30) return "1 ранг";
        return "Особый ранг";
    }

    public static void render(ForgeGui gui, GuiGraphics g, float partialTick, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || System.currentTimeMillis() - last > 4000) return;
        Font font = mc.font;
        int x = 8, y = h - 66, width = 140;
        g.fill(x, y, x + width, y + 58, 0xAA0B0713);
        g.renderOutline(x, y, width, 58, 0xFF6B4BC8);

        // способность и перезарядка
        g.drawString(font, name, x + 5, y + 5, 0xFFFFFF, true);
        g.drawString(font, "-" + cost, x + width - 5 - font.width("-" + cost), y + 5, 0x7FD6FF, true);
        int bar = width - 10;
        g.fill(x + 5, y + 17, x + 5 + bar, y + 21, 0xFF2A2536);
        if (cdLeft > 0) {
            g.fill(x + 5, y + 17, x + 5 + bar * (cdTotal - cdLeft) / cdTotal, y + 21, 0xFF8A8A99);
            String s = String.format("%.1f", cdLeft / 20.0);
            g.drawString(font, s, x + width - 5 - font.width(s), y + 22, 0xFFB0B0C0, true);
        } else {
            g.fill(x + 5, y + 17, x + 5 + bar, y + 21, ce >= cost ? 0xFF58E07A : 0xFFD04848);
        }

        // проклятая энергия
        g.drawString(font, "ПЭ " + ce + "/" + maxCe, x + 5, y + 24, 0xB9A4FF, true);
        g.fill(x + 5, y + 34, x + 5 + bar, y + 41, 0xFF1C1830);
        g.fill(x + 5, y + 34, x + 5 + bar * ce / maxCe, y + 41, 0xFF3DB8FF);
        g.fill(x + 5, y + 34, x + 5 + bar * ce / maxCe, y + 36, 0xFF8FE0FF);
        g.renderOutline(x + 4, y + 33, bar + 2, 9, 0xFF4A3F7A);

        // ранг и опыт
        g.drawString(font, rank(level) + "  ур. " + level, x + 5, y + 44, 0xFFD54F, true);
        g.fill(x + 5, y + 54, x + 5 + bar, y + 56, 0xFF2A2536);
        g.fill(x + 5, y + 54, x + 5 + bar * xp / xpNeed, y + 56, 0xFFB45CFF);
    }
}
