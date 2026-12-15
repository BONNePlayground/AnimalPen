//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.api;


import java.util.function.Supplier;

import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.WoodType;


/**
 * Registers animal pens, aquariums and aviaries from other mods. All blocks are registered in the namespace of
 * the mod that owns the addon:
 * <ul>
 *     <li>{@code <modid>:animal_pen_<wood>}</li>
 *     <li>{@code <modid>:aquarium_<name>}</li>
 *     <li>{@code <modid>:aviary_<name>}</li>
 * </ul>
 * A namespace in the name is dropped: wood type {@code othermod:redwood} gives {@code <modid>:animal_pen_redwood}.
 * A block whose id is already taken is skipped.
 * <p>
 * The properties supplier must return a new {@link BlockBehaviour.Properties} instance on every call, and the
 * properties must include {@code noOcclusion()}. Built-in blocks use strength {@code 1.0}; aquariums and aviaries
 * copy {@code Blocks.LOOM} properties, e.g.
 * {@code () -> BlockBehaviour.Properties.ofFullCopy(Blocks.LOOM).strength(1.0f).sound(BlockSoundSets.GLASS).noOcclusion()}.
 * Do not call {@code setId(...)}: Animal Pen sets the block id itself.
 */
public interface AnimalPenRegistrar
{
    /**
     * Registers an animal pen for the given wood type.
     *
     * @param woodType Wood type of the pen.
     * @param properties Supplier of the block properties.
     */
    void registerPen(WoodType woodType, Supplier<BlockBehaviour.Properties> properties);


    /**
     * Registers an aquarium.
     *
     * @param name Name of the aquarium, used in its block id.
     * @param properties Supplier of the block properties.
     */
    void registerAquarium(String name, Supplier<BlockBehaviour.Properties> properties);


    /**
     * Registers an aviary.
     *
     * @param name Name of the aviary, used in its block id.
     * @param properties Supplier of the block properties.
     */
    void registerAviary(String name, Supplier<BlockBehaviour.Properties> properties);
}
