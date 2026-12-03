package com.example.jjkseal.client;

import com.example.jjkseal.Ability;
import com.example.jjkseal.JJKClass;
import com.example.jjkseal.Network;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class ClassScreen extends Screen {
    private static final int ROWS = 7;

    public ClassScreen() { super(Component.literal("Выберите класс")); }

    @Override
    protected void init() {
        JJKClass[] all = JJKClass.values();
        int cols = (all.length + ROWS - 1) / ROWS;
        int w = 170;
        int left = width / 2 - cols * (w + 6) / 2;
        int top = height / 2 - ROWS * 12;
        for (JJKClass type : all) {
            int col = type.ordinal() / ROWS;
            int row = type.ordinal() % ROWS;
            addRenderableWidget(Button.builder(Component.literal(type.title), b -> {
                        Network.CHANNEL.sendToServer(new Network.ChooseClass(type.ordinal()));
                        onClose();
                    })
                    .bounds(left + col * (w + 6), top + row * 24, w, 20)
                    .tooltip(Tooltip.create(Component.literal(String.join(", ",
                            Ability.of(type).stream().map(a -> a.title).toList()))))
                    .build());
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, height / 2 - ROWS * 12 - 20, 0xFFFFFF);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
