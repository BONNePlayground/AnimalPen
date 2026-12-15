//
// Created by BONNe
// Copyright - 2025
//

package lv.id.bonne.animalpen.blocks.renderer;


import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.apache.commons.lang3.tuple.Pair;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.blocks.AnimalPenBlock;
import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.blocks.renderer.state.AnimalPenRenderState;
import lv.id.bonne.animalpen.util.AnimalPenVariantHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;


public abstract class AbstractAnimalPenRenderer<T extends AbstractAnimalPenBlockEntity>
    implements BlockEntityRenderer<T, AnimalPenRenderState>
{
    protected AbstractAnimalPenRenderer(BlockEntityRendererProvider.Context context)
    {
        this.entityRenderer = context.entityRenderer();
        this.itemModelResolver = context.itemModelResolver();
        this.font = context.font();
        this.minecraft = Minecraft.getInstance();
    }


    @Override
    @NotNull
    public AnimalPenRenderState createRenderState()
    {
        return new AnimalPenRenderState();
    }


    @Override
    public void extractRenderState(T blockEntity,
        AnimalPenRenderState renderState,
        float partialTick,
        Vec3 position,
        @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay)
    {
        BlockEntityRenderer.super.extractRenderState(blockEntity, renderState, partialTick, position, crumblingOverlay);
        renderState.facing = blockEntity.getBlockState().getValue(AnimalPenBlock.FACING);
        renderState.animalDisplaySize = blockEntity.getAnimalDisplaySize();
        renderState.animalCount = blockEntity.getAnimalCount();
        renderState.level = blockEntity.getLevel();

        Mob animal = blockEntity.getStoredAnimal().orElse(null);

        if (animal == null)
        {
            return;
        }

        // Cooldown lines are built only when they are displayed, as it is called each frame.
        if (this.minecraft.player != null && this.minecraft.player.isCrouching() ||
            !AnimalPen.config().isShowCooldownsOnCrouch())
        {
            renderState.cooldownLines = blockEntity.getCooldownLines(true);
            renderState.cooldownIcons = new ArrayList<>(renderState.cooldownLines.size());

            renderState.cooldownLines.forEach(line ->
                renderState.cooldownIcons.add(this.extractIcons(line.getLeft(), renderState.level)));
        }

        // Stop animations
        this.configureAnimalPose(animal, blockEntity);

        renderState.displayEntity = this.entityRenderer.extractEntity(animal, partialTick);
        renderState.mobVerticalOffset = this.getMobVerticalOffset(animal);
        renderState.displayEntity.lightCoords = renderState.lightCoords;

        if (blockEntity.getDeathTicker().isEmpty())
        {
            return;
        }

        Mob dyingAnimal = this.getDyingAnimal(animal, blockEntity.getLevel());

        if (dyingAnimal == null)
        {
            return;
        }

        // The same clone is reused for each death, as render state is extracted immediately.
        blockEntity.getDeathTicker().forEach(tick ->
        {
            dyingAnimal.deathTime = tick;

            EntityRenderState entityRenderState = this.entityRenderer.extractEntity(dyingAnimal, partialTick);
            entityRenderState.lightCoords = renderState.lightCoords;

            renderState.dyingEntity.add(entityRenderState);
        });
    }


    /**
     * This method returns cached dying animal clone for given animal. Clone is recreated only if entity type
     * changes, and its data is reloaded only if source animal changes.
     *
     * @param animal The animal that dies.
     * @param level The level where clone is created.
     * @return The dying animal clone, or null if it cannot be created.
     */
    @Nullable
    private Mob getDyingAnimal(Mob animal, Level level)
    {
        if (this.dyingAnimal == null || this.dyingAnimal.getType() != animal.getType())
        {
            Entity clone = animal.getType().create(level, new EntitySpawnRequest(EntitySpawnReason.LOAD, true));
            this.dyingAnimal = clone instanceof Mob mob ? mob : null;
            this.dyingSource = null;

            if (this.dyingAnimal != null)
            {
                // Id cannot be 0, and I do not want to assign real value from other entities.
                // Hope this does not create issues.
                this.dyingAnimal.setId(-1);
            }
        }

        if (this.dyingAnimal == null)
        {
            return null;
        }

        CompoundTag animalTag = AnimalPenVariantHelper.saveMob(animal);

        if (!animalTag.equals(this.dyingSource))
        {
            AnimalPenVariantHelper.loadMob(this.dyingAnimal, animalTag);
            this.dyingSource = animalTag;
        }

        this.dyingAnimal.setPose(Pose.DYING);

        // Freeze entity rotation
        this.dyingAnimal.yBodyRot = 0.0f;
        this.dyingAnimal.yBodyRotO = 0.0f;
        this.dyingAnimal.setYRot(0.0f);
        this.dyingAnimal.yRotO = 0.0f;
        this.dyingAnimal.yHeadRot = 0.0f;
        this.dyingAnimal.yHeadRotO = 0.0f;

        this.dyingAnimal.tickCount = animal.tickCount;

        if (animal instanceof Squid squid && this.dyingAnimal instanceof Squid dead)
        {
            dead.tentacleMovement = squid.tentacleMovement;
            dead.oldTentacleMovement = squid.oldTentacleMovement;
            dead.xBodyRot = squid.xBodyRot;
            dead.xBodyRotO = squid.xBodyRotO;
            dead.oldTentacleAngle = squid.oldTentacleAngle;
            dead.tentacleAngle = squid.tentacleAngle;
        }

        return this.dyingAnimal;
    }


    /**
     * This method resolves item models for cooldown line icons.
     *
     * @param items The icon items.
     * @param level The level for item model.
     * @return Array of two icons. Missing icons are null.
     */
    private ItemStackRenderState[] extractIcons(ItemStack[] items, Level level)
    {
        ItemStackRenderState[] icons = new ItemStackRenderState[2];

        for (int i = 0; i < icons.length && i < items.length; i++)
        {
            if (items[i] != null)
            {
                icons[i] = new ItemStackRenderState();
                this.itemModelResolver.updateForTopItem(icons[i],
                    items[i],
                    ItemDisplayContext.GROUND,
                    level,
                    null,
                    0);
            }
        }

        return icons;
    }


    @Override
    public void submit(AnimalPenRenderState renderState,
        PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector,
        CameraRenderState cameraRenderState)
    {
        if (renderState.displayEntity == null)
        {
            // Not an entity.
            return;
        }

        Direction facing = renderState.facing;

        poseStack.pushPose();

        poseStack.translate(0.5, 0, 0.5);

        // Apply rotation based on facing direction
        switch (facing)
        {
            case SOUTH -> poseStack.rotate(Axis.YP.rotationDegrees(180));
            case WEST -> poseStack.rotate(Axis.YP.rotationDegrees(90));
            case EAST -> poseStack.rotate(Axis.YP.rotationDegrees(270));
        }

        this.renderAnimal(renderState, poseStack, submitNodeCollector, cameraRenderState);
        this.renderCounter(renderState, poseStack, submitNodeCollector, cameraRenderState);

        // Lines are empty if they should not be displayed.
        this.renderTextLines(renderState, poseStack, submitNodeCollector, cameraRenderState);

        poseStack.popPose();
    }


    private void renderAnimal(AnimalPenRenderState renderState,
        PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector,
        CameraRenderState cameraRenderState)
    {
        poseStack.pushPose();

        // Get vertical offset and animal size from subclass
        poseStack.translate(0, this.getAnimalVerticalOffset() + renderState.mobVerticalOffset, 0);

        float animalSize = this.getAnimalSize();

        poseStack.scale(animalSize, animalSize, animalSize);

        if (this.shouldGrowAnimals())
        {
            float scale = 1 + animalSize *
                renderState.animalDisplaySize *
                AnimalPen.config().getGrowthMultiplier();
            poseStack.scale(scale, scale, scale);
        }

        poseStack.rotate(Axis.YP.rotationDegrees(180));

        submitNodeCollector.order(1);
        this.entityRenderer.submit(renderState.displayEntity,
            cameraRenderState,
            0.0f,
            0.0f,
            0.0f,
            poseStack,
            submitNodeCollector);

        renderState.dyingEntity.forEach(state ->
            this.entityRenderer.submit(state,
                cameraRenderState,
                0.0f,
                0.0f,
                0.0f,
                poseStack,
                submitNodeCollector));

        poseStack.popPose();
    }


    private void renderCounter(AnimalPenRenderState renderState,
        PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector,
        CameraRenderState cameraRenderState)
    {
        long count = renderState.animalCount;

        poseStack.pushPose();

        // Move to block face 7 at the end because 1/16 is a "sign" in front
        poseStack.translate(0, 2 / 16f, -0.51f);

        // Create text
        Component text = Component.translatable("display.animal_pen.count", count);
        int textWidth = this.font.width(text);

        float maxWidth = 30f;
        float scale = Math.min(1.0f, maxWidth / textWidth) * 0.015f;

        // Apply scaling
        poseStack.scale(-scale, -scale, 0F);
        poseStack.translate(-textWidth / 2D, -this.font.lineHeight / 2f, 0);

        submitNodeCollector.order(2).submitText(poseStack,
            0F,
            0F,
            text.getVisualOrderText(),
            false,
            Font.DisplayMode.NORMAL,
            renderState.lightCoords,
            -1,
            0,
            0);

        poseStack.popPose();
    }


    private void renderTextLines(AnimalPenRenderState renderState,
        PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector,
        CameraRenderState cameraRenderState)
    {
        // Get your list of components
        List<Pair<ItemStack[], Component>> textList = renderState.cooldownLines;

        if (textList.isEmpty())
        {
            return;
        }

        BlockPos blockPos = renderState.blockPos;
        Vec3 playerPos = cameraRenderState.pos;

        // Determine the player's relative position to the block
        Vec3 toPlayer = new Vec3(playerPos.x() - blockPos.getX(), 0, playerPos.z() - blockPos.getZ());
        Direction facing = renderState.facing;

        // Get the facing direction as a vector
        Vec3 facingVec = Vec3.atLowerCornerOf(facing.getUnitVec3i());

        if (toPlayer.dot(facingVec) < 0)
        {
            poseStack.rotate(Axis.YP.rotationDegrees(180));
        }

        double totalHeight = this.getTextStartHeight() + this.getTextLineSpacing() * (textList.size() - 1);
        double maxWidth = 0;

        for (Pair<ItemStack[], Component> pair : textList)
        {
            maxWidth = Math.max(maxWidth, this.calculateMaxWidth(pair));
        }

        poseStack.pushPose();
        poseStack.translate(0, totalHeight, 0);

        maxWidth = -maxWidth / 2;

        for (int i = 0; i < textList.size(); i++)
        {
            poseStack.pushPose();

            // Move to the center of the block and above it
            poseStack.translate(0.0, -0.125 * i, 0.00);
            poseStack.scale(-0.0125F, -0.0125F, 0.0125F);

            // apply offset
            poseStack.translate(maxWidth, 0, 0);
            this.renderTextLine(textList.get(i),
                renderState.cooldownIcons.get(i),
                renderState,
                poseStack,
                submitNodeCollector);

            poseStack.popPose();
        }

        poseStack.popPose();
    }


    private double calculateMaxWidth(Pair<ItemStack[], Component> pair)
    {
        Component text = pair.getRight();
        ItemStack first = pair.getLeft().length > 0 ? pair.getLeft()[0] : null;
        ItemStack second = pair.getLeft().length > 1 ? pair.getLeft()[1] : null;

        // A bit of hacky way to compact drawing, as usually lang $s is separated with spaced.
        int whiteSpace = this.font.width(" ");

        // Process each text part
        var visitor = new FormattedText.StyledContentConsumer<Unit>()
        {
            boolean isFirst = true;

            double width = 0;


            @Override
            public Optional<Unit> accept(Style style, String content)
            {
                if (content.isEmpty())
                {
                    return Optional.empty();
                }

                if (content.equals("\uE000") || content.equals("\uE001"))
                {
                    ItemStack icon = content.equals("\uE000") ? first : second;

                    // Skip rendering if icon is missing.
                    if (icon != null)
                    {
                        if (!this.isFirst)
                        {
                            // move closer to previous part to overlap white space.
                            this.width -= whiteSpace;
                        }

                        // Render the item
                        this.width += 16 - whiteSpace;
                        this.isFirst = false;
                    }
                }
                else
                {
                    // Render regular text
                    this.width += AbstractAnimalPenRenderer.this.font.width(FormattedText.of(content, style));
                    this.isFirst = false;
                }

                return Optional.empty();
            }
        };

        text.visitUnbounded(visitor, Style.EMPTY);

        return visitor.width;
    }


    private void renderTextLine(Pair<ItemStack[], Component> componentPair,
        ItemStackRenderState[] icons,
        AnimalPenRenderState renderState,
        @NotNull PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector)
    {
        Component text = componentPair.getRight();
        ItemStackRenderState first = icons[0];
        ItemStackRenderState second = icons[1];

        // A bit of hacky way to compact drawing, as usually lang $s is separated with spaced.
        int whiteSpace = this.font.width(" ");

        // Process each text part
        var visitor = new FormattedText.StyledContentConsumer<Unit>()
        {
            boolean isFirst = true;

            int leftOffset = 0;


            @Override
            public Optional<Unit> accept(Style style, String content)
            {
                if (content.isEmpty())
                {
                    return Optional.empty();
                }

                // apply offset
                poseStack.translate(this.leftOffset, 0, 0);

                if (content.equals("\uE000") || content.equals("\uE001"))
                {
                    ItemStackRenderState icon = content.equals("\uE000") ? first : second;

                    if (icon == null)
                    {
                        // Skip rendering as icon is missing.
                        this.leftOffset = this.isFirst ? 0 : -whiteSpace;
                    }
                    else
                    {
                        // Render the item
                        poseStack.pushPose();
                        // image is 20x smaller and flipped than text
                        poseStack.scale(-20f, -20f, 20f);
                        poseStack.rotate(Axis.YP.rotationDegrees(180.0F));

                        icon.submit(poseStack,
                            submitNodeCollector,
                            renderState.lightCoords,
                            OverlayTexture.NO_OVERLAY,
                            0);

                        poseStack.popPose();

                        this.leftOffset = 8 - whiteSpace;
                        this.isFirst = false;
                    }
                }
                else
                {
                    // Render regular text
                    Component part = Component.literal(content).withStyle(style);

                    poseStack.pushPose();

                    submitNodeCollector.submitText(poseStack,
                        0F,
                        -6,
                        part.getVisualOrderText(),
                        false,
                        Font.DisplayMode.NORMAL,
                        renderState.lightCoords,
                        -1,
                        0,
                        0);

                    poseStack.popPose();

                    this.leftOffset = AbstractAnimalPenRenderer.this.font.width(part);
                    this.isFirst = false;
                }

                return Optional.empty();
            }
        };

        text.visitUnbounded(visitor, Style.EMPTY);
    }


// ---------------------------------------------------------------------
// Section: Abstract methods
// ---------------------------------------------------------------------


    /**
     * The offset of animal in the renderer.
     */
    protected abstract float getAnimalVerticalOffset();


    /**
     * The vertical display offset registered for the given mob type, in blocks.
     */
    protected abstract float getMobVerticalOffset(Mob animal);


    protected abstract float getAnimalSize();


    protected abstract boolean shouldGrowAnimals();


    protected abstract double getTextStartHeight();


    /**
     * The pose configuration for animals.
     */
    protected void configureAnimalPose(Mob animal, T tileEntity)
    {
        // Freeze entity rotation
        animal.yBodyRot = 0.0f;
        animal.yBodyRotO = 0.0f;
        animal.setYRot(0.0f);
        animal.yRotO = 0.0f;
        animal.yHeadRot = 0.0f;
        animal.yHeadRotO = 0.0f;

        animal.tickCount = tileEntity.getTickCounter();
    }


    /**
     * The text line spacing value
     */
    protected double getTextLineSpacing()
    {
        return 0.125;
    }


// ---------------------------------------------------------------------
// Section: Variables
// ---------------------------------------------------------------------


    protected final Minecraft minecraft;

    protected final Font font;

    private final EntityRenderDispatcher entityRenderer;

    private final ItemModelResolver itemModelResolver;

    /**
     * Cached clone that is used to render dying animals.
     */
    @Nullable
    private Mob dyingAnimal;

    /**
     * The animal data that dying clone was loaded from.
     */
    @Nullable
    private CompoundTag dyingSource;
}
