//
// Created by BONNe
// Copyright - 2025
//


package lv.id.bonne.animalpen.client;


import java.util.function.BiConsumer;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.blocks.renderer.AnimalPenRenderer;
import lv.id.bonne.animalpen.blocks.renderer.AquariumRenderer;
import lv.id.bonne.animalpen.blocks.renderer.AviaryRenderer;
import lv.id.bonne.animalpen.registries.AnimalPenMobAnimationsRegistry;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;


public class AnimalPenClient
{
    public static void init()
    {
        // Register custom animations for each entity.
        AnimalPenMobAnimationsRegistry.init();
    }


    /**
     * Registers block entity renderers. Keys must match the block entity type ids.
     * @param register Platform specific registration into the block entity renderer registry.
     */
    public static void registerBlockEntityRenderers(BiConsumer<Identifier, BlockEntityRendererProvider<?, ?>> register)
    {
        register(register, "animal_pen_tile_entity", AnimalPenRenderer::new);
        register(register, "aquarium_tile_entity", AquariumRenderer::new);
        register(register, "aviary_tile_entity", AviaryRenderer::new);
    }


    private static <T extends BlockEntity, S extends BlockEntityRenderState> void register(
        BiConsumer<Identifier, BlockEntityRendererProvider<?, ?>> register,
        String id,
        BlockEntityRendererProvider<T, S> provider)
    {
        register.accept(AnimalPen.resourceOf(id), provider);
    }
}
