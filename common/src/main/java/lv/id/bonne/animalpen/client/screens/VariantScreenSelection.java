package lv.id.bonne.animalpen.client.screens;


import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Matrix4f;
import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import org.apache.commons.lang3.tuple.Pair;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;

import dev.architectury.networking.NetworkManager;
import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.blocks.entities.AnimalPenTileEntity;
import lv.id.bonne.animalpen.blocks.entities.AquariumTileEntity;
import lv.id.bonne.animalpen.client.screens.widget.DecorationButton;
import lv.id.bonne.animalpen.client.screens.widget.EntityButton;
import lv.id.bonne.animalpen.client.screens.widget.PageButton;
import lv.id.bonne.animalpen.mixin.accessors.EntityAccessor;
import lv.id.bonne.animalpen.network.packets.ChangeDecorationData;
import lv.id.bonne.animalpen.network.packets.RemoveDisplayAnimalData;
import lv.id.bonne.animalpen.network.packets.RequestVariantData;
import lv.id.bonne.animalpen.network.packets.UpdateDisplayAnimalData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;


/**
 * This menu allows to change which entity variant is on display for player.
 */
public class VariantScreenSelection extends Screen
{
    public VariantScreenSelection(BlockPos position)
    {
        super(TITLE);
        this.position = position;

        this.imageWidth = 176;
        this.imageHeight = 136;

        this.cooldownWidth = 149;
        this.decorationWidth = 149;
    }


    @Override
    protected void init()
    {
        super.init();
        this.clearWidgets();

        if (this.isCooldownOpened)
        {
            this.leftPos = (this.width - this.imageWidth + this.cooldownWidth) / 2;
        }
        else if (this.isDecorationOpened)
        {
            this.leftPos = (this.width - this.imageWidth - this.decorationWidth) / 2;
        }
        else
        {
            this.leftPos = (this.width - this.imageWidth) / 2;
        }

        this.topPos = (this.height - this.imageHeight) / 2;
        this.buttons.clear();

        this.bodyTopPos = this.topPos + 18;

        // collect variants

        if (this.minecraft == null || this.minecraft.level == null)
        {
            return;
        }

        BlockEntity blockEntity = this.minecraft.level.getBlockEntity(this.position);

        if (!(blockEntity instanceof AbstractAnimalPenBlockEntity animalPenEntity))
        {
            return;
        }

        this.blockEntityInterface = animalPenEntity;

        if (!this.hasRequestedData)
        {
            this.cachedVariants = new ListTag();
            NetworkManager.sendToServer(RequestVariantData.ID,
                RequestVariantData.encode(this.position));
            this.hasRequestedData = true;
        }

        this.rebuildDynamicWidgets(this.leftPos + 24);

        // Delete variant button
        this.deleteButton = this.addWidget(new Button(this.leftPos + 157,
            this.topPos + 111,
            11,
            14,
            TextComponent.EMPTY,
            this::handleDeleteButton));

        this.deleteButton.active = this.blockEntityInterface.getOwner().
            map(uuid -> uuid.equals(this.minecraft.player.getUUID())).
            orElse(true);

        // Apply variant button
        this.applyButton = this.addWidget(new Button(this.leftPos + 73,
            this.topPos + 111,
            14,
            14,
            TextComponent.EMPTY,
            this::handleApplyButton));

        this.applyButton.active = false;

        this.sliderBarPos = this.leftPos + 89;

        // Apply variant button
        this.configureButton = this.addWidget(new Button(this.leftPos + 160,
            this.topPos + 5,
            10,
            10,
            TextComponent.EMPTY,
            this::handleConfigureButton));

        // Create display entity.

        CompoundTag defaultAnimal = new CompoundTag();
        this.blockEntityInterface.getStoredAnimal().ifPresent(entity -> entity.save(defaultAnimal));

        EntityType.create(defaultAnimal, this.minecraft.level).
            map(entity -> (LivingEntity) entity).
            ifPresent(entity ->
            {
                this.displayEntity = entity;

                float width = this.displayEntity.getBbWidth();
                float height = this.displayEntity.getBbHeight();

                float entitySize = Math.max(1F, Math.max(width, height));

                this.entityScale = 60F / entitySize * 0.8F;
                this.entityOffset = Math.max(height, entitySize) * 0.5F;
            });

        // Create cooldown menu renderer
        this.cooldownButton = this.addWidget(new Button(this.leftPos - 12,
            this.topPos + (this.imageHeight - 18) / 2,
            11,
            18,
            new TextComponent(""),
            this::handleCooldownButton));

        // Create cooldown menu renderer
        this.decorationButton = this.addWidget(new Button(this.leftPos + this.imageWidth + 1,
            this.topPos + (this.imageHeight - 18) / 2,
            11,
            18,
            new TextComponent(""),
            this::handleDecorationButton));

        this.decorationButtons.clear();

        if (!this.isDecorationOpened)
        {
            return;
        }

        // Create decoration navigation buttons below the rendered model
        int panelX = this.leftPos + this.imageWidth + 12 + 8 + 5;
        int panelY = this.topPos + this.imageHeight - 50;

        // Free space for buttons inside decoration panel.
        int availableWidth = this.decorationWidth - 2 * 8 - 2 * 5;

        List<BlockState> decorations = this.blockEntityInterface.getDecorations();

        int perPage = (availableWidth + 5) / 30;
        int firstIndex = 0;

        int panelLeft = this.leftPos + this.imageWidth + 12;

        if (decorations.size() > perPage)
        {
            // Add paging for decorations
            int previousX = panelLeft + 8 + 1 + 2;
            int nextX = panelLeft + 139 - 2 - 10;

            int rowSpace = nextX - (previousX + 10);
            perPage = (rowSpace + 5) / 30;

            int pageCount = (decorations.size() + perPage - 1) / perPage;
            this.decorationPage = Math.max(0, Math.min(this.decorationPage, pageCount - 1));
            firstIndex = this.decorationPage * perPage;

            Button previousButton = this.addWidget(new PageButton(previousX,
                panelY,
                10,
                25,
                false,
                b ->
                {
                    this.decorationPage--;
                    this.init();
                }));
            previousButton.active = this.decorationPage > 0;
            this.decorationButtons.add(previousButton);

            Button nextButton = this.addWidget(new PageButton(nextX,
                panelY,
                10,
                25,
                true,
                b ->
                {
                    this.decorationPage++;
                    this.init();
                }));
            nextButton.active = this.decorationPage < pageCount - 1;
            this.decorationButtons.add(nextButton);

            panelX = previousX + 10 + (rowSpace - (perPage * 30 - 5)) / 2;
        }
        else
        {
            // Center decorations.
            int innerWidth = 139 - (8 + 1);
            panelX = panelLeft + 8 + 1 + (innerWidth - (decorations.size() * 30 - 5)) / 2;
        }

        int lastIndex = Math.min(firstIndex + perPage, decorations.size());

        for (int index = firstIndex; index < lastIndex; index++)
        {
            final int decorationIndex = index;

            this.decorationButtons.add(this.addWidget(new DecorationButton(panelX + 30 * (index - firstIndex),
                panelY,
                25,
                25,
                decorations.get(decorationIndex),
                b ->
                {
                    NetworkManager.sendToServer(ChangeDecorationData.ID,
                        ChangeDecorationData.encode(this.position, decorationIndex));
                })));
        }
    }


    /**
     * This method rebuilds animal variant selection buttons.
     * @param buttonPos The left side of buttons.
     */
    private void rebuildDynamicWidgets(int buttonPos)
    {
        for (int i = 0; i < this.cachedVariants.size(); i++)
        {
            int y = this.bodyTopPos + (i * BUTTON_HEIGHT);
            final int index = i;

            CompoundTag entityTag = this.cachedVariants.getCompound(i);

            this.buttons.add(this.addWidget(new EntityButton(
                buttonPos,
                y,
                BUTTON_HEIGHT,
                BUTTON_HEIGHT,
                entityTag,
                button -> handleVariantButton(button, index)
            )));
        }
    }


    /**
     * This returns position of block that relates to current screen.
     *
     * @return block position.
     */
    public BlockPos getPosition()
    {
        return this.position;
    }


    /**
     * This method processes variant data packet from server. It updates screen only if player has opened
     * selection screen for given position.
     *
     * @param player The player who received packet.
     * @param position The position of animal pen.
     * @param variants The list of variants.
     */
    public static void handleUpdate(Player player, BlockPos position, @Nullable ListTag variants)
    {
        if (player != Minecraft.getInstance().player)
        {
            return;
        }

        if (!(Minecraft.getInstance().screen instanceof VariantScreenSelection screenSelection))
        {
            // only if player has opened selection screen
            return;
        }

        if (!screenSelection.getPosition().equals(position))
        {
            // Only if it is the same screen
            return;
        }

        // Trigger update on screen
        screenSelection.update(variants);
    }


    /**
     * This inits that update will be triggered after 5 ticks.
     */
    public void update(@Nullable ListTag serverVariants)
    {
        if (serverVariants != null)
        {
            this.cachedVariants = serverVariants;
            this.needsUpdate = 1;
        }
        else
        {
            this.needsUpdate = 5;
        }
    }


    @Override
    public void tick()
    {
        super.tick();

        if (this.displayEntity != null)
        {
            this.displayEntity.tickCount++;
        }

        if (!(this.minecraft.level.getBlockEntity(this.position) instanceof AbstractAnimalPenBlockEntity) ||
            this.blockEntityInterface.getStoredAnimal().isEmpty())
        {
            // close screen
            this.minecraft.setScreen(null);
            return;
        }

        if (this.needsUpdate > 0 && --this.needsUpdate == 0)
        {
            this.init();
        }
    }


    @Override
    public boolean isPauseScreen()
    {
        return false;
    }


// ---------------------------------------------------------------------
// Section: Renderer
// ---------------------------------------------------------------------


    @Override
    public void render(@NotNull PoseStack poseStack, int mouseX, int mouseY, float partialTicks)
    {
        this.renderBackground(poseStack);
        this.updateButtonPositions();

        super.render(poseStack, mouseX, mouseY, partialTicks);

        // Render title of the menu.
        this.font.draw(poseStack,
            this.title,
            this.leftPos + 88 - this.font.width(this.title) / 2f,
            this.topPos + 3 + 7 - this.font.lineHeight / 2f,
            4210752);

        this.renderVariantButtons(poseStack, mouseX, mouseY, partialTicks);
        this.renderOtherButtons(poseStack, mouseX, mouseY);
        this.renderScrollBar(poseStack, mouseX, mouseY);
        this.renderTextBar(poseStack, mouseX, mouseY, partialTicks);
        this.renderEntity(poseStack, mouseX, mouseY, partialTicks);
        this.renderCooldown(poseStack, mouseX, mouseY, partialTicks);
        this.renderDecoration(poseStack, mouseX, mouseY, partialTicks);

        this.renderTooltips(poseStack, mouseX, mouseY, partialTicks);
    }


    /**
     * Renders the main background image.
     *
     * @param poseStack The pose stack
     */
    @Override
    public void renderBackground(PoseStack poseStack)
    {
        super.renderBackground(poseStack);

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShaderTexture(0, TEXTURE);
        int offsetX = this.leftPos;
        int offsetY = this.topPos;
        this.blit(poseStack, offsetX, offsetY, 0, 0, this.imageWidth, this.imageHeight);
    }


    /**
     * This method renders all variant selection buttons.
     *
     * @param poseStack The pose stack
     * @param mouseX Cursor X location
     * @param mouseY Cursor Y location
     * @param partialTicks Partial Ticks
     */
    private void renderVariantButtons(@NotNull PoseStack poseStack, int mouseX, int mouseY, float partialTicks)
    {
        // Enable scissor test to restrict rendering area
        this.enableScissor(10, this.bodyTopPos, this.width - 10, this.bodyTopPos + this.buttonAreaHeight);

        // Render only visible buttons

        for (int i = 0; i < this.buttons.size(); i++)
        {
            Button button = this.buttons.get(i);
            button.render(poseStack, mouseX, mouseY, partialTicks);

            // If this is the selected button, render a green border around it
            if (i == this.selectedButton)
            {
                this.renderButtonBorder(poseStack, button, 0x8000FF00);
            }
        }

        this.disableScissor();
    }


    /**
     * Renders a colored border around a button
     */
    private void renderButtonBorder(PoseStack poseStack, Button button, int color)
    {
        int width = button.getWidth();
        int height = button.getHeight();

        // Draw top line
        fill(poseStack, button.x, button.y, button.x + width, button.y + 1, color);
        fill(poseStack, button.x, button.y + height - 1, button.x + width, button.y + height, color);
        fill(poseStack, button.x, button.y, button.x + 1, button.y + height, color);
        fill(poseStack, button.x + width - 1, button.y, button.x + width, button.y + height, color);
    }


    /**
     * This method renders icons in spot where delete and apply button should be.
     *
     * @param poseStack The pose stack.
     * @param mouseX Cursor X location
     * @param mouseY Cursor Y location
     */
    private void renderOtherButtons(@NotNull PoseStack poseStack, int mouseX, int mouseY)
    {
        RenderSystem.setShaderTexture(0, TEXTURE);

        if (this.blockEntityInterface.getOwner().
            map(uuid -> uuid.equals(this.minecraft.player.getUUID())).
            orElse(true))
        {
            // Render icon instead of delete button.
            this.blit(poseStack,
                this.deleteButton.x + 1,
                this.deleteButton.y + 1,
                176 + (this.selectedButton != -1 ? 0 : 9),
                39,
                9,
                12);

            // Render icon instead of apply button.
            this.blit(poseStack,
                this.applyButton.x + 1,
                this.applyButton.y + 1,
                176 + (this.selectedButton != -1 ? 0 : 12),
                51,
                12,
                12);
        }

        // Render configure icon.
        this.blit(poseStack,
            this.configureButton.x,
            this.configureButton.y,
            176,
            63,
            10,
            10);
    }


    /**
     * This method renders the scrollbar thumb in proper position.
     *
     * @param poseStack The pose stack.
     * @param mouseX Cursor X location
     * @param mouseY Cursor Y location
     */
    private void renderScrollBar(@NotNull PoseStack poseStack, int mouseX, int mouseY)
    {
        RenderSystem.setShaderTexture(0, TEXTURE);

        int scrollThumbHeight = 15;
        int scrollPosition;

        if (this.needsScrollBars())
        {
            // Calculate scrollbar thumb position, accounting for the thumb's height
            // This ensures that when fully scrolled, the bottom of the thumb aligns with bottom of track
            scrollPosition = this.bodyTopPos +
                (int) ((this.buttonAreaHeight - scrollThumbHeight) * this.currentVariantScroll);
        }
        else
        {
            // Move scrollbar thumb to the top.
            scrollPosition = this.bodyTopPos;
        }

        this.blit(poseStack,
            this.leftPos + 9,
            scrollPosition,
            176 + (this.needsScrollBars() ? 0 : 12),
            0,
            12,
            scrollThumbHeight);
    }


    /**
     * This method renders the entity size bar in proper position.
     *
     * @param poseStack The pose stack
     * @param mouseX Cursor X location
     * @param mouseY Cursor Y location
     * @param partialTicks Partial Ticks
     */
    private void renderTextBar(@NotNull PoseStack poseStack, int mouseX, int mouseY, float partialTicks)
    {
        Component text = new TranslatableComponent(FIXED_TEXT,
            this.blockEntityInterface.getAnimalCount());

        poseStack.pushPose();

        float textWidth = this.font.width(text);
        float scale = Math.min(1f, this.sliderAreaWidth / textWidth);

        poseStack.translate(this.sliderBarPos,
            this.topPos + 112 + 7 - this.font.lineHeight * scale / 2f,
            0);
        poseStack.scale(scale, scale, 1.0f);

        this.font.draw(poseStack, text, scale < 1 ? 0 : (this.sliderAreaWidth - textWidth) / 2, 0, 0xFFFFFF);

        poseStack.popPose();
    }


    /**
     * This method renders the entity in proper position.
     *
     * @param poseStack The pose stack.
     */
    private void renderEntity(@NotNull PoseStack poseStack, int mouseX, int mouseY, float partialTicks)
    {
        if (this.displayEntity == null) return;

        float centerX = this.leftPos + 121.0F;
        float centerY = this.bodyTopPos + 46.0F;

        float renderY = centerY;

        if (this.displayEntity instanceof WaterAnimal animal)
        {
            animal.setPose(Pose.SWIMMING);
            animal.setSwimming(true);
            ((EntityAccessor) animal).setWasTouchingWater(true);
            renderY -= 10.0F;
        }

        int scale = (int) this.entityScale;
        int baseY = (int) (renderY + (this.entityOffset * this.entityScale));

        float lookX = (centerX - mouseX) * 4.4F;
        float lookY = ((baseY - (this.displayEntity.getBbHeight() * scale) / 2.0F) - mouseY) * 4.4F;

        this.enableScissor(
            this.leftPos + 73, this.bodyTopPos,
            this.leftPos + 73 + 96, this.bodyTopPos + 92
        );

        InventoryScreen.renderEntityInInventory((int) centerX, baseY, scale, lookX, lookY, this.displayEntity);

        this.disableScissor();
    }


    /**
     * This method renders the cooldown menu and button.
     *
     * @param poseStack The pose stack
     * @param mouseX Cursor X location
     * @param mouseY Cursor Y location
     * @param partialTicks Partial Ticks
     */
    private void renderCooldown(@NotNull PoseStack poseStack, int mouseX, int mouseY, float partialTicks)
    {
        RenderSystem.setShaderTexture(0, COOLDOWN_TEXTURE);

        this.blit(poseStack,
            this.leftPos - 12,
            this.topPos + (this.imageHeight - 18) / 2,
            149 + (this.isCooldownOpened ? 0 : 11),
            (this.cooldownButton.isMouseOver(mouseX, mouseY) ? 18 : 1),
            11,
            18);

        if (this.isCooldownOpened)
        {
            this.blit(poseStack,
                this.leftPos - 12 - this.cooldownWidth,
                this.topPos,
                0,
                1,
                this.cooldownWidth,
                this.imageHeight + 1);

            List<Pair<ItemStack[], Component>> textList = this.blockEntityInterface.getCooldownLines(false);

            if (!textList.isEmpty())
            {
                int leftOffset = this.leftPos - this.cooldownWidth;
                int top = this.topPos + this.font.lineHeight;

                int rightBorder = this.leftPos - 12 - this.cooldownWidth + 139;

                for (Pair<ItemStack[], Component> line : textList)
                {
                    top += this.renderTextLine(poseStack, line, leftOffset, rightBorder, top, mouseX, mouseY);
                }
            }
        }
    }


    private void renderDecoration(@NotNull PoseStack poseStack, int mouseX, int mouseY, float partialTicks)
    {
        RenderSystem.setShaderTexture(0, COOLDOWN_TEXTURE);

        this.blit(poseStack,
            this.leftPos + this.imageWidth + 1,
            this.topPos + (this.imageHeight - 18) / 2,
            149 + (this.isDecorationOpened ? 11 : 0),
            (this.decorationButton.isMouseOver(mouseX, mouseY) ? 18 : 1),
            11,
            18);

        if (this.isDecorationOpened)
        {
            this.blit(poseStack,
                this.leftPos + this.imageWidth + 12,
                this.topPos,
                0,
                1,
                this.decorationWidth,
                this.imageHeight + 1);

            int panelX = this.leftPos + this.imageWidth + 12 + 8;
            int panelY = this.topPos + 8;

            int maxWidth = this.decorationWidth - 2 * 8;
            int maxHeight = this.imageHeight - 3 * 8 - 20;
            BlockState blockState = this.blockEntityInterface.getDecorationBlockState();

            if (!blockState.isAir()) {
                int centerX = panelX + maxWidth / 2;
                int centerY = panelY + maxHeight / 2;
                float scale = Math.min(maxWidth, maxHeight) * 0.45F;

                RenderSystem.enableDepthTest();
                RenderSystem.disableCull();

                poseStack.pushPose();

                poseStack.translate(centerX, centerY, 100.0F);
                poseStack.scale(scale, -scale, scale);

                poseStack.mulPose(Vector3f.YP.rotationDegrees(this.blockRotationY));
                poseStack.translate(-0.5F, -0.5F, -0.5F);

                Quaternion lightRotation = Vector3f.XP.rotationDegrees(30.0F);
                lightRotation.mul(Vector3f.YP.rotationDegrees(this.blockRotationY));
                Matrix4f lightMatrix = new Matrix4f(lightRotation);
                Lighting.setupLevel(lightMatrix);

                BlockRenderDispatcher blockRenderer = this.minecraft.getBlockRenderer();
                MultiBufferSource.BufferSource bufferSource = this.minecraft.renderBuffers().bufferSource();

                blockRenderer.renderSingleBlock(
                    blockState,
                    poseStack,
                    bufferSource,
                    LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY
                );


                bufferSource.endBatch();
                poseStack.popPose();

                Lighting.setupForFlatItems();
                RenderSystem.enableCull();
                RenderSystem.disableDepthTest();
            }

            this.decorationButtons.forEach(b -> b.render(poseStack, mouseX, mouseY, partialTicks));
        }
    }


    /**
     * This method renders text component and inserts icons in their correct spots. Text is wrapped
     * into multiple rows if it does not fit till right border.
     *
     * @param poseStack The pose stack.
     * @param componentPair The pair that contains icons and text
     * @param leftOffset Offset from left side.
     * @param rightBorder The right side after which text is wrapped.
     * @param y The offset from top side.
     * @param mouseX The mouse X location.
     * @param mouseY The mouse Y location.
     * @return The height of rendered text line.
     */
    private int renderTextLine(@NotNull PoseStack poseStack,
        Pair<ItemStack[], Component> componentPair,
        int leftOffset,
        int rightBorder,
        int y,
        int mouseX,
        int mouseY)
    {
        Component text = componentPair.getRight();
        ItemStack first = componentPair.getLeft().length > 0 ? componentPair.getLeft()[0] : null;
        ItemStack second = componentPair.getLeft().length > 1 ? componentPair.getLeft()[1] : null;

        // Layout parts first, as row height depends on if row contains an icon.
        List<LinePart> parts = new ArrayList<>();
        List<Boolean> rowHasIcon = new ArrayList<>();
        rowHasIcon.add(false);

        int whiteSpace = this.font.width(" ");
        boolean isFirst = true;
        int x = leftOffset;
        int row = 0;

        for (Component part : text.toFlatList(Style.EMPTY))
        {
            String content = part.getString();

            if (content.equals("\uE000") || content.equals("\uE001"))
            {
                ItemStack icon = content.equals("\uE000") ? first : second;

                if (icon == null || icon.isEmpty())
                {
                    continue;
                }

                if (!isFirst)
                {
                    x -= whiteSpace;
                }

                if (x + 16 > rightBorder && x > leftOffset)
                {
                    // Icon does not fit. Move to next row.
                    row++;
                    rowHasIcon.add(false);
                    x = leftOffset;
                }

                parts.add(new LinePart(icon, null, x, row));
                rowHasIcon.set(row, true);
                x += 16 - whiteSpace;
            }
            else
            {
                // Find legacy color code to carry it for next line
                String activeCodes = "";

                // Split text into words, keeping spaces, so it could be wrapped.
                for (String word : content.split("(?<= )"))
                {
                    Component wordComponent = new TextComponent(activeCodes + word).setStyle(part.getStyle());
                    int wordWidth = this.font.width(wordComponent);
                    activeCodes = this.updateFormattingCodes(activeCodes, word);

                    if (x + this.font.width(word.stripTrailing()) > rightBorder && x > leftOffset)
                    {
                        row++;
                        rowHasIcon.add(false);
                        x = leftOffset;
                    }

                    parts.add(new LinePart(null, wordComponent, x, row));
                    x += wordWidth;
                }
            }

            isFirst = false;
        }

        // Calculate row positions. Rows with icons are taller.
        int[] rowY = new int[rowHasIcon.size()];
        int height = 0;

        for (int i = 0; i < rowHasIcon.size(); i++)
        {
            rowY[i] = y + height;
            height += rowHasIcon.get(i) ? 16 : this.font.lineHeight + 1;
        }

        // Track positions of rendered items for tooltip detection
        List<Pair<ItemStack, Rect2i>> itemPositions = new ArrayList<>();

        for (LinePart part : parts)
        {
            int partY = rowY[part.row()];

            if (part.icon() != null)
            {
                this.itemRenderer.renderGuiItem(part.icon(), part.x(), partY);
                itemPositions.add(Pair.of(part.icon(), new Rect2i(part.x(), partY, 16, 16)));
            }
            else
            {
                float textY = rowHasIcon.get(part.row()) ? partY + this.font.lineHeight / 2f + 2 : partY + 1;
                this.font.draw(poseStack, part.text(), part.x(), textY, 0xFFFFFF);
            }
        }

        // Handle tooltips for all item positions
        for (Pair<ItemStack, Rect2i> itemPos : itemPositions)
        {
            Rect2i rect = itemPos.getRight();

            if (mouseX >= rect.getX() &&
                mouseX <= rect.getX() + rect.getWidth() &&
                mouseY >= rect.getY() &&
                mouseY <= rect.getY() + rect.getHeight())
            {
                this.renderTooltip(poseStack, itemPos.getLeft(), mouseX, mouseY);
                break;
            }
        }

        return height;
    }


    /**
     * This method returns formatting codes that are active after given text.
     *
     * @param activeCodes The formatting codes active before text.
     * @param text The text that may contain formatting codes.
     * @return The formatting codes active after text.
     */
    private String updateFormattingCodes(String activeCodes, String text)
    {
        for (int i = 0; i < text.length() - 1; i++)
        {
            if (text.charAt(i) == ChatFormatting.PREFIX_CODE)
            {
                ChatFormatting formatting = ChatFormatting.getByCode(text.charAt(i + 1));

                if (formatting == ChatFormatting.RESET)
                {
                    activeCodes = "";
                }
                else if (formatting != null && formatting.isColor())
                {
                    activeCodes = formatting.toString();
                }
                else if (formatting != null)
                {
                    activeCodes += formatting.toString();
                }

                i++;
            }
        }

        return activeCodes;
    }


    private void renderTooltips(@NotNull PoseStack poseStack, int mouseX, int mouseY, float partialTicks)
    {
        // Render tooltips
        if (this.applyButton.isMouseOver(mouseX, mouseY))
        {
            this.renderTooltip(poseStack, APPLY, mouseX, mouseY);
        }

        if (this.deleteButton.isMouseOver(mouseX, mouseY))
        {
            this.renderTooltip(poseStack, this.selectedButton != -1 ? DELETE : SELECT_TO_DELETE, mouseX, mouseY);
        }

        if (this.cooldownButton.isMouseOver(mouseX, mouseY))
        {
            this.renderTooltip(poseStack, this.isCooldownOpened ? COOLDOWN_CLOSE : COOLDOWN_OPEN, mouseX, mouseY);
        }

        if (this.decorationButton.isMouseOver(mouseX, mouseY))
        {
            this.renderTooltip(poseStack, this.isDecorationOpened ? DECORATION_CLOSE : DECORATION_OPEN, mouseX, mouseY);
        }

        if (this.configureButton.isMouseOver(mouseX, mouseY))
        {
            this.renderTooltip(poseStack, CONFIGURE, mouseX, mouseY);
        }

        if (!this.isDecorationOpened)
        {
            return;
        }
    }


    /**
     * Enable rendering area limitation.
     *
     * @param x1 The top corner X
     * @param y1 The top corner Y
     * @param x2 The bottom corner X
     * @param y2 The bottom corner y
     */
    private void enableScissor(int x1, int y1, int x2, int y2)
    {
        double scale = this.minecraft.getWindow().getGuiScale();

        RenderSystem.enableScissor(
            (int) (x1 * scale),
            (int) (this.minecraft.getWindow().getHeight() - y2 * scale),
            (int) ((x2 - x1) * scale),
            (int) ((y2 - y1) * scale));
    }


    /**
     * Disable rendering area limitation.
     */
    private void disableScissor()
    {
        RenderSystem.disableScissor();
    }


// ---------------------------------------------------------------------
// Section: Actions
// ---------------------------------------------------------------------


    /**
     * This method indicates if scroll bar is necessary to be enabled or not.
     *
     * @return {@code true} if scroll bar is needed, {@code false} otherwise.
     */
    private boolean needsScrollBars()
    {
        // button height and 106 would be better but this works.
        return this.buttons.size() > 2;
    }


    /**
     * This method handles the deletion of the pose from the list.
     *
     * @param button The deletion button.
     */
    private void handleDeleteButton(Button button)
    {
        if (this.selectedButton == -1)
        {
            return;
        }

        NetworkManager.sendToServer(RemoveDisplayAnimalData.ID,
            RemoveDisplayAnimalData.encode(this.position, this.selectedButton));

        // Update data
        this.selectedButton = -1;
        this.applyButton.active = false;

        // Reinit the gui
        this.init();
    }


    /**
     * This method handles the applying of the pose to the animal pen.
     *
     * @param button The apply button.
     */
    private void handleApplyButton(Button button)
    {
        if (this.selectedButton < 0 || this.selectedButton >= this.cachedVariants.size())
        {
            return;
        }

        // Send message to server
        NetworkManager.sendToServer(UpdateDisplayAnimalData.ID,
            UpdateDisplayAnimalData.encode(this.position, this.selectedButton));
        this.displayEntity.load(this.cachedVariants.getCompound(this.selectedButton));

        this.selectedButton = -1;
    }


    /**
     * This method handles entity pose selection from the menu.
     *
     * @param button The button of pose.
     * @param index The index of pose.
     */
    private void handleVariantButton(Button button, int index)
    {
        if (button.y + button.getHeight() < this.bodyTopPos ||
            button.y > this.bodyTopPos + this.buttonAreaHeight)
        {
            return;
        }

        if (this.selectedButton == index)
        {
            this.selectedButton = -1;
            this.applyButton.active = false;
        }
        else
        {
            this.selectedButton = index;
            this.applyButton.active = !this.buttons.isEmpty() &&
                this.blockEntityInterface.getOwner().
                    map(uuid -> uuid.equals(this.minecraft.player.getUUID())).
                    orElse(true);
        }

        if (this.selectedButton >= this.cachedVariants.size())
        {
            // Variants were changed by server, and screen is not re-initialized yet.
            return;
        }

        CompoundTag tag;

        if (this.selectedButton != -1)
        {
            tag = (CompoundTag) this.cachedVariants.get(index);
        }
        else
        {
            tag = new CompoundTag();
            this.blockEntityInterface.getStoredAnimal().ifPresent(entity -> entity.save(tag));
        }

        this.displayEntity.load(tag);
        this.currentXOnEntity = 0;
    }


    /**
     * This method handles the configure button that opens new menu.
     *
     * @param button The configure button.
     */
    private void handleConfigureButton(Button button)
    {
        this.minecraft.setScreen(new VariantsConfigScreen(this));
    }


    private void handleCooldownButton(Button button)
    {
        this.isCooldownOpened = !this.isCooldownOpened;
        this.isDecorationOpened = false;
        this.init();
    }


    private void handleDecorationButton(Button button)
    {
        this.isDecorationOpened = !this.isDecorationOpened;
        this.isCooldownOpened = false;
        this.init();
    }


// ---------------------------------------------------------------------
// Section: Mouse actions
// ---------------------------------------------------------------------


    /**
     * Indicate if player clicks on scroll bar
     *
     * @param mouseX cursor x location
     * @param mouseY cursor y location
     * @return {@code true} if scrollbar is clicked, {@code false} otherwise.
     */
    private boolean scrollBarClicked(double mouseX, double mouseY)
    {
        int scrollLeft = this.leftPos + 9;
        int scrollRight = scrollLeft + 12;
        int scrollBottom = this.bodyTopPos + this.buttonAreaHeight;

        return mouseX >= (double) scrollLeft &&
            mouseY >= (double) this.bodyTopPos &&
            mouseX < (double) scrollRight &&
            mouseY < (double) scrollBottom;
    }


    /**
     * Indicate if player clicks on entity area
     *
     * @param mouseX cursor x location
     * @param mouseY cursor y location
     * @return {@code true} if entity area is clicked, {@code false} otherwise.
     */
    private boolean entityAreaClicked(double mouseX, double mouseY)
    {
        int left = this.leftPos + 73;
        int top = this.bodyTopPos;
        int right = left + 96;
        int bottom = top + 92;

        return mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom;
    }


    public boolean mouseClicked(double mouseX, double mouseY, int button)
    {
        if (this.scrollBarClicked(mouseX, mouseY))
        {
            this.isScrollingVariants = true;
            this.mouseDragged(mouseX, mouseY, button, 0, 0);
            return true;
        }
        else if (this.entityAreaClicked(mouseX, mouseY))
        {
            this.currentXOnEntity = (int) mouseX;
            this.isSelectingEntity = true;
            return true;
        }
        else
        {
            return super.mouseClicked(mouseX, mouseY, button);
        }
    }


    public boolean mouseReleased(double mouseX, double mouseY, int button)
    {
        this.isSelectingEntity = false;
        this.isScrollingVariants = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }


    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount)
    {
        if (!this.needsScrollBars())
        {
            return false;
        }
        else
        {
            // Adjust scroll with a consistent step size
            this.currentVariantScroll = (float) ((double) this.currentVariantScroll - amount / 10.0);
            this.currentVariantScroll = Mth.clamp(this.currentVariantScroll, 0.0F, 1.0F);
            this.updateButtonPositions();
            return true;
        }
    }


    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY)
    {
        if (this.isScrollingVariants && this.needsScrollBars())
        {
            int scrollBottom = this.bodyTopPos + this.buttonAreaHeight;

            // Calculate normalized scroll position (0.0 to 1.0)
            this.currentVariantScroll = ((float) mouseY - (float) this.bodyTopPos) /
                ((float) (scrollBottom - this.bodyTopPos));
            this.currentVariantScroll = Mth.clamp(this.currentVariantScroll, 0.0F, 1.0F);
            this.updateButtonPositions();
            return true;
        }
        else if (this.isSelectingEntity)
        {
            int deltaX = (int) mouseX - this.currentXOnEntity;
            this.entityRotation -= deltaX;

            // Keep rotation in 0-360 range
            while (this.entityRotation < 0)
            {
                this.entityRotation += 360;
            }
            while (this.entityRotation >= 360)
            {
                this.entityRotation -= 360;
            }

            this.currentXOnEntity = (int) mouseX;
            return true;
        }
        else if (this.isDecorationOpened)
        {
            int panelX = this.leftPos + this.imageWidth + 12 + 8;
            int panelY = this.topPos + 8;
            int maxWidth = this.decorationWidth - 2 * 8;
            int maxHeight = this.imageHeight - 3 * 8 - 20;

            if (mouseX >= panelX && mouseX <= panelX + maxWidth &&
                mouseY >= panelY && mouseY <= panelY + maxHeight) {

                // Rotate around horizontal axis only
                this.blockRotationY += (float) dragX * 1.5F;
                return true;
            }
            else
            {
                return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
            }
        }
        else
        {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
    }


    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers)
    {
        if ((keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_DOWN) &&
            this.buttons.size() > 1)
        {
            int button;

            if (keyCode == GLFW.GLFW_KEY_DOWN)
            {
                button = Math.min(this.selectedButton + 1, this.buttons.size() - 1);
            }
            else
            {
                button = Math.max(this.selectedButton - 1, 0);
            }

            if (button != this.selectedButton)
            {
                this.ensureButtonVisible(button);
                this.handleVariantButton(this.buttons.get(button), button);
            }

            return true;
        }
        else if (keyCode == GLFW.GLFW_KEY_ENTER)
        {
            if (this.selectedButton >= 0 &&
                this.selectedButton < this.buttons.size() &&
                this.applyButton.isActive())
            {
                this.handleApplyButton(null);
                return true;
            }
        }
        else if (keyCode == GLFW.GLFW_KEY_DELETE)
        {
            if (this.selectedButton >= 0 && this.selectedButton < this.buttons.size())
            {
                this.handleDeleteButton(null);
                return true;
            }
        }

        // Handle other key presses with the parent implementation
        return super.keyPressed(keyCode, scanCode, modifiers);
    }


    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers)
    {
        return super.keyReleased(keyCode, scanCode, modifiers);
    }


    /**
     * This method updates Y position for all buttons.
     */
    private void updateButtonPositions()
    {
        int buttonHeight = 46;

        // Calculate total content height
        int totalButtonsHeight = this.buttons.size() * buttonHeight;

        // Calculate maximum possible scroll offset
        int maxScrollPixels = Math.max(0, totalButtonsHeight - this.buttonAreaHeight);

        // Convert normalized scroll (0.0-1.0) to pixel offset
        int scrollOffset = (int) (maxScrollPixels * this.currentVariantScroll);

        // Update button positions based on scroll offset
        for (int i = 0; i < this.buttons.size(); i++)
        {
            Button button = this.buttons.get(i);
            button.y = this.bodyTopPos + (i * buttonHeight) - scrollOffset;
        }
    }


    /**
     * This method ensures that selected button is on the screen.
     */
    private void ensureButtonVisible(int buttonIndex)
    {
        if (buttonIndex < 0 || buttonIndex >= this.buttons.size())
        {
            return;
        }

        Button targetButton = this.buttons.get(buttonIndex);
        int buttonTop = targetButton.y;
        int buttonBottom = buttonTop + targetButton.getHeight();
        float areaDifference = this.buttons.size() * targetButton.getHeight() - this.buttonAreaHeight;

        if (buttonTop < this.bodyTopPos)
        {
            float newScrollPos = (this.bodyTopPos - buttonTop) / areaDifference;
            this.currentVariantScroll = Mth.clamp(this.currentVariantScroll - newScrollPos, 0.0f, 1.0f);
            this.updateButtonPositions();
        }
        else if (buttonBottom > this.bodyTopPos + this.buttonAreaHeight)
        {
            float newScrollPos = (buttonBottom - this.bodyTopPos - buttonAreaHeight) / areaDifference;
            this.currentVariantScroll = Mth.clamp(this.currentVariantScroll + newScrollPos, 0.0f, 1.0f);
            this.updateButtonPositions();
        }
    }


    /**
     * Single part of text line, that is either an icon or text.
     *
     * @param icon The icon to render.
     * @param text The text to render.
     * @param x The X position.
     * @param row The wrapped row index.
     */
    private record LinePart(@Nullable ItemStack icon, @Nullable Component text, int x, int row)
    {
    }


// ---------------------------------------------------------------------
// Section: Variables
// ---------------------------------------------------------------------

    /**
     * The position of tile entity.
     */
    private final BlockPos position;

    /**
     * The texture image width.
     */
    private final int imageWidth;

    /**
     * The cooldown image width.
     */
    private final int cooldownWidth;

    /**
     * The decoration image width.
     */
    private final int decorationWidth;

    /**
     * The texture image height.
     */
    private final int imageHeight;

    /**
     * The list of variant buttons for menu.
     */
    private final List<Button> buttons = new ArrayList<>();

    /**
     * The height of variant selection button area
     */
    private final int buttonAreaHeight = 106;

    /**
     * The width of slider area for size
     */
    private final int sliderAreaWidth = 64;

    /**
     * This variable stores current animal pen.
     */
    protected AbstractAnimalPenBlockEntity blockEntityInterface;

    /**
     * The left position of the menu.
     */
    private int leftPos;

    /**
     * The top position of menu.
     */
    private int topPos;

    /**
     * The position of main body message from top.
     */
    private int bodyTopPos;

    /**
     * The position of size slider
     */
    private int sliderBarPos;

    /**
     * This float stores current scroll value.
     */
    private float currentVariantScroll;

    /**
     * This boolean indicates if player is scrolling through variants
     */
    private boolean isScrollingVariants;

    /**
     * This boolean indicates if player opened cooldown view.
     */
    private boolean isCooldownOpened;

    /**
     * This boolean indicates if player opened decoration view.
     */
    private boolean isDecorationOpened;

    /**
     * List of decoration buttons
     */
    private final List<Button> decorationButtons = new ArrayList<>();

    /**
     * The current page of decoration buttons, if they do not fit in one row.
     */
    private int decorationPage;

    /**
     * The selected button index.
     */
    private int selectedButton = -1;

    /**
     * Button that allows to delete variant.
     */
    private Button deleteButton;

    /**
     * Button that indicates that player wants to apply selected variant.
     */
    private Button applyButton;

    /**
     * Button that allows to configure current pen.
     */
    private Button configureButton;

    /**
     * Button that indicates that player wants to open cooldown menu.
     */
    private Button cooldownButton;

    /**
     * Button that indicates that player wants to open decoration menu.
     */
    private Button decorationButton;

    /**
     * The entity that is rendered in menu.
     */
    private LivingEntity displayEntity;

    /**
     * The scale of the entity.
     */
    private float entityScale;

    /**
     * The offset of entity.
     */
    private float entityOffset;

    /**
     * The rotation of entity
     */
    private float entityRotation = -45f;

    /**
     * The rotation of block entity
     */
    private float blockRotationY = 225.0F;

    /**
     * This variable stores X location of mouse when it was clicked on entity panel.
     */
    private int currentXOnEntity;

    /**
     * This boolean indicates if player is selecting entity
     */
    private boolean isSelectingEntity;

    /**
     * The local cache of variants.
     */
    private ListTag cachedVariants = new ListTag();

    /**
     * Indicates if data is requested from server.
     */
    private boolean hasRequestedData = false;

    /**
     * This boolean indicates if player screen requires update.
     */
    private int needsUpdate;

    /**
     * The animal selection button height
     */
    private final static int BUTTON_HEIGHT = 46;

    /**
     * The title of menu
     */
    private static final Component TITLE =
        new TranslatableComponent("gui.animal_pen.variant_selection_screen");

    /**
     * The APPLY of button tooltip
     */
    private static final Component APPLY =
        new TranslatableComponent("gui.animal_pen.variant_selection_screen.apply_tooltip");

    /**
     * The DELETE of button tooltip
     */
    private static final Component DELETE =
        new TranslatableComponent("gui.animal_pen.variant_selection_screen.delete_tooltip");

    /**
     * The DELETE of button tooltip
     */
    private static final Component SELECT_TO_DELETE =
        new TranslatableComponent("gui.animal_pen.variant_selection_screen.select_to_delete_tooltip");

    /**
     * The COOLDOWN of button tooltip
     */
    private static final Component COOLDOWN_OPEN =
        new TranslatableComponent("gui.animal_pen.variant_selection_screen.cooldown_open_tooltip");

    /**
     * The COOLDOWN of button tooltip
     */
    private static final Component COOLDOWN_CLOSE =
        new TranslatableComponent("gui.animal_pen.variant_selection_screen.cooldown_close_tooltip");

    /**
     * The DECORATION of button tooltip
     */
    private static final Component DECORATION_OPEN =
        new TranslatableComponent("gui.animal_pen.variant_selection_screen.decoration_open_tooltip");

    /**
     * The DECORATION of button tooltip
     */
    private static final Component DECORATION_CLOSE =
        new TranslatableComponent("gui.animal_pen.variant_selection_screen.decoration_close_tooltip");

    /**
     * The configure button tooltip
     */
    private static final Component CONFIGURE =
        new TranslatableComponent("gui.animal_pen.variant_selection_screen.configure_tooltip");

    /**
     * The fixed size text location
     */
    private static final String FIXED_TEXT = "gui.animal_pen.variant_selection_screen.fixed_size";

    /**
     * The texture of menu
     */
    private static final ResourceLocation TEXTURE =
        AnimalPen.resourceOf("textures/gui/animal_selection.png");

    /**
     * The texture of cooldown
     */
    private static final ResourceLocation COOLDOWN_TEXTURE =
        AnimalPen.resourceOf("textures/gui/cooldown_area.png");
}

