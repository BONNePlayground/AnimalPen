//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.api;


import java.util.function.Supplier;

import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.WoodType;


/**
 * Registers animal pens, aquariums and aviaries from other mods. All blocks are registered in the
 * {@code animal_pen} namespace:
 * <ul>
 *     <li>{@code animal_pen:animal_pen_<modid>_<wood>}</li>
 *     <li>{@code animal_pen:aquarium_<modid>_<name>}</li>
 *     <li>{@code animal_pen:aviary_<modid>_<name>}</li>
 * </ul>
 * {@code <modid>} is the id of the mod that owns the addon. A name that already contains a namespace
 * ({@code <namespace>:<name>}) uses it instead of the mod id, e.g. {@code animal_pen_<namespace>_<name>}.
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
