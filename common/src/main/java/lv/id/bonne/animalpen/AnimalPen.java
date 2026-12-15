package lv.id.bonne.animalpen;


import com.mojang.logging.LogUtils;
import org.slf4j.Logger;
import java.util.List;
import java.util.Map;

import dev.architectury.event.EventResult;
import dev.architectury.event.events.common.CommandRegistrationEvent;
import dev.architectury.event.events.common.InteractionEvent;
import dev.architectury.event.events.common.PlayerEvent;
import dev.architectury.networking.NetworkChannel;
import dev.architectury.networking.NetworkManager;
import dev.architectury.registry.ReloadListenerRegistry;
import lv.id.bonne.animalpen.commands.AnimalPenCommands;
import lv.id.bonne.animalpen.config.Configuration;
import lv.id.bonne.animalpen.config.ConfigurationManager;
import lv.id.bonne.animalpen.data.listener.AnimalInteractionReloadListener;
import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import lv.id.bonne.animalpen.items.AbstractAnimalStorageItem;
import lv.id.bonne.animalpen.network.packets.*;
import lv.id.bonne.animalpen.platform.PlatformHelper;
import lv.id.bonne.animalpen.registries.*;
import lv.id.bonne.animalpen.registries.AnimalPenFunctionRegistry;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.item.ItemStack;


public final class AnimalPen
{
    public static void init()
    {
        // Write common init code here.
        AnimalPensCreativeTabRegistry.register();
        AnimalPenBlockRegistry.register();
        AnimalPensItemRegistry.register();
        AnimalPenTileEntityRegistry.register();
        AnimalPenFunctionRegistry.register();
        AnimalPenCriteriaTriggersRegistry.register();

        AnimalPen.CONFIG_MANAGER.readConfig();

        CommandRegistrationEvent.EVENT.register(
            (dispatcher, selection) -> AnimalPenCommands.register(dispatcher));

        // Networking

        NetworkManager.registerReceiver(
            NetworkManager.Side.C2S,
            UpdateDisplayAnimalData.ID,
            UpdateDisplayAnimalData::handle);

        NetworkManager.registerReceiver(
            NetworkManager.Side.C2S,
            RemoveDisplayAnimalData.ID,
            RemoveDisplayAnimalData::handle);

        NetworkManager.registerReceiver(
            NetworkManager.Side.C2S,
            ChangeDecorationData.ID,
            ChangeDecorationData::handle);

        NetworkManager.registerReceiver(
            NetworkManager.Side.C2S,
            UpdateConfigurationData.ID,
            UpdateConfigurationData::handle);

        NetworkManager.registerReceiver(
            NetworkManager.Side.C2S,
            RequestVariantData.ID,
            RequestVariantData::handle);

        // Register into separate channel, as S2C crashes on fabric servers.
        CHANNEL.register(AnimalInteractionSyncStartPacket.class,
            AnimalInteractionSyncStartPacket::encode,
            AnimalInteractionSyncStartPacket::decode,
            AnimalInteractionSyncStartPacket::handle);
        CHANNEL.register(AnimalInteractionSyncEntityPacket.class,
            AnimalInteractionSyncEntityPacket::encode,
            AnimalInteractionSyncEntityPacket::decode,
            AnimalInteractionSyncEntityPacket::handle);
        CHANNEL.register(AnimalInteractionSyncEndPacket.class,
            AnimalInteractionSyncEndPacket::encode,
            AnimalInteractionSyncEndPacket::decode,
            AnimalInteractionSyncEndPacket::handle);

        CHANNEL.register(UpdateVariantScreenData.class,
            UpdateVariantScreenData::encode,
            UpdateVariantScreenData::decode,
            UpdateVariantScreenData::handle);

        // register the listener
        ReloadListenerRegistry.register(PackType.SERVER_DATA,
            new AnimalInteractionReloadListener(),
            AnimalPen.resourceOf("animal_interactions"));

        PlayerEvent.PLAYER_JOIN.register(AnimalPen::syncInteractions);

        InteractionEvent.INTERACT_ENTITY.register((player, entity, hand) ->
        {
            ItemStack originalItem = player.getItemInHand(hand);

            if (originalItem.getItem() instanceof AbstractAnimalStorageItem && entity instanceof EnderDragonPart part)
            {
                ItemStack copyItem = originalItem.copy();

                if (player.getAbilities().instabuild)
                {
                    originalItem = copyItem;
                }

                InteractionResult interact = originalItem.interactLivingEntity(player, part.parentMob, hand);

                if (interact.consumesAction())
                {
                    if (originalItem.isEmpty() && !player.getAbilities().instabuild)
                    {
                        player.setItemInHand(hand, ItemStack.EMPTY);
                    }

                    return EventResult.interruptTrue();
                }
            }

            return EventResult.pass();
        });
    }


    /**
     * This method sends all animal interactions to given player.
     * It is called when player joins and after datapacks are reloaded.
     *
     * @param player The player who receives interactions.
     */
    public static void syncInteractions(ServerPlayer player)
    {
        Map<EntityType<?>, List<AnimalInteraction>> data = AnimalPenInteractionRegistry.getAll();

        CHANNEL.sendToPlayer(player,
            new AnimalInteractionSyncStartPacket(data.size()));

        for (var entry : data.entrySet())
        {
            ResourceLocation entityId = Registry.ENTITY_TYPE.getKey(entry.getKey());

            CHANNEL.sendToPlayer(player,
                new AnimalInteractionSyncEntityPacket(entityId, entry.getValue()));
        }

        CHANNEL.sendToPlayer(player, new AnimalInteractionSyncEndPacket());
    }


    public static Configuration config()
    {
        return CONFIG_MANAGER.getConfiguration();
    }


    public static void sendDebug(String message)
    {
        if (AnimalPen.config().isDebug())
        {
            AnimalPen.LOGGER.debug(message);
        }
    }


    public static ResourceLocation resourceOf(String key)
    {
        return new ResourceLocation(AnimalPen.MOD_ID, key);
    }


    /**
     * Returns addons from other mods. They are searched once, so every call returns the same instances.
     *
     * @return List of addons with the id of the mod that owns them.
     */
    public static List<PlatformHelper.Addon> getAddons()
    {
        if (addons == null)
        {
            addons = PlatformHelper.getAddons();
        }

        return addons;
    }


    /**
     * Addons from other mods. Filled on first {@link #getAddons()} call.
     */
    private static List<PlatformHelper.Addon> addons;

    public static final String MOD_ID = "animal_pen";

    public static final Logger LOGGER = LogUtils.getLogger();

    public static final ConfigurationManager CONFIG_MANAGER = new ConfigurationManager();

    public static final NetworkChannel CHANNEL =
        NetworkChannel.create(AnimalPen.resourceOf("network"));
}
