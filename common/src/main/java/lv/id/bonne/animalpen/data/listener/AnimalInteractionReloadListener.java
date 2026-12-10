package lv.id.bonne.animalpen.data.listener;


import java.util.*;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import lv.id.bonne.animalpen.registries.AnimalPenInteractionRegistry;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;


/**
 * This class handles animal interaction resource data loading into registry.
 */
public class AnimalInteractionReloadListener extends SimpleJsonResourceReloadListener<AnimalInteractionEntry>
{
    /**
     * Instantiates a new Animal interaction reload listener.
     */
    public AnimalInteractionReloadListener()
    {
        super(AnimalInteractionEntry.CODEC, FileToIdConverter.json(FOLDER));
    }


    @Override
    protected void apply(Map<ResourceLocation, AnimalInteractionEntry> objectMap,
        ResourceManager resourceManager,
        ProfilerFiller profiler)
    {
        Map<ResourceKey<EntityType<?>>, List<AnimalInteraction>> newData = new HashMap<>();

        objectMap.forEach((id, element) ->
        {
            if (element.isActive())
            {
                element.entityType().ifPresent(entityType ->
                    newData.computeIfAbsent(entityType, type -> new ArrayList<>(3)).
                        addAll(element.interactions()));
            }
        });

        // Registry sorts interactions by their ordering.
        AnimalPenInteractionRegistry.replaceAll(newData);

        AnimalPen.LOGGER.info(
            "Loaded " + AnimalPenInteractionRegistry.getAmount() + " animal interaction entries.");
    }


    /**
     * The location of data folder.
     */
    private static final String FOLDER = "animal_interactions";
}