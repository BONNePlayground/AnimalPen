//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.mixin;


import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import lv.id.bonne.animalpen.util.MimicInWaterEntity;
import net.minecraft.world.entity.Entity;


/**
 * Allows displayed entities to be rendered as if they are in water.
 */
@Mixin(Entity.class)
public abstract class EntityInWaterMixin implements MimicInWaterEntity
{
    @Unique
    private boolean animalPen$forcedInWater;


    @Override
    public void animalPen$setInWater(boolean value)
    {
        this.animalPen$forcedInWater = value;
    }


    @Inject(method = "isInWater", at = @At("HEAD"), cancellable = true)
    private void animalPen$isInWater(CallbackInfoReturnable<Boolean> cir)
    {
        if (this.animalPen$forcedInWater)
        {
            cir.setReturnValue(true);
        }
    }
}
