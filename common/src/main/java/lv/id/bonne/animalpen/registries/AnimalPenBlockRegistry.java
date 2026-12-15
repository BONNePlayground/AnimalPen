//
// Created by BONNe
// Copyright - 2025
//


package lv.id.bonne.animalpen.registries;


import org.jetbrains.annotations.NotNull;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.api.AnimalPenRegistrar;
import lv.id.bonne.animalpen.blocks.AnimalPenBlock;
import lv.id.bonne.animalpen.blocks.AquariumBlock;
import lv.id.bonne.animalpen.blocks.AviaryBlock;
import lv.id.bonne.animalpen.blocks.CopperAviaryBlock;
import lv.id.bonne.animalpen.platform.PlatformHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.flag.FeatureFlag;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;


public class AnimalPenBlockRegistry
{
    public static void register()
    {
        REGISTRY.register();
    }


    private static <T extends Block> RegistrySupplier<T> registerBlock(String name, Supplier<T> block)
    {
        RegistrySupplier<T> toReturn = REGISTRY.register(name, block);
        registerBlockItem(name, toReturn);
        return toReturn;
    }


    private static <T extends Block> RegistrySupplier<Item> registerBlockItem(String name, RegistrySupplier<T> block)
    {
        return AnimalPensItemRegistry.REGISTRY.register(name, () ->
            new BlockItem(block.get(),
                new Item.Properties().arch$tab(AnimalPensCreativeTabRegistry.ANIMAL_PEN_TAB).
                    setId(ResourceKey.create(Registries.ITEM,
                        AnimalPen.resourceOf(name)))));
    }


    /**
     * This method registers animal pen with specified wood type
     *
     * @param woodType that is registered.
     */
    private static void registerPen(@NotNull WoodType woodType,
        MapColor mapColor,
        FeatureFlag... flags)
    {
        AnimalPenBlockRegistry.registerPen(woodType.name().toLowerCase(), woodType, () ->
            BlockBehaviour.Properties.of().
                mapColor(mapColor).
                strength(1.0f).
                sound(woodType.soundType()).
                noOcclusion().
                requiredFeatures(flags));
    }


    /**
     * This method registers aviary with specified weathering status
     *
     * @param waxed Indicates if it is waxed variant or not.
     * @param weatherState that is registered.
     */
    private static void registerAviary(WeatheringCopper.WeatherState weatherState, boolean waxed)
    {
        String blockName = (waxed ? "waxed_" : "");

        if (weatherState != WeatheringCopper.WeatherState.UNAFFECTED)
        {
            blockName += weatherState.getSerializedName() + "_";
        }

        blockName += "copper_aviary";

        ResourceLocation resourceId = AnimalPen.resourceOf(blockName);

        if (waxed)
        {
            // Register the block
            RegistrySupplier<Block> block = AnimalPenBlockRegistry.registerBlock(blockName,
                () -> new AviaryBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.LOOM).
                        strength(1.0f).
                        sound(SoundType.COPPER).
                        noOcclusion().
                        setId(ResourceKey.create(Registries.BLOCK, resourceId))));

            WAXED_COPPER_AVIARIES.put(weatherState, block);
        }
        else
        {
            // Register the block
            RegistrySupplier<Block> block = AnimalPenBlockRegistry.registerBlock(blockName,
                () -> new CopperAviaryBlock(
                    weatherState,
                    BlockBehaviour.Properties.ofFullCopy(Blocks.LOOM).
                        strength(1.0f).
                        sound(SoundType.COPPER).
                        noOcclusion().
                        setId(ResourceKey.create(Registries.BLOCK, resourceId))));

            COPPER_AVIARIES.put(weatherState, block);
        }
    }


    /**
     * This method registers animal pen block with given name.
     *
     * @param woodName Block name part after `animal_pen_`.
     * @param woodType that is registered.
     * @param properties Supplier of the block properties.
     */
    private static void registerPen(String woodName,
        WoodType woodType,
        Supplier<BlockBehaviour.Properties> properties)
    {
        String blockName = "animal_pen_" + woodName;

        // Register the block
        RegistrySupplier<Block> block = AnimalPenBlockRegistry.registerBlock(
            blockName,
            () -> new AnimalPenBlock(properties.get().setId(AnimalPenBlockRegistry.blockKey(blockName))));

        ANIMAL_PENS.put(woodType, block);
    }


    /**
     * This method registers aquarium block with given name.
     *
     * @param blockName Name of the block.
     * @param properties Supplier of the block properties.
     * @return Registered aquarium block.
     */
    private static RegistrySupplier<Block> registerAquarium(String blockName,
        Supplier<BlockBehaviour.Properties> properties)
    {
        RegistrySupplier<Block> block = AnimalPenBlockRegistry.registerBlock(
            blockName,
            () -> new AquariumBlock(properties.get().setId(AnimalPenBlockRegistry.blockKey(blockName))));
        AQUARIUMS.put(blockName, block);

        return block;
    }


    /**
     * This method registers aviary block with given name.
     *
     * @param blockName Name of the block.
     * @param properties Supplier of the block properties.
     * @return Registered aviary block.
     */
    private static RegistrySupplier<Block> registerAviary(String blockName,
        Supplier<BlockBehaviour.Properties> properties)
    {
        RegistrySupplier<Block> block = AnimalPenBlockRegistry.registerBlock(blockName,
            () -> new AviaryBlock(properties.get().setId(AnimalPenBlockRegistry.blockKey(blockName))));
        AVIARIES.put(blockName, block);
        return block;
    }


    /**
     * Returns registry key for an Animal Pen block.
     *
     * @param blockName Name of the block.
     * @return Block registry key.
     */
    private static ResourceKey<Block> blockKey(String blockName)
    {
        return ResourceKey.create(Registries.BLOCK, AnimalPen.resourceOf(blockName));
    }


    /**
     * Registers blocks from an addon. All block names get the addon mod id, see {@link #addonName}.
     *
     * @param modId Id of the mod that owns the addon.
     */
    private record AddonRegistrar(String modId) implements AnimalPenRegistrar
    {
        @Override
        public void registerPen(WoodType woodType, Supplier<BlockBehaviour.Properties> properties)
        {
            if (ANIMAL_PENS.containsKey(woodType))
            {
                AnimalPen.LOGGER.warn("Mod {} tried to register an animal pen for wood type {} that already has one.",
                    this.modId,
                    woodType.name());
            }
            else
            {
                AnimalPenBlockRegistry.registerPen(this.addonName(woodType.name()),
                    woodType,
                    properties);
            }
        }


        @Override
        public void registerAquarium(String name, Supplier<BlockBehaviour.Properties> properties)
        {
            String blockName = "aquarium_" + this.addonName(name);

            if (AQUARIUMS.containsKey(blockName))
            {
                AnimalPen.LOGGER.warn("Mod {} tried to register aquarium {} that already exists.",
                    this.modId,
                    blockName);
            }
            else
            {
                AnimalPenBlockRegistry.registerAquarium(blockName, properties);
            }
        }


        @Override
        public void registerAviary(String name, Supplier<BlockBehaviour.Properties> properties)
        {
            String blockName = "aviary_" + this.addonName(name);

            if (AVIARIES.containsKey(blockName))
            {
                AnimalPen.LOGGER.warn("Mod {} tried to register aviary {} that already exists.",
                    this.modId,
                    blockName);
            }
            else
            {
                AnimalPenBlockRegistry.registerAviary(blockName, properties);
            }
        }


        /**
         * Returns block name part for an addon block: `<modid>_<name>`, or `<namespace>_<name>` if the name already
         * has a namespace.
         *
         * @param name Name given by the addon.
         * @return Block name part.
         */
        @NotNull
        private String addonName(@NotNull String name)
        {
            String lowerName = name.toLowerCase();

            if (lowerName.contains(":"))
            {
                return lowerName.replaceAll(":", "_");
            }
            else
            {
                return this.modId + "_" + lowerName;
            }
        }
    }


// ---------------------------------------------------------------------
// Section: Variables
// ---------------------------------------------------------------------

    /**
     * The main block registry.
     */
    public static final DeferredRegister<Block> REGISTRY =
        DeferredRegister.create(AnimalPen.MOD_ID, Registries.BLOCK);

    /**
     * The map that links wood type to all animal pens.
     */
    public static final Map<WoodType, RegistrySupplier<Block>> ANIMAL_PENS = new LinkedHashMap<>();

    /**
     * The map that links copper weather state to aviary block.
     */
    public static final EnumMap<WeatheringCopper.WeatherState, RegistrySupplier<Block>> COPPER_AVIARIES =
        new EnumMap<>(WeatheringCopper.WeatherState.class);

    /**
     * The map that links copper weather state to waxed aviary block.
     */
    public static final EnumMap<WeatheringCopper.WeatherState, RegistrySupplier<Block>> WAXED_COPPER_AVIARIES =
        new EnumMap<>(WeatheringCopper.WeatherState.class);

    /**
     * The map that links block name to all aquariums.
     */
    public static final Map<String, RegistrySupplier<Block>> AQUARIUMS = new LinkedHashMap<>();

    /**
     * The map that links block name to all aviaries, except copper aviaries.
     */
    public static final Map<String, RegistrySupplier<Block>> AVIARIES = new LinkedHashMap<>();


// ---------------------------------------------------------------------
// Section: Block Registry
// ---------------------------------------------------------------------


    public static final RegistrySupplier<Block> AQUARIUM = AnimalPenBlockRegistry.registerAquarium(
        "aquarium_block",
        () -> BlockBehaviour.Properties.ofFullCopy(Blocks.LOOM).
            strength(1.0f).
            sound(SoundType.GLASS).
            noOcclusion()
    );

    public static final RegistrySupplier<Block> AVIARY = AnimalPenBlockRegistry.registerAviary(
        "aviary",
        () -> BlockBehaviour.Properties.ofFullCopy(Blocks.LOOM).
            strength(1.0f).
            sound(SoundType.METAL).
            noOcclusion()
    );


    public static final RegistrySupplier<Block> GOLD_AVIARY = AnimalPenBlockRegistry.registerAviary(
        "gold_aviary",
        () -> BlockBehaviour.Properties.ofFullCopy(Blocks.LOOM).
            strength(1.0f).
            sound(SoundType.METAL).
            noOcclusion()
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
        registerPen(WoodType.PALE_OAK, MapColor.STONE, FeatureFlags.WINTER_DROP);

        // Register blocks from addons.
        for (PlatformHelper.Addon addon : PlatformHelper.getAddons())
        {
            addon.addon().register(new AddonRegistrar(addon.modId()));
        }
    }
}
