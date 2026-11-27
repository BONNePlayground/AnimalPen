//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.client.screens.widget;


import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;


/**
 * Small page switching button that is styled the same way as DecorationButton.
 */
public class PageButton extends Button
{
    public PageButton(int x, int y, int width, int height, boolean next, OnPress onPress)
    {
        super(x, y, width, height, Component.empty(), onPress, DEFAULT_NARRATION);
        this.next = next;
    }


    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks)
    {
        if (!this.visible) return;

        int backgroundColor;
        int arrowColor;

        if (!this.active)
        {
            backgroundColor = 0xFF1A1A1A;
            arrowColor = 0xFF555555;
        }
        else if (this.isHoveredOrFocused())
        {
            backgroundColor = 0xFF444444;
            arrowColor = 0xFFFFFFA0;
        }
        else
        {
            backgroundColor = 0xFF222222;
            arrowColor = 0xFFE0E0E0;
        }

        int borderColor = 0xFF8B8B8B;
        graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, borderColor);
        graphics.fill(this.getX() + 1, this.getY() + 1, this.getX() + this.width - 1, this.getY() + this.height - 1, backgroundColor);

        Font font = Minecraft.getInstance().font;
        String arrow = this.next ? ">" : "<";

        graphics.text(font,
            arrow,
            this.getX() + (this.width - font.width(arrow) + 1) / 2,
            this.getY() + (this.height - font.lineHeight + 2) / 2,
            arrowColor,
            false);
    }


    private final boolean next;
}
