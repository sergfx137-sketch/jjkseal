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
    public ClassScreen() { super(Component.literal("Выберите класс")); }

    @Override
    protected void init() {
        int y = height / 2 - JJKClass.values().length * 12;
        for (JJKClass type : JJKClass.values()) {
            addRenderableWidget(Button.builder(Component.literal(type.title), b -> {
                        Network.CHANNEL.sendToServer(new Network.ChooseClass(type.ordinal()));
                        onClose();
                    })
                    .bounds(width / 2 - 100, y, 200, 20)
                    .tooltip(Tooltip.create(Component.literal(String.join(", ",
                            Ability.of(type).stream().map(a -> a.title).toList()))))
                    .build());
            y += 24;
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, height / 2 - JJKClass.values().length * 12 - 20, 0xFFFFFF);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
