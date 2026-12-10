package lv.id.bonne.animalpen.data.saveddata;


import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.items.component.StoredMobVariantKey;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;


/**
 * This class manages animal pen data accessing, storing and deleting.
 * All data is stored in overworld data storage, so cages keep their variants between dimensions.
 */
public class IndividualPenStorage extends SavedData
{
    private final UUID penId;
    private ListTag variants;

    public IndividualPenStorage(UUID penId)
    {
        this.penId = penId;
        this.variants = new ListTag();
    }

    private IndividualPenStorage(UUID penId, ListTag variants)
    {
        this.penId = penId;
        this.variants = variants;
    }

    public ListTag getVariants()
    {
        return this.variants;
    }

    public void setVariants(List<CompoundTag> variants)
    {
        ListTag tag = new ListTag();
        variants.forEach(variant -> tag.add(variant.copy()));
        this.variants = tag;
        this.setDirty();
    }

    public static String storageKey(UUID penId)
    {
        return "animal_pens/" + penId;
    }

    public static IndividualPenStorage getOrCreate(ServerLevel level, UUID penId)
    {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(type(penId));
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
            getDataStorage().get(IndividualPenStorage.type(penId));

        if (storage != null)
        {
            // Prevent file from saving.
            storage.variants = new ListTag();
            storage.setDirty(false);
        }
    }

    private static SavedDataType<IndividualPenStorage> type(UUID penId)
    {
        return new SavedDataType<>(
            storageKey(penId),
            context -> new IndividualPenStorage(penId),
            context -> CODEC(penId),
            DataFixTypes.LEVEL
        );
    }

    static List<CompoundTag> toList(ListTag listTag)
    {
        List<CompoundTag> converted = new ArrayList<>(listTag.size());
        listTag.forEach(tag -> converted.add((CompoundTag) tag));
        return converted;
    }


    private static Codec<IndividualPenStorage> CODEC(UUID penId)
    {
        return RecordCodecBuilder.create(instance -> instance.group(
            CompoundTag.CODEC.listOf()
                .fieldOf("Variants")
                .forGetter(storage -> toList(storage.getVariants()))
        ).apply(instance, variants -> {
            ListTag listTag = new ListTag();
            listTag.addAll(variants);

            return new IndividualPenStorage(penId, listTag);
        }));
    }
}
