//
// Created by BONNe
// Copyright - 2025
//


package lv.id.bonne.animalpen.blocks.renderer;


import org.jetbrains.annotations.NotNull;
import java.util.Optional;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.blocks.entities.AnimalPenTileEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import lv.id.bonne.animalpen.registries.AnimalPenMobAnimationsRegistry;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;


public class AnimalPenRenderer extends AbstractAnimalPenRenderer<AnimalPenTileEntity>
{
    public AnimalPenRenderer(BlockEntityRendererProvider.Context context)
    {
        super(context);
    }


    @Override
    protected float getAnimalVerticalOffset()
    {
        return 4f / 16f;
    }


    @Override
    protected float getAnimalSize()
    {
        return AnimalPen.config().getAnimalPenMobSize();
    }


    @Override
    protected boolean shouldGrowAnimals()
    {
        return AnimalPen.config().isGrowAnimalPenMob();
    }


    @Override
    protected double getTextStartHeight()
    {
        return 1.5;
    }


    @Override
    public boolean shouldRenderOffScreen()
    {
        return AnimalPen.config().isGrowAnimalPenMob();
    }


    @Override
    public boolean shouldRender(AnimalPenTileEntity blockEntity, Vec3 vec3)
    {
        return !blockEntity.getInventory().isEmpty() &&
            (AnimalPen.config().isGrowAnimalPenMob() || super.shouldRender(blockEntity, vec3));
    }


    @Override
    protected void configureAnimalPose(Mob animal, AnimalPenTileEntity tileEntity)
    {
        if (animal.tickCount == tileEntity.getTickCounter())
        {
            return;
        }

        super.configureAnimalPose(animal, tileEntity);

        Optional.ofNullable(AnimalPenMobAnimationsRegistry.ANIMAL_PEN_ANIMATIONS.get(animal.getType())).
            ifPresent(animator -> animator.animate(animal));
    }


    @Override
    protected float getMobVerticalOffset(@NotNull Mob animal)
    {
        return AnimalPenMobAnimationsRegistry.ANIMAL_PEN_OFFSETS.getOrDefault(animal.getType(), 0.0f);
    }
}