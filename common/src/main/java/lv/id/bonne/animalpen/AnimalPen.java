package lv.id.bonne.animalpen;


import com.mojang.logging.LogUtils;
import org.slf4j.Logger;
import java.io.File;
import java.util.List;
import java.util.Map;

import dev.architectury.event.EventResult;
import dev.architectury.event.events.common.CommandRegistrationEvent;
import dev.architectury.event.events.common.LifecycleEvent;
import dev.architectury.event.events.common.InteractionEvent;
import dev.architectury.event.events.common.PlayerEvent;
import dev.architectury.networking.NetworkManager;
import dev.architectury.registry.ReloadListenerRegistry;
import dev.architectury.utils.Env;
import dev.architectury.utils.EnvExecutor;
import lv.id.bonne.animalpen.commands.AnimalPenCommands;
import lv.id.bonne.animalpen.config.Configuration;
import lv.id.bonne.animalpen.config.ConfigurationManager;
import lv.id.bonne.animalpen.data.listener.AnimalInteractionReloadListener;
import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import lv.id.bonne.animalpen.items.AbstractAnimalStorageItem;
import lv.id.bonne.animalpen.network.packets.*;
import lv.id.bonne.animalpen.platform.PlatformHelper;
import lv.id.bonne.animalpen.registries.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.item.ItemStack;


public final class AnimalPen
{
    public static void init()
    {
        // Write common init code here.
        AnimalPenDataComponentRegistry.register();
        AnimalPensCreativeTabRegistry.register();
        AnimalPenBlockRegistry.register();
        AnimalPensItemRegistry.register();
        AnimalPenTileEntityRegistry.register();
        AnimalPenFunctionRegistry.register();
        AnimalPenCriteriaTriggersRegistry.register();

        AnimalPen.CONFIG_MANAGER.readConfig();

        CommandRegistrationEvent.EVENT.register(
            (dispatcher, registry, selection) -> AnimalPenCommands.register(dispatcher));

        // Networking

        NetworkManager.registerReceiver(NetworkManager.Side.C2S,
            UpdateDisplayAnimalData.ID,
            UpdateDisplayAnimalData.STREAM_CODEC,
            UpdateDisplayAnimalData::handle);

        NetworkManager.registerReceiver(NetworkManager.Side.C2S,
            RemoveDisplayAnimalData.ID,
            RemoveDisplayAnimalData.STREAM_CODEC,
            RemoveDisplayAnimalData::handle);

        NetworkManager.registerReceiver(NetworkManager.Side.C2S,
            ChangeDecorationData.ID,
            ChangeDecorationData.STREAM_CODEC,
            ChangeDecorationData::handle);

        NetworkManager.registerReceiver(
            NetworkManager.Side.C2S,
            UpdateConfigurationData.ID,
            UpdateConfigurationData.STREAM_CODEC,
            UpdateConfigurationData::handle);

        NetworkManager.registerReceiver(NetworkManager.Side.C2S,
            RequestVariantData.ID,
            RequestVariantData.STREAM_CODEC,
            RequestVariantData::handle);

        // register the listener
        ReloadListenerRegistry.register(PackType.SERVER_DATA,
            new AnimalInteractionReloadListener(),
            AnimalPen.resourceOf("animal_interactions"));

        // Create missing server data dir:
        LifecycleEvent.SERVER_BEFORE_START.register(server ->
        {
            File worldDir = server.getWorldPath(LevelResource.ROOT).resolve("data").toFile();
            File customDir = new File(worldDir, "animal_pens");

            if (!customDir.exists())
            {
                customDir.mkdirs();
            }
        });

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

        EnvExecutor.runInEnv(Env.SERVER, () -> AnimalPen::initializeServer);
    }


    private static void initializeServer()
    {
        NetworkManager.registerS2CPayloadType(AnimalInteractionSyncStartPacket.ID,
            AnimalInteractionSyncStartPacket.STREAM_CODEC);
        NetworkManager.registerS2CPayloadType(AnimalInteractionSyncEntityPacket.ID,
            AnimalInteractionSyncEntityPacket.STREAM_CODEC);
        NetworkManager.registerS2CPayloadType(AnimalInteractionSyncEndPacket.ID,
            AnimalInteractionSyncEndPacket.STREAM_CODEC);
        NetworkManager.registerS2CPayloadType(UpdateVariantScreenData.ID,
            UpdateVariantScreenData.STREAM_CODEC);
    }


    /**
     * This method sends all animal interactions to given player.
     * It is called when player joins and after datapacks are reloaded.
     *
     * @param player The player who receives interactions.
     */
    public static void syncInteractions(ServerPlayer player)
    {
        Map<ResourceKey<EntityType<?>>, List<AnimalInteraction>> data = AnimalPenInteractionRegistry.getAll();

        NetworkManager.sendToPlayer(player,
            new AnimalInteractionSyncStartPacket(data.size()));

        for (var entry : data.entrySet())
        {
            NetworkManager.sendToPlayer(player,
                new AnimalInteractionSyncEntityPacket(entry.getKey(), entry.getValue()));
        }

        NetworkManager.sendToPlayer(player, new AnimalInteractionSyncEndPacket());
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
        return ResourceLocation.fromNamespaceAndPath(AnimalPen.MOD_ID, key);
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
}
