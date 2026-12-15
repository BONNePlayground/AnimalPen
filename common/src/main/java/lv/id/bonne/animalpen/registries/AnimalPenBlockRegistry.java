//
// Created by BONNe
// Copyright - 2025
//


package lv.id.bonne.animalpen.registries;


import org.jetbrains.annotations.NotNull;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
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
        return AnimalPenBlockRegistry.registerBlock(AnimalPen.resourceOf(name), block);
    }


    /**
     * Registers block and its item with given id. Addon blocks use the addon namespace.
     *
     * @param id Id of the block and item.
     * @param block Block supplier.
     * @return Registered block.
     */
    private static <T extends Block> RegistrySupplier<T> registerBlock(ResourceLocation id, Supplier<T> block)
    {
        RegistrySupplier<T> toReturn = REGISTRY.register(id, block);
        AnimalPenBlockRegistry.registerBlockItem(id, toReturn);
        BLOCK_IDS.add(id);
        return toReturn;
    }


    private static <T extends Block> RegistrySupplier<Item> registerBlockItem(ResourceLocation id, RegistrySupplier<T> block)
    {
        return AnimalPensItemRegistry.REGISTRY.register(id, () ->
            new BlockItem(block.get(),
                new Item.Properties().arch$tab(AnimalPensCreativeTabRegistry.ANIMAL_PEN_TAB).
                    setId(ResourceKey.create(Registries.ITEM, id))));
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
        AnimalPenBlockRegistry.registerPen(AnimalPen.resourceOf("animal_pen_" + woodType.name().toLowerCase()),
            woodType,
            () -> BlockBehaviour.Properties.of().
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
     * This method registers animal pen block with given id.
     *
     * @param id Id of the block.
     * @param woodType that is registered.
     * @param properties Supplier of the block properties.
     */
    private static void registerPen(ResourceLocation id,
        WoodType woodType,
        Supplier<BlockBehaviour.Properties> properties)
    {
        // Register the block
        RegistrySupplier<Block> block = AnimalPenBlockRegistry.registerBlock(id,
            () -> new AnimalPenBlock(properties.get().setId(ResourceKey.create(Registries.BLOCK, id))));

        ANIMAL_PENS.put(woodType, block);
    }


    /**
     * This method registers aquarium block with given id.
     *
     * @param id Id of the block.
     * @param properties Supplier of the block properties.
     * @return Registered aquarium block.
     */
    private static RegistrySupplier<Block> registerAquarium(ResourceLocation id,
        Supplier<BlockBehaviour.Properties> properties)
    {
        RegistrySupplier<Block> block = AnimalPenBlockRegistry.registerBlock(id,
            () -> new AquariumBlock(properties.get().setId(ResourceKey.create(Registries.BLOCK, id))));
        AQUARIUMS.put(id, block);

        return block;
    }


    /**
     * This method registers aviary block with given id.
     *
     * @param id Id of the block.
     * @param properties Supplier of the block properties.
     * @return Registered aviary block.
     */
    private static RegistrySupplier<Block> registerAviary(ResourceLocation id,
        Supplier<BlockBehaviour.Properties> properties)
    {
        RegistrySupplier<Block> block = AnimalPenBlockRegistry.registerBlock(id,
            () -> new AviaryBlock(properties.get().setId(ResourceKey.create(Registries.BLOCK, id))));
        AVIARIES.put(id, block);
        return block;
    }


    /**
     * Registers blocks from an addon. All blocks are registered in the addon mod namespace, see {@link #addonId}.
     *
     * @param modId Id of the mod that owns the addon.
     */
    private record AddonRegistrar(String modId) implements AnimalPenRegistrar
    {
        @Override
        public void registerPen(WoodType woodType, Supplier<BlockBehaviour.Properties> properties)
        {
            ResourceLocation id = this.addonId("animal_pen_", woodType.name());

            if (ANIMAL_PENS.containsKey(woodType))
            {
                AnimalPen.LOGGER.warn("Mod {} tried to register an animal pen for wood type {} that already has one.",
                    this.modId,
                    woodType.name());
            }
            else if (BLOCK_IDS.contains(id))
            {
                AnimalPen.LOGGER.warn("Mod {} tried to register animal pen {} that already exists.",
                    this.modId,
                    id);
            }
            else
            {
                AnimalPenBlockRegistry.registerPen(id, woodType, properties);
            }
        }


        @Override
        public void registerAquarium(String name, Supplier<BlockBehaviour.Properties> properties)
        {
            ResourceLocation id = this.addonId("aquarium_", name);

            if (BLOCK_IDS.contains(id))
            {
                AnimalPen.LOGGER.warn("Mod {} tried to register aquarium {} that already exists.",
                    this.modId,
                    id);
            }
            else
            {
                AnimalPenBlockRegistry.registerAquarium(id, properties);
            }
        }


        @Override
        public void registerAviary(String name, Supplier<BlockBehaviour.Properties> properties)
        {
            ResourceLocation id = this.addonId("aviary_", name);

            if (BLOCK_IDS.contains(id))
            {
                AnimalPen.LOGGER.warn("Mod {} tried to register aviary {} that already exists.",
                    this.modId,
                    id);
            }
            else
            {
                AnimalPenBlockRegistry.registerAviary(id, properties);
            }
        }


        /**
         * Returns block id for an addon block: `<modid>:<prefix><name>`. A namespace in the name is dropped,
         * so `othermod:redwood` gives `<modid>:<prefix>redwood`.
         *
         * @param prefix Block type prefix.
         * @param name Name given by the addon.
         * @return Block id.
         */
        @NotNull
        private ResourceLocation addonId(String prefix, @NotNull String name)
        {
            String lowerName = name.toLowerCase();
            String path = lowerName.substring(lowerName.indexOf(':') + 1);

            return ResourceLocation.fromNamespaceAndPath(this.modId, prefix + path);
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
     * Ids of all blocks registered by Animal Pen, including addon blocks.
     */
    private static final Set<ResourceLocation> BLOCK_IDS = new HashSet<>();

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
     * The map that links block id to all aquariums.
     */
    public static final Map<ResourceLocation, RegistrySupplier<Block>> AQUARIUMS = new LinkedHashMap<>();

    /**
     * The map that links block id to all aviaries, except copper aviaries.
     */
    public static final Map<ResourceLocation, RegistrySupplier<Block>> AVIARIES = new LinkedHashMap<>();


// ---------------------------------------------------------------------
// Section: Block Registry
// ---------------------------------------------------------------------


    public static final RegistrySupplier<Block> AQUARIUM = AnimalPenBlockRegistry.registerAquarium(
        AnimalPen.resourceOf("aquarium_block"),
        () -> BlockBehaviour.Properties.ofFullCopy(Blocks.LOOM).
            strength(1.0f).
            sound(SoundType.GLASS).
            noOcclusion()
    );

    public static final RegistrySupplier<Block> AVIARY = AnimalPenBlockRegistry.registerAviary(
        AnimalPen.resourceOf("aviary"),
        () -> BlockBehaviour.Properties.ofFullCopy(Blocks.LOOM).
            strength(1.0f).
            sound(SoundType.METAL).
            noOcclusion()
    );


    public static final RegistrySupplier<Block> GOLD_AVIARY = AnimalPenBlockRegistry.registerAviary(
        AnimalPen.resourceOf("gold_aviary"),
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
        for (PlatformHelper.Addon addon : AnimalPen.getAddons())
        {
            addon.addon().register(new AddonRegistrar(addon.modId()));
        }
    }
}
