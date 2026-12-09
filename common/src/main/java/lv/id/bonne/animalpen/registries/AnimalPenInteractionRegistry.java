package lv.id.bonne.animalpen.registries;


import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import lv.id.bonne.animalpen.util.AnimalPenCompoundTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;


/**
 * The type Animal Pen interaction registry.
 */
public class AnimalPenInteractionRegistry
{
    /**
     * Clears the data set.
     */
    public static void clear()
    {
        DATA = new ConcurrentHashMap<>();
    }


    /**
     * Replaces all registry data with given data. Registry is replaced at once, so in singleplayer the client
     * never sees partially loaded data while the server reloads it.
     *
     * @param data the map of animal resource ids and their interaction data
     */
    public static void replaceAll(Map<ResourceKey<EntityType<?>>, List<AnimalInteraction>> data)
    {
        Map<ResourceKey<EntityType<?>>, List<AnimalInteraction>> newData = new ConcurrentHashMap<>();
        data.forEach((id, interactions) -> newData.put(id, AnimalPenInteractionRegistry.sorted(interactions)));
        DATA = newData;
    }


    /**
     * Register the given animal resource id and its interaction data.
     *
     * @param id the animal resource id
     * @param data the interaction data
     */
    public static void register(ResourceKey<EntityType<?>> id, List<AnimalInteraction> data)
    {
        DATA.put(id, AnimalPenInteractionRegistry.sorted(data));
    }


    /**
     * Returns unmodifiable copy of given interactions sorted by their ordering, so processing does not need to
     * sort them each time.
     *
     * @param data the interaction data
     * @return sorted unmodifiable list of interactions
     */
    @Unmodifiable
    @NotNull
    private static List<AnimalInteraction> sorted(List<AnimalInteraction> data)
    {
        List<AnimalInteraction> sortedData = new ArrayList<>(data);
        sortedData.sort(ORDERING);
        return List.copyOf(sortedData);
    }


    /**
     * Get animal interaction data.
     *
     * @param id the animal resource id
     * @return the animal interaction data
     */
    public static List<AnimalInteraction> get(ResourceKey<EntityType<?>> id)
    {
        return DATA.get(id);
    }


    /**
     * Gets all animal interaction data map.
     *
     * @return the all registry data.
     */
    public static Map<ResourceKey<EntityType<?>>, List<AnimalInteraction>> getAll()
    {
        return Map.copyOf(DATA);
    }


    public static int getAmount()
    {
        return DATA.size();
    }


    /**
     * This method returns first interaction that matches given mob with given item in hand.
     *
     * @param mob The mob that is interacted
     * @param mobNBT The item stack Compound Tag
     * @param itemInHand The interaction item
     * @param pen The block entity where animal is stored
     * @return Optional of AnimalInteraction or Optional empty.
     */
    public static Optional<AnimalInteraction> matchInteraction(Mob mob,
        CompoundTag mobNBT,
        ItemStack itemInHand,
        AbstractAnimalPenBlockEntity pen)
    {
        ResourceKey<EntityType<?>> key =
            BuiltInRegistries.ENTITY_TYPE.getResourceKey(mob.getType()).orElseThrow();

        List<AnimalInteraction> interactions = DATA.get(key);

        if (interactions == null)
        {
            return Optional.empty();
        }

        CompoundTag cooldowns = mobNBT.
            getCompound(AnimalPenCompoundTags.TAG_ANIMAL_DATA).
            getCompound(AnimalPenCompoundTags.TAG_COOLDOWN);

        return interactions.stream().
            filter(interaction -> !cooldowns.contains(interaction.id())).
            filter(interaction -> interaction.ingredient().test(itemInHand)).
            filter(interaction -> interaction.matchRequirements(mobNBT, pen)).
            filter(interaction -> interaction.matchAllConditions(mobNBT, pen)).
            findFirst();
    }


    /**
     * This method returns all interactions that can be done to given mob.
     *
     * @param mob The mob that which interactions are requested
     * @return Unmodifiable collection of given mob interactions.
     */
    public static Collection<AnimalInteraction> getInteractions(Mob mob)
    {
        ResourceKey<EntityType<?>> key =
            BuiltInRegistries.ENTITY_TYPE.getResourceKey(mob.getType()).orElseThrow();

        return DATA.getOrDefault(key, Collections.emptyList());
    }


    /**
     * Stores amount of entities that player should receive from server.
     */
    public static void setEntityCount(int entityCount)
    {
        AnimalPenInteractionRegistry.entityCount = entityCount;
    }


    /**
     * This method returns if registry contains all data about entities.
     */
    public static boolean containsAllEntities()
    {
        return DATA.size() == AnimalPenInteractionRegistry.entityCount;
    }

    /**
     * Interaction sorting by ordering value. Sorting is stable, so interactions with same ordering keeps their
     * loading order.
     */
    private static final Comparator<AnimalInteraction> ORDERING =
        Comparator.comparingInt(AnimalInteraction::ordering);

    /**
     * The amount of animals that should be received from server.
     */
    private static int entityCount;

    /**
     * The registry of animal interactions. Lists inside it are never changed, the map is replaced on reload.
     */
    private static volatile Map<ResourceKey<EntityType<?>>, List<AnimalInteraction>> DATA = new ConcurrentHashMap<>();
}