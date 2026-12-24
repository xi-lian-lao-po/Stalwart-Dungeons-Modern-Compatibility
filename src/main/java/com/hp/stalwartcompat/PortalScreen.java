package com.hp.stalwartcompat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

final class PortalScreen extends AbstractContainerScreen<Teleporter.Menu> {
    private static final Identifier BACKGROUND = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/screens/teleporter_gui.png");
    PortalScreen(Teleporter.Menu menu, Inventory inventory, Component title) { super(menu, inventory, title); }
    @Override protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
    }
    @Override public void extractBackground(GuiGraphicsExtractor gui, int x, int y, float tick) {
        super.extractBackground(gui, x, y, tick);
        gui.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0F, 0F, imageWidth, imageHeight, 176, 166);
    }
}
