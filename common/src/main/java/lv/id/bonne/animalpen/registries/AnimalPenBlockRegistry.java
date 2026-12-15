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
import net.minecraft.world.level.material.Material;
import net.minecraft.world.level.material.MaterialColor;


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
            new BlockItem(block.get(), new Item.Properties().arch$tab(AnimalPensCreativeTabRegistry.ANIMAL_PEN_TAB)));
    }


    /**
     * This method registers animal pen with specified wood type
     *
     * @param woodType that is registered.
     */
    private static void registerPen(@NotNull WoodType woodType,
        Material material,
        MaterialColor materialColor,
        SoundType soundType, FeatureFlag... flags)
    {
        AnimalPenBlockRegistry.registerPen(woodType.name().toLowerCase(), woodType, () ->
            BlockBehaviour.Properties.of(material, materialColor).
                strength(1.0f).
                sound(soundType).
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
            blockName += weatherState.name().toLowerCase() + "_";
        }

        blockName += "copper_aviary";

        if (waxed)
        {
            // Register the block
            RegistrySupplier<Block> block = AnimalPenBlockRegistry.registerBlock(blockName,
                () -> new AviaryBlock(
                    BlockBehaviour.Properties.of(Material.METAL).
                        strength(1.0f).
                        sound(SoundType.COPPER).
                        noOcclusion()));

            WAXED_COPPER_AVIARIES.put(weatherState, block);
        }
        else
        {
            // Register the block
            RegistrySupplier<Block> block = AnimalPenBlockRegistry.registerBlock(blockName,
                () -> new CopperAviaryBlock(
                    weatherState,
                    BlockBehaviour.Properties.of(Material.METAL).
                        strength(1.0f).
                        sound(SoundType.COPPER).
                        noOcclusion()));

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
        // Register the block
        RegistrySupplier<Block> block = AnimalPenBlockRegistry.registerBlock(
            "animal_pen_" + woodName,
            () -> new AnimalPenBlock(properties.get()));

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
            () -> new AquariumBlock(properties.get()));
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
            () -> new AviaryBlock(properties.get()));
        AVIARIES.put(blockName, block);
        return block;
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
        () -> BlockBehaviour.Properties.copy(Blocks.GLASS).
            strength(1.0f).
            sound(SoundType.GLASS).
            noOcclusion()
    );

    public static final RegistrySupplier<Block> AVIARY = AnimalPenBlockRegistry.registerAviary(
        "aviary",
        () -> BlockBehaviour.Properties.copy(Blocks.GLASS).
            strength(1.0f).
            sound(SoundType.METAL).
            noOcclusion()
    );


    public static final RegistrySupplier<Block> GOLD_AVIARY = AnimalPenBlockRegistry.registerAviary(
        "gold_aviary",
        () -> BlockBehaviour.Properties.copy(Blocks.GLASS).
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

        registerPen(WoodType.OAK, Material.WOOD, MaterialColor.WOOD, SoundType.WOOD);
        registerPen(WoodType.SPRUCE, Material.WOOD, MaterialColor.PODZOL, SoundType.WOOD);
        registerPen(WoodType.BIRCH, Material.WOOD, MaterialColor.SAND, SoundType.WOOD);
        registerPen(WoodType.ACACIA, Material.WOOD, MaterialColor.COLOR_GRAY, SoundType.WOOD);
        registerPen(WoodType.JUNGLE, Material.WOOD, MaterialColor.DIRT, SoundType.WOOD);
        registerPen(WoodType.DARK_OAK, Material.WOOD, MaterialColor.COLOR_BROWN, SoundType.WOOD);
        registerPen(WoodType.CRIMSON, Material.NETHER_WOOD, MaterialColor.CRIMSON_STEM, SoundType.STEM);
        registerPen(WoodType.WARPED, Material.NETHER_WOOD, MaterialColor.WARPED_STEM, SoundType.STEM);
        registerPen(WoodType.MANGROVE, Material.WOOD, MaterialColor.COLOR_RED, SoundType.WOOD);
        registerPen(WoodType.BAMBOO, Material.WOOD, MaterialColor.COLOR_YELLOW, SoundType.BAMBOO_WOOD, FeatureFlags.UPDATE_1_20);
        registerPen(WoodType.CHERRY, Material.WOOD, MaterialColor.TERRACOTTA_WHITE, SoundType.CHERRY_WOOD, FeatureFlags.UPDATE_1_20);

        // Register blocks from addons.
        for (PlatformHelper.Addon addon : PlatformHelper.getAddons())
        {
            addon.addon().register(new AddonRegistrar(addon.modId()));
        }
    }
}
