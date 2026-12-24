package com.hp.stalwartcompat;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

final class PortalScreen extends AbstractContainerScreen<Teleporter.Menu> {
    private static final ResourceLocation BACKGROUND = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/screens/teleporter_gui.png");
    PortalScreen(Teleporter.Menu menu, Inventory inventory, Component title) { super(menu, inventory, title); }
    @Override protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
    }
    @Override public void render(GuiGraphics gui, int x, int y, float tick) {
        super.render(gui, x, y, tick);
        renderTooltip(gui, x, y);
    }
    @Override protected void renderBg(GuiGraphics gui, float tick, int x, int y) {
        gui.blit(BACKGROUND, leftPos, topPos, 0F, 0F, imageWidth, imageHeight, 176, 166);
    }
}
