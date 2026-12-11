//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.util;


import lv.id.bonne.animalpen.registries.AnimalPenBlockRegistry;
import lv.id.bonne.animalpen.registries.AnimalPenTags;
import lv.id.bonne.animalpen.registries.AnimalPensItemRegistry;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.WoodType;


/**
 * The kinds of animal containers, linked with the storage item and entity tag that belongs to them.
 */
public enum PenKind
{
    PEN("pen", AnimalPenTags.ANIMAL_CAGE_PICKABLE),
    AQUARIUM("aquarium", AnimalPenTags.WATER_MOB_CONTAINER_PICKABLE),
    AVIARY("aviary", AnimalPenTags.BIRD_CATCHER_PICKABLE);


    PenKind(String id, TagKey<EntityType<?>> pickableTag)
    {
        this.id = id;
        this.pickableTag = pickableTag;
    }


    public String id()
    {
        return this.id;
    }


    public TagKey<EntityType<?>> pickableTag()
    {
        return this.pickableTag;
    }


    /**
     * The block that is placed for tests. Only resolved at runtime, as registries are filled after test registration.
     */
    public Block block()
    {
        return switch (this)
        {
            case PEN -> AnimalPenBlockRegistry.ANIMAL_PENS.get(WoodType.OAK).get();
            case AQUARIUM -> AnimalPenBlockRegistry.AQUARIUM.get();
            case AVIARY -> AnimalPenBlockRegistry.AVIARY.get();
        };
    }


    /**
     * The item that stores animals for this container.
     */
    public Item storageItem()
    {
        return switch (this)
        {
            case PEN -> AnimalPensItemRegistry.ANIMAL_CAGE.get();
            case AQUARIUM -> AnimalPensItemRegistry.ANIMAL_CONTAINER.get();
            case AVIARY -> AnimalPensItemRegistry.BIRD_CATCHER.get();
        };
    }


    /**
     * Finds the container kind for given pickable tag.
     */
    public static PenKind byTag(TagKey<EntityType<?>> tag)
    {
        PenKind result = null;

        for (PenKind kind : PenKind.values())
        {
            if (kind.pickableTag.equals(tag))
            {
                result = kind;
            }
        }

        return result;
    }


    private final String id;

    private final TagKey<EntityType<?>> pickableTag;
}
