//
// Created by BONNe
// Copyright - 2025
//


package lv.id.bonne.animalpen.registries;


import java.util.function.Supplier;
import java.util.stream.Stream;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.blocks.entities.AnimalPenTileEntity;
import lv.id.bonne.animalpen.blocks.entities.AquariumTileEntity;
import lv.id.bonne.animalpen.blocks.entities.AviaryTileEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;


public class AnimalPenTileEntityRegistry
{
    public static void register()
    {
        REGISTRY.register();
    }


    /**
     * The main block entity registry.
     */
    public static final DeferredRegister<BlockEntityType<?>> REGISTRY =
        DeferredRegister.create(AnimalPen.MOD_ID, Registries.BLOCK_ENTITY_TYPE);

    public static final RegistrySupplier<BlockEntityType<AnimalPenTileEntity>> ANIMAL_PEN_TILE_ENTITY =
        REGISTRY.register("animal_pen_tile_entity",
            () -> BlockEntityType.Builder.of(AnimalPenTileEntity::new,
                    AnimalPenBlockRegistry.ANIMAL_PENS.values().stream().map(Supplier::get).toArray(Block[]::new)).
                build(null));

    public static final RegistrySupplier<BlockEntityType<AquariumTileEntity>> AQUARIUM_TILE_ENTITY =
        REGISTRY.register("aquarium_tile_entity",
            () -> BlockEntityType.Builder.of(AquariumTileEntity::new,
                    AnimalPenBlockRegistry.AQUARIUMS.values().stream().map(Supplier::get).toArray(Block[]::new)).
                build(null));

    public static final RegistrySupplier<BlockEntityType<AviaryTileEntity>> AVIARY_TILE_ENTITY =
        REGISTRY.register("aviary_tile_entity",
            () -> BlockEntityType.Builder.of(AviaryTileEntity::new,
                    Stream.concat(
                        Stream.concat(AnimalPenBlockRegistry.COPPER_AVIARIES.values().stream().map(Supplier::get),
                            AnimalPenBlockRegistry.WAXED_COPPER_AVIARIES.values().stream().map(Supplier::get)),
                        AnimalPenBlockRegistry.AVIARIES.values().stream().map(Supplier::get)).
                        toArray(Block[]::new)).
                build(null));
}
