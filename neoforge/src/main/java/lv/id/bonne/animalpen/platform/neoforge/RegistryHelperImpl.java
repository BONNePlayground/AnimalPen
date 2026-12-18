package lv.id.bonne.animalpen.platform.neoforge;


import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.platform.services.IRegistryHelper;
import lv.id.bonne.animalpen.processing.function.wrapper.EntityFunctionEntry;
import lv.id.bonne.animalpen.registries.AnimalPenRegistry;
import net.minecraft.advancements.triggers.CriterionTrigger;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.RegistryBuilder;


public class RegistryHelperImpl implements IRegistryHelper
{
    @Override
    public <T extends Block> Supplier<T> registerBlock(Identifier name, Supplier<T> supplier)
    {
        return RegistryHelperImpl.getRegister(BLOCKS, Registries.BLOCK, name.getNamespace()).
            register(name.getPath(), supplier);
    }


    @Override
    public <T extends Item> Supplier<T> registerItem(Identifier name, Supplier<T> supplier)
    {
        return RegistryHelperImpl.getRegister(ITEMS, Registries.ITEM, name.getNamespace()).
            register(name.getPath(), supplier);
    }


    @Override
    public <T extends BlockEntity> Supplier<BlockEntityType<T>> registerBlockEntityType(Identifier name,
        Supplier<BlockEntityType<T>> supplier)
    {
        return BLOCK_ENTITY_TYPES.register(name.getPath(), supplier);
    }


    @Override
    public <T extends EntityFunctionEntry> Supplier<T> registerFunction(Identifier name, Supplier<T> supplier)
    {
        return ENTITY_FUNCTIONS.register(name.getPath(), supplier);
    }


    @Override
    public <T extends DataComponentType<?>> Supplier<T> registerDataComponent(Identifier name, Supplier<T> supplier)
    {
        return DATA_COMPONENTS.register(name.getPath(), supplier);
    }


    @Override
    public <T extends CriterionTrigger<?>> Supplier<T> registerTrigger(Identifier name, Supplier<T> supplier)
    {
        return CRITERION_TRIGGERS.register(name.getPath(), supplier);
    }


    @Override
    public <T extends CreativeModeTab> Supplier<T> registerCreativeTab(Identifier name, Supplier<T> supplier)
    {
        return CREATIVE_MODE_TABS.register(name.getPath(), supplier);
    }


    @Override
    public EntityFunctionEntry getFunctionValue(Identifier id)
    {
        return AnimalPenRegistry.ENTITY_FUNCTIONS.getValue(id);
    }


    @Override
    public Identifier getFunctionKey(EntityFunctionEntry entry)
    {
        return AnimalPenRegistry.ENTITY_FUNCTIONS.getKey(entry);
    }


    @Override
    public List<Item> getRegisterItems()
    {
        return ITEMS.values().stream().
            flatMap(register -> register.getEntries().stream()).
            <Item>map(DeferredHolder::get).
            toList();
    }


    @Override
    public <T> Registry<T> createRegistry(ResourceKey<Registry<T>> registryKey)
    {
        return new RegistryBuilder<>(registryKey).
            sync(true).
            maxId(256).
            create();
    }


    /**
     * Returns the register for the given namespace and creates it on first use. Addons register their blocks
     * and items in their own namespace, so each namespace needs its own DeferredRegister. A register created
     * after {@link #init(IEventBus)} is added to the mod bus right away.
     * @param registers The registers by namespace.
     * @param registryKey The registry key.
     * @param namespace The namespace of the registered id.
     * @return The register for the namespace.
     */
    private static <T> DeferredRegister<T> getRegister(Map<String, DeferredRegister<T>> registers,
        ResourceKey<? extends Registry<T>> registryKey,
        String namespace)
    {
        return registers.computeIfAbsent(namespace, key ->
        {
            DeferredRegister<T> register = DeferredRegister.create(registryKey, key);

            if (modBus != null)
            {
                register.register(modBus);
            }

            return register;
        });
    }


    public static void init(IEventBus bus)
    {
        modBus = bus;

        BLOCKS.values().forEach(register -> register.register(bus));
        ITEMS.values().forEach(register -> register.register(bus));
        BLOCK_ENTITY_TYPES.register(bus);
        DATA_COMPONENTS.register(bus);
        CRITERION_TRIGGERS.register(bus);
        CREATIVE_MODE_TABS.register(bus);
        ENTITY_FUNCTIONS.register(bus);
    }

    public static final DeferredRegister<EntityFunctionEntry> ENTITY_FUNCTIONS =
        DeferredRegister.create(AnimalPenRegistry.ENTITY_FUNCTIONS, AnimalPen.MOD_ID);

    /**
     * Block registers by namespace.
     */
    private static final Map<String, DeferredRegister<Block>> BLOCKS = new LinkedHashMap<>();

    /**
     * Item registers by namespace.
     */
    private static final Map<String, DeferredRegister<Item>> ITEMS = new LinkedHashMap<>();

    /**
     * The mod event bus, set in init.
     */
    private static IEventBus modBus;

    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AnimalPen.MOD_ID);

    private static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
        DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, AnimalPen.MOD_ID);

    private static final DeferredRegister<CriterionTrigger<?>> CRITERION_TRIGGERS =
        DeferredRegister.create(Registries.TRIGGER_TYPE, AnimalPen.MOD_ID);

    private static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AnimalPen.MOD_ID);
}