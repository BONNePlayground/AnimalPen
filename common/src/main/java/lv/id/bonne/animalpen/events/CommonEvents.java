//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.events;


import java.util.List;
import java.util.Map;

import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import lv.id.bonne.animalpen.items.AbstractAnimalStorageItem;
import lv.id.bonne.animalpen.network.packets.AnimalInteractionSyncEndPacket;
import lv.id.bonne.animalpen.network.packets.AnimalInteractionSyncEntityPacket;
import lv.id.bonne.animalpen.network.packets.AnimalInteractionSyncStartPacket;
import lv.id.bonne.animalpen.platform.Services;
import lv.id.bonne.animalpen.registries.AnimalPenInteractionRegistry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;


public class CommonEvents
{
    public static void onPlayerJoin(Player player)
    {
        if (!(player instanceof ServerPlayer serverPlayer))
        {
            return;
        }

        Map<ResourceKey<EntityType<?>>, List<AnimalInteraction>> data = AnimalPenInteractionRegistry.getAll();

        Services.NETWORK.sendToPlayer(serverPlayer,
            new AnimalInteractionSyncStartPacket(data.size()));

        for (var entry : data.entrySet())
        {
            Services.NETWORK.sendToPlayer(serverPlayer,
                new AnimalInteractionSyncEntityPacket(entry.getKey(), entry.getValue()));
        }

        Services.NETWORK.sendToPlayer(serverPlayer, new AnimalInteractionSyncEndPacket());
    }

    /**
     * Ender Dragon can only be clicked on its parts, so storage items are redirected to the dragon itself.
     * @param player The player who interacts.
     * @param hand The hand used for interaction.
     * @param entity The clicked entity.
     * @return Interaction result, PASS if nothing was done.
     */
    public static InteractionResult onEntityInteract(Player player, InteractionHand hand, Entity entity)
    {
        ItemStack originalItem = player.getItemInHand(hand);

        if (!(originalItem.getItem() instanceof AbstractAnimalStorageItem) ||
            !(entity instanceof EnderDragonPart part))
        {
            return InteractionResult.PASS;
        }

        if (player.getAbilities().instabuild)
        {
            // Creative players keep their item unchanged.
            originalItem = originalItem.copy();
        }

        InteractionResult interact = originalItem.interactLivingEntity(player, part.parentMob, hand);

        if (!interact.consumesAction())
        {
            return InteractionResult.PASS;
        }

        if (originalItem.isEmpty() && !player.getAbilities().instabuild)
        {
            player.setItemInHand(hand, ItemStack.EMPTY);
        }

        return interact;
    }
}
