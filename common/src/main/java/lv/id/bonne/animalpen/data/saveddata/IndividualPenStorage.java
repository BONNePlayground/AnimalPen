package lv.id.bonne.animalpen.data.saveddata;


import java.io.File;
import java.util.List;
import java.util.UUID;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.items.component.StoredMobVariantKey;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;


/**
 * This class manages animal pen data accessing, storing and deleting.
 * All data is stored in overworld data storage, so cages keep their variants between dimensions.
 */
public class IndividualPenStorage extends SavedData
{
    public IndividualPenStorage(UUID penId)
    {
        this.penId = penId;
        this.variants = new ListTag();
    }

// -------------------------------------------------------------------------
// Factory
// -------------------------------------------------------------------------


    public ListTag getVariants()
    {
        return this.variants;
    }

// -------------------------------------------------------------------------
// Public API
// -------------------------------------------------------------------------


    public void setVariants(List<CompoundTag> variants)
    {
        ListTag tag = new ListTag();
        variants.forEach(variant -> tag.add(variant.copy()));
        this.variants = tag;
        this.setDirty();
    }


    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider)
    {
        tag.put("Variants", this.variants);
        return tag;
    }


// -------------------------------------------------------------------------
// WorldSavedData contract
// -------------------------------------------------------------------------


    public static String storageKey(UUID penId)
    {
        return "animal_pens/" + penId;
    }


// -------------------------------------------------------------------------
// Internals
// -------------------------------------------------------------------------


    public static IndividualPenStorage getOrCreate(ServerLevel level, UUID penId)
    {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            factory(penId),
            storageKey(penId)
        );
    }


    private static SavedData.Factory<IndividualPenStorage> factory(UUID penId)
    {
        return new SavedData.Factory<>(
            () -> new IndividualPenStorage(penId),
            (tag, provider) -> load(tag, penId),
            DataFixTypes.LEVEL
        );
    }


    private static IndividualPenStorage load(CompoundTag tag, UUID penId)
    {
        IndividualPenStorage storage = new IndividualPenStorage(penId);
        storage.variants = tag.getList("Variants", Tag.TAG_COMPOUND);
        return storage;
    }


    public static void delete(ServerLevel serverLevel, StoredMobVariantKey variantKey)
    {
        if (variantKey != null && variantKey.key() != null)
        {
            IndividualPenStorage.delete(serverLevel, variantKey.key());
        }
    }


    public static void delete(ServerLevel level, UUID penId)
    {
        File file = level.getServer().
            getWorldPath(LevelResource.ROOT).
            resolve("data").
            resolve(IndividualPenStorage.storageKey(penId) + ".dat").
            toFile();

        if (file.exists() && !file.delete())
        {
            AnimalPen.LOGGER.warn("Could not delete pen data file for {}", penId);
        }

        IndividualPenStorage storage = level.getServer().overworld().
            getDataStorage().get(IndividualPenStorage.factory(penId),
                IndividualPenStorage.storageKey(penId));

        if (storage != null)
        {
            // Prevent file from saving.
            storage.variants = new ListTag();
            storage.setDirty(false);
        }
    }


    private final UUID penId;

    private ListTag variants;
}
