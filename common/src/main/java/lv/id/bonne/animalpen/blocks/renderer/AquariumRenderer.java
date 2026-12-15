//
// Created by BONNe
// Copyright - 2025
//


package lv.id.bonne.animalpen.blocks.renderer;


import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.NotNull;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.api.MobDisplayAnimator;
import lv.id.bonne.animalpen.blocks.entities.AquariumTileEntity;
import lv.id.bonne.animalpen.blocks.renderer.state.AnimalPenRenderState;
import lv.id.bonne.animalpen.util.MimicInWaterEntity;
import lv.id.bonne.animalpen.registries.AnimalPenMobAnimationsRegistry;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;


public class AquariumRenderer extends AbstractAnimalPenRenderer<AquariumTileEntity>
{
    public AquariumRenderer(BlockEntityRendererProvider.Context context)
    {
        super(context);
    }


    @Override
    public void extractRenderState(AquariumTileEntity blockEntity,
        AnimalPenRenderState renderState,
        float partialTick,
        Vec3 position,
        @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay)
    {
        super.extractRenderState(blockEntity, renderState, partialTick, position, crumblingOverlay);

        // Animals in aquarium should not cast shadows.
        if (renderState.displayEntity != null)
        {
            renderState.displayEntity.shadowPieces.clear();
        }

        renderState.dyingEntity.forEach(state -> state.shadowPieces.clear());
    }


    @Override
    protected float getAnimalVerticalOffset()
    {
        return 12 / 16f;
    }


    @Override
    protected float getAnimalSize()
    {
        return AnimalPen.config().getAquariumMobSize();
    }


    @Override
    protected boolean shouldGrowAnimals()
    {
        return AnimalPen.config().isGrowAquariumMob();
    }


    @Override
    protected double getTextStartHeight()
    {
        return 1.75;
    }


    @Override
    protected void configureAnimalPose(Mob animal, AquariumTileEntity tileEntity)
    {
        animal.setPose(Pose.SWIMMING);
        animal.setSwimming(true);
        ((MimicInWaterEntity) animal).animalPen$setInWater(true);

        // Animation must advance once per tick, not once per frame.
        if (animal.tickCount == tileEntity.getTickCounter())
        {
            return;
        }

        super.configureAnimalPose(animal, tileEntity);

        // The animation speed is required for some entities to display their swimming animation.
        // Custom animator replaces the default one, so walk animation is not updated twice per tick.
        MobDisplayAnimator animator = AnimalPenMobAnimationsRegistry.AQUARIUM_ANIMATIONS.get(animal.getType());

        if (animator != null)
        {
            animator.animate(animal);
        }
        else
        {
            animal.walkAnimation.update(0.2f, 0.4f, 1f);
        }
    }


    @Override
    public boolean shouldRenderOffScreen()
    {
        return true;
    }


    @Override
    public boolean shouldRender(AquariumTileEntity blockEntity, Vec3 vec3)
    {
        return !blockEntity.getInventory().isEmpty() &&
            (AnimalPen.config().isGrowAquariumMob() || super.shouldRender(blockEntity, vec3));
    }


    @Override
    protected float getMobVerticalOffset(@NotNull Mob animal)
    {
        return AnimalPenMobAnimationsRegistry.AQUARIUM_OFFSETS.getOrDefault(animal.getType(), 0.0f);
    }
}
