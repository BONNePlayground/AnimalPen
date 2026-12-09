//
// Created by BONNe
// Copyright - 2025
//


package lv.id.bonne.animalpen.registries;


import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.blocks.AnimalPenBlock;
import lv.id.bonne.animalpen.blocks.AquariumBlock;
import lv.id.bonne.animalpen.blocks.AviaryBlock;
import lv.id.bonne.animalpen.blocks.CopperAviaryBlock;
import lv.id.bonne.animalpen.platform.Services;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.flag.FeatureFlag;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;


public class AnimalPenBlockRegistry
{
    public static void register()
    {
    }


    private static <T extends Block> Supplier<T> registerBlock(String name, Supplier<T> block)
    {
        Supplier<T> toReturn = Services.REGISTRY.registerBlock(AnimalPen.resourceOf(name), block);
        registerBlockItem(AnimalPen.resourceOf(name), toReturn);
        return toReturn;
    }


    private static <T extends Block> Supplier<Item> registerBlockItem(Identifier name, Supplier<T> block)
    {
        return Services.REGISTRY.registerItem(name, () ->
            new BlockItem(block.get(),
                new Item.Properties().
                    setId(ResourceKey.create(Registries.ITEM,
                        name))));
    }


    /**
     * This method registers animal pen with specified wood type
     *
     * @param woodType that is registered.
     */
    public static void registerPen(WoodType woodType,
        MapColor mapColor,
        FeatureFlag... flags)
    {
        String woodName;

        if (woodType.name().contains(":"))
        {
            // replace ':' with '_'. Tinkers construct adds wood type as `<modid>:<name>`
            woodName = woodType.name().toLowerCase().replaceAll(":", "_");
        }
        else
        {
            woodName = woodType.name().toLowerCase();
        }

        // Register the block
        Supplier<Block> block = registerBlock("animal_pen_" + woodName,
            () -> new AnimalPenBlock(
                BlockBehaviour.Properties.of().
                    mapColor(mapColor).
                    strength(1.0f).
                    sound(woodType.blockSoundSet()).
                    noOcclusion().
                    requiredFeatures(flags).
                    setId(ResourceKey.create(Registries.BLOCK,
                        AnimalPen.resourceOf("animal_pen_" + woodName)))
            ));

        ANIMAL_PENS.put(woodType, block);
    }


    /**
     * This method registers aviary with specified weathering status
     *
     * @param waxed Indicates if it is waxed variant or not.
     * @param weatherState that is registered.
     */
    public static void registerAviary(WeatheringCopper.WeatherState weatherState, boolean waxed)
    {
        String blockName = (waxed ? "waxed_" : "");

        if (weatherState != WeatheringCopper.WeatherState.UNAFFECTED)
        {
            blockName += weatherState.getSerializedName() + "_";
        }

        blockName += "copper_aviary";

        Identifier resourceId = AnimalPen.resourceOf(blockName);

        if (waxed)
        {
            // Register the block
            Supplier<Block> block = registerBlock(blockName,
                () -> new AviaryBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.LOOM).
                        strength(1.0f).
                        sound(BlockSoundSets.COPPER).
                        noOcclusion().
                        setId(ResourceKey.create(Registries.BLOCK, resourceId))));

            WAXED_COPPER_AVIARIES.put(weatherState, block);
        }
        else
        {
            // Register the block
            Supplier<Block> block = registerBlock(blockName,
                () -> new CopperAviaryBlock(
                    weatherState,
                    BlockBehaviour.Properties.ofFullCopy(Blocks.LOOM).
                        strength(1.0f).
                        sound(BlockSoundSets.COPPER).
                        noOcclusion().
                        setId(ResourceKey.create(Registries.BLOCK, resourceId))));

            COPPER_AVIARIES.put(weatherState, block);
        }
    }


// ---------------------------------------------------------------------
// Section: Variables
// ---------------------------------------------------------------------

    /**
     * The map that links wood type to all animal pens.
     */
    public static final Map<WoodType, Supplier<Block>> ANIMAL_PENS = new HashMap<>();

    /**
     * The map that links copper weather state to aviary block.
     */
    public static final EnumMap<WeatheringCopper.WeatherState, Supplier<Block>> COPPER_AVIARIES =
        new EnumMap<>(WeatheringCopper.WeatherState.class);

    /**
     * The map that links copper weather state to waxed aviary block.
     */
    public static final EnumMap<WeatheringCopper.WeatherState, Supplier<Block>> WAXED_COPPER_AVIARIES =
        new EnumMap<>(WeatheringCopper.WeatherState.class);

// ---------------------------------------------------------------------
// Section: Block Registry
// ---------------------------------------------------------------------


    public static final Supplier<Block> AQUARIUM = registerBlock("aquarium_block",
        () -> new AquariumBlock(
            BlockBehaviour.Properties.ofFullCopy(Blocks.LOOM).
                strength(1.0f).
                sound(BlockSoundSets.GLASS).
                noOcclusion().
                setId(ResourceKey.create(Registries.BLOCK,
                    AnimalPen.resourceOf("aquarium_block")))
        )
    );

    public static final Supplier<Block> AVIARY = registerBlock("aviary",
        () -> new AviaryBlock(
            BlockBehaviour.Properties.ofFullCopy(Blocks.LOOM).
                strength(1.0f).
                sound(BlockSoundSets.METAL).
                noOcclusion().
                setId(ResourceKey.create(Registries.BLOCK,
                    AnimalPen.resourceOf("aviary")))
        )
    );


    public static final Supplier<Block> GOLD_AVIARY = registerBlock("gold_aviary",
        () -> new AviaryBlock(
            BlockBehaviour.Properties.ofFullCopy(Blocks.LOOM).
                strength(1.0f).
                sound(BlockSoundSets.METAL).
                noOcclusion().
                setId(ResourceKey.create(Registries.BLOCK,
                    AnimalPen.resourceOf("gold_aviary")))
        )
    );


// ---------------------------------------------------------------------
// Section: Static Registry
// ---------------------------------------------------------------------


    static
    {
        // Register aviary versions.
        for (WeatheringCopper.WeatherState value : WeatheringCopper.WeatherState.values())
        {
            registerAviary(value, false);
        }

        for (WeatheringCopper.WeatherState value : WeatheringCopper.WeatherState.values())
        {
            registerAviary(value, true);
        }

        registerPen(WoodType.OAK, MapColor.WOOD);
        registerPen(WoodType.SPRUCE,  MapColor.PODZOL);
        registerPen(WoodType.BIRCH, MapColor.SAND);
        registerPen(WoodType.ACACIA, MapColor.COLOR_GRAY);
        registerPen(WoodType.JUNGLE, MapColor.DIRT);
        registerPen(WoodType.DARK_OAK, MapColor.COLOR_BROWN);
        registerPen(WoodType.CRIMSON, MapColor.CRIMSON_STEM);
        registerPen(WoodType.WARPED, MapColor.WARPED_STEM);
        registerPen(WoodType.MANGROVE, MapColor.COLOR_RED);
        registerPen(WoodType.BAMBOO, MapColor.COLOR_YELLOW);
        registerPen(WoodType.CHERRY, MapColor.TERRACOTTA_GRAY);
        registerPen(WoodType.PALE_OAK, MapColor.STONE);
        registerPen(WoodType.POPLAR, MapColor.COLOR_LIGHT_GRAY);
    }
}
