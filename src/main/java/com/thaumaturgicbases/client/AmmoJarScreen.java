package com.thaumaturgicbases.client;

import com.thaumaturgicbases.ThaumaturgicBases;
import com.thaumaturgicbases.revolver.AmmoJarMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/** The ammo jar screen: the revolver, its three jars with the one in use outlined, and the chambers loaded. */
public class AmmoJarScreen extends AbstractContainerScreen<AmmoJarMenu> {
    private static final Identifier PANEL = ThaumaturgicBases.id("textures/gui/ammo_jar.png");
    private static final Identifier RECESS = ThaumaturgicBases.id("ammo_jar/recess");
    private static final Identifier SELECTED = ThaumaturgicBases.id("ammo_jar/selected");
    private static final Identifier FULL = ThaumaturgicBases.id("ammo_jar/chamber_full");
    private static final Identifier EMPTY = ThaumaturgicBases.id("ammo_jar/chamber_empty");
    private static final int TEXT = 0xFFE8D9B0;
    private static final int MAX_CHAMBERS = 10;
    private static final int DOT = 8;
    private static final float RING_X = 97.0F;
    private static final float RING_Y = 66.0F;

    public AmmoJarScreen(AmmoJarMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 192);
        titleLabelX = 8;
        titleLabelY = 7;
        inventoryLabelX = 8;
        inventoryLabelY = 97;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.blit(RenderPipelines.GUI_TEXTURED, PANEL, leftPos, topPos, 0.0F, 0.0F, imageWidth, imageHeight, imageWidth, imageHeight);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, RECESS, leftPos + 15, topPos + 28, 38, 38);
        int jar = menu.activeJar();
        if (jar >= 0) {
            var slot = menu.slots.get(jar);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, SELECTED, leftPos + slot.x - 2, topPos + slot.y - 4, 20, 24);
        }
        g.pose().pushMatrix();
        g.pose().translate(leftPos + 18, topPos + 31);
        g.pose().scale(2.0F, 2.0F);
        g.fakeItem(menu.revolver(), 0, 0);
        g.pose().popMatrix();

        int capacity = menu.capacity();
        int shots = menu.shots();
        int dots = Math.min(MAX_CHAMBERS, capacity);
        float radius = Math.max(10.0F, dots * 8.3F / Mth.TWO_PI);
        for (int i = 0; i < dots; i++) {
            float angle = Mth.TWO_PI * i / dots;
            int x = leftPos + Math.round(RING_X + radius * Mth.sin(angle) - DOT / 2.0F);
            int y = topPos + Math.round(RING_Y - radius * Mth.cos(angle) - DOT / 2.0F);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, i < shots ? FULL : EMPTY, x, y, DOT, DOT);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, titleLabelX, titleLabelY, TEXT, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);
        String shots = menu.shots() + "/" + menu.capacity();
        g.text(font, shots, 133 - font.width(shots) / 2, 62, TEXT, false);
    }
}
