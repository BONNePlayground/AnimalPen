//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.util;


import java.util.ArrayList;
import java.util.List;

import lv.id.bonne.animalpen.interaction.condition.ConditionEntry;
import lv.id.bonne.animalpen.interaction.condition.Operator;
import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import lv.id.bonne.animalpen.interaction.value.Value;
import lv.id.bonne.animalpen.util.AnimalPenCompoundTags;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ShortTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerBlock;


/**
 * Prepares a storage item so an interaction's tag conditions match. A freshly filled storage item has, for example,
 * no bee {@code pollen_level} (honey needs at least 5), one sheep colour (shearing is split per colour) and one
 * mooshroom type without a stew effect (flowers need a brown one, some interactions need an effect). Without this,
 * those interactions could never be matched by changing only the animal count.
 */
public final class InteractionSetup
{
    private InteractionSetup()
    {
    }


    /**
     * Writes values that satisfy the interaction's data conditions ({@code animal_data}) and mob conditions
     * ({@code animal}), both from its conditions and requirements. Other conditions are left alone.
     *
     * @param storageTag the tag of the storage item (cage, container, bird catcher); changed in place
     * @param interaction the interaction to prepare for
     */
    public static void applyConditions(CompoundTag storageTag, AnimalInteraction interaction)
    {
        CompoundTag animalData = storageTag.getCompoundOrEmpty(AnimalPenCompoundTags.TAG_ANIMAL_DATA);
        CompoundTag animal = storageTag.getCompoundOrEmpty(AnimalPenCompoundTags.TAG_ANIMAL);

        List<ConditionEntry> all = new ArrayList<>(interaction.requirements());
        all.addAll(interaction.conditions());

        for (ConditionEntry condition : all)
        {
            if (condition instanceof ConditionEntry.PropertiesCondition properties)
            {
                satisfy(animalData, properties.key(), properties.operator(), properties.value());
            }
            else if (condition instanceof ConditionEntry.MobCondition mob)
            {
                satisfy(animal, mob.key(), mob.operator(), mob.value());
            }
        }

        // getCompoundOrEmpty returns a detached tag when the key is missing, so put both back.
        storageTag.put(AnimalPenCompoundTags.TAG_ANIMAL_DATA, animalData);

        if (storageTag.getCompound(AnimalPenCompoundTags.TAG_ANIMAL).isPresent() || !animal.isEmpty())
        {
            storageTag.put(AnimalPenCompoundTags.TAG_ANIMAL, animal);
        }
    }


    /**
     * Changes the tag so that {@code tag[key] operator value} holds.
     */
    private static void satisfy(CompoundTag tag, String key, Operator operator, Value value)
    {
        if (operator == Operator.HAS)
        {
            if (!value.getAsBoolean())
            {
                tag.remove(key);
            }
            else if (key.equals(PenFixture.MOOSHROOM_STEW_EFFECTS))
            {
                // Mooshroom loads this as a list of effect entries, so it must be a real one.
                tag.put(key, PenFixture.stewEffects((FlowerBlock) Blocks.DANDELION));
            }
            else if (!tag.contains(key))
            {
                // Any value makes the key present.
                tag.putByte(key, (byte) 1);
            }
        }
        else if (operator == Operator.MATCH)
        {
            tag.putString(key, value.getAsString());
        }
        else
        {
            Long number = satisfyingNumber(operator, value);

            if (number != null)
            {
                putNumber(tag, key, number);
            }
        }
    }


    /**
     * Returns a number for which the comparison holds, or null if the value is not a number.
     */
    private static Long satisfyingNumber(Operator operator, Value value)
    {
        Long result;

        try
        {
            long limit = value.getAsLong();

            result = switch (operator)
            {
                case EQ, GTE, LTE -> limit;
                case GT, NE -> limit + 1;
                case LT -> Math.max(0, limit - 1);
                default -> null;
            };
        }
        catch (RuntimeException exception)
        {
            // Not a number: nothing to prepare.
            result = null;
        }

        return result;
    }


    /**
     * Stores the number with the tag type the key already has (sheep Color is a byte), otherwise as int, the type
     * counters like pollen level are written with.
     */
    private static void putNumber(CompoundTag tag, String key, long value)
    {
        Tag existing = tag.get(key);

        if (existing instanceof ByteTag)
        {
            tag.putByte(key, (byte) value);
        }
        else if (existing instanceof ShortTag)
        {
            tag.putShort(key, (short) value);
        }
        else if (existing instanceof LongTag || value < Integer.MIN_VALUE || value > Integer.MAX_VALUE)
        {
            tag.putLong(key, value);
        }
        else
        {
            tag.put(key, IntTag.valueOf((int) value));
        }
    }
}
