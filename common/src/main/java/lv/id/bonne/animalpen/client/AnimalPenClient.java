//
// Created by BONNe
// Copyright - 2025
//


package lv.id.bonne.animalpen.client;


import java.util.List;
import java.util.Objects;

import dev.architectury.event.events.common.InteractionEvent;
import dev.architectury.hooks.level.entity.PlayerHooks;
import dev.architectury.networking.NetworkManager;
import dev.architectury.registry.client.rendering.BlockEntityRendererRegistry;
import dev.architectury.registry.client.rendering.ColorHandlerRegistry;
import dev.architectury.registry.client.rendering.RenderTypeRegistry;
import dev.architectury.registry.item.ItemPropertiesRegistry;
import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.blocks.renderer.AnimalPenRenderer;
import lv.id.bonne.animalpen.blocks.renderer.AquariumRenderer;
import lv.id.bonne.animalpen.blocks.renderer.AviaryRenderer;
import lv.id.bonne.animalpen.client.screens.VariantScreenSelection;
import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import lv.id.bonne.animalpen.network.packets.AnimalInteractionSyncEndPacket;
import lv.id.bonne.animalpen.network.packets.AnimalInteractionSyncEntityPacket;
import lv.id.bonne.animalpen.network.packets.AnimalInteractionSyncStartPacket;
import lv.id.bonne.animalpen.network.packets.UpdateVariantScreenData;
import lv.id.bonne.animalpen.registries.AnimalPenInteractionRegistry;
import lv.id.bonne.animalpen.registries.AnimalPenMobAnimationsRegistry;
import lv.id.bonne.animalpen.registries.AnimalPenBlockRegistry;
import lv.id.bonne.animalpen.registries.AnimalPenDataComponentRegistry;
import lv.id.bonne.animalpen.registries.AnimalPenTileEntityRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;


public class AnimalPenClient
{
    public static void init()
    {
        BlockEntityRendererRegistry.register(AnimalPenTileEntityRegistry.ANIMAL_PEN_TILE_ENTITY.get(),
            context -> new AnimalPenRenderer());
        BlockEntityRendererRegistry.register(AnimalPenTileEntityRegistry.AQUARIUM_TILE_ENTITY.get(),
            context -> new AquariumRenderer());
        BlockEntityRendererRegistry.register(AnimalPenTileEntityRegistry.AVIARY_TILE_ENTITY.get(),
            context -> new AviaryRenderer());

        AnimalPenBlockRegistry.ANIMAL_PENS.values().forEach(pen ->
            RenderTypeRegistry.register(RenderType.cutoutMipped(), pen.get()));

        AnimalPenBlockRegistry.AQUARIUMS.values().forEach(
            aquarium -> RenderTypeRegistry.register(RenderType.translucent(),
                aquarium.get()));
        AnimalPenBlockRegistry.AVIARIES.values().forEach(
            aviary -> RenderTypeRegistry.register(RenderType.cutoutMipped(),
                aviary.get()));

        AnimalPenBlockRegistry.COPPER_AVIARIES.values().forEach(
            aviary -> RenderTypeRegistry.register(RenderType.cutoutMipped(),
                aviary.get()));
        AnimalPenBlockRegistry.WAXED_COPPER_AVIARIES.values().forEach(
            copperAviary -> RenderTypeRegistry.register(RenderType.cutoutMipped(),
                copperAviary.get()));

        ItemPropertiesRegistry.registerGeneric(AnimalPen.resourceOf("filled_cage"),
            ((itemStack, clientLevel, livingEntity, i) ->
                itemStack.has(AnimalPenDataComponentRegistry.MOB_COMPONENT.get()) ? 1.0f : 0.0f));

        AnimalPenBlockRegistry.AQUARIUMS.values().forEach(
            aquarium -> ColorHandlerRegistry.registerBlockColors(new WaterTankColor(), aquarium));

        // Implementation on block to switch screen client side only.
        InteractionEvent.RIGHT_CLICK_BLOCK.register((player, interactionHand, blockPos, direction) ->
        {
            if (Minecraft.getInstance().player != player)
            {
                // fixes local host issues.
                return InteractionResult.PASS;
            }

            if (!(player.level().getBlockEntity(blockPos) instanceof AbstractAnimalPenBlockEntity blockEntity))
            {
                return InteractionResult.PASS;
            }

            if (!player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty() || player.isCrouching())
            {
                return InteractionResult.PASS;
            }

            if (blockEntity.getStoredAnimal().isEmpty())
            {
                return InteractionResult.PASS;
            }

            if (PlayerHooks.isFake(player))
            {
                return InteractionResult.PASS;
            }

            Minecraft.getInstance().execute(() ->
                Minecraft.getInstance().setScreen(new VariantScreenSelection(blockPos)));

            return InteractionResult.SUCCESS;
        });

        NetworkManager.registerReceiver(NetworkManager.Side.S2C,
            AnimalInteractionSyncStartPacket.ID,
            AnimalInteractionSyncStartPacket.STREAM_CODEC,
            AnimalInteractionSyncStartPacket::handle);

        NetworkManager.registerReceiver(NetworkManager.Side.S2C,
            AnimalInteractionSyncEntityPacket.ID,
            AnimalInteractionSyncEntityPacket.STREAM_CODEC,
            AnimalInteractionSyncEntityPacket::handle);

        NetworkManager.registerReceiver(NetworkManager.Side.S2C,
            AnimalInteractionSyncEndPacket.ID,
            AnimalInteractionSyncEndPacket.STREAM_CODEC,
            AnimalInteractionSyncEndPacket::handle);

        NetworkManager.registerReceiver(NetworkManager.Side.S2C,
            UpdateVariantScreenData.ID,
            UpdateVariantScreenData.STREAM_CODEC,
            UpdateVariantScreenData::handle);

        // Register custom animations for each entity.
        AnimalPenMobAnimationsRegistry.init();
    }


    /**
     * Clears local interaction registry and sets entity count that client should receive.
     *
     * @param entityCount The entity count player should receive.
     */
    public static void handleInteractionSyncStart(int entityCount)
    {
        if (Minecraft.getInstance().hasSingleplayerServer())
        {
            return;
        }

        AnimalPenInteractionRegistry.clear();
        AnimalPenInteractionRegistry.setEntityCount(entityCount);
    }


    /**
     * Registers interactions of given entity in local interaction registry.
     *
     * @param entityId The id of entity.
     * @param interactions The list of interactions for entity.
     */
    public static void handleInteractionSyncEntity(ResourceKey<EntityType<?>> entityId,
        List<AnimalInteraction> interactions)
    {
        if (Minecraft.getInstance().hasSingleplayerServer())
        {
            return;
        }

        AnimalPenInteractionRegistry.register(entityId, interactions);
    }


    /**
     * Validates if client received all entities from server.
     */
    public static void handleInteractionSyncEnd()
    {
        if (Minecraft.getInstance().hasSingleplayerServer())
        {
            return;
        }

        if (!AnimalPenInteractionRegistry.containsAllEntities())
        {
            AnimalPen.LOGGER.error("Entity count mismatch between server and client.");
            Objects.requireNonNull(Minecraft.getInstance().player).displayClientMessage(
                Component.translatable("network.animal_pen.missing_entities_form_server"), true);
        }
    }
}
