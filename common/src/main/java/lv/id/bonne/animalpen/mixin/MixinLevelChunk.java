//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.mixin;


import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import lv.id.bonne.animalpen.registries.AnimalPenTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;


/**
 * This mixin makes chunk treat all aviary blocks as the same block, so switching between them
 * keeps the block entity and does not drop its content.
 * WrapOperation is used instead of Redirect, so other mods can still change the same call.
 */
@Mixin(LevelChunk.class)
public class MixinLevelChunk
{
    @WrapOperation(method = "setBlockState",
        at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/world/level/block/Block;)Z"))
    private boolean animalPen$keepAviaryEntity(BlockState instance, Block block, Operation<Boolean> original)
    {
        return original.call(instance, block) ||
            instance.is(AnimalPenTags.AVIARIES_BLOCKS) &&
                block.builtInRegistryHolder().is(AnimalPenTags.AVIARIES_BLOCKS);
    }
}
