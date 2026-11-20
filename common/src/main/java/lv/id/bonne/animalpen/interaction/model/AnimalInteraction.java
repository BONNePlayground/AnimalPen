package lv.id.bonne.animalpen.interaction.model;


import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.interaction.condition.ConditionEntry;
import lv.id.bonne.animalpen.interaction.cooldown.CooldownEntry;
import lv.id.bonne.animalpen.interaction.function.FunctionKey;
import lv.id.bonne.animalpen.interaction.ingredient.ConsumerEntry;
import lv.id.bonne.animalpen.interaction.ingredient.CustomIngredient;
import lv.id.bonne.animalpen.interaction.loot.LootEntry;
import lv.id.bonne.animalpen.interaction.textentry.TextEntry;
import lv.id.bonne.animalpen.items.component.StoredMobData;
import lv.id.bonne.animalpen.registries.AnimalPenDataComponentRegistry;
import lv.id.bonne.animalpen.util.CustomCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;


/**
 * This class stores interaction properties that can be done to the entity.
 *
 * @param id - the ID of interaction. Used for detecting pending `cooldown`
 * @param ingredient - the ingredient that performs interaction
 * @param conditions - the list of conditions for this interaction to be possible to act
 * @param requirements - the list of conditions for this interaction to exist for the mob. If they fail, interaction is
 * fully ignored, including its text lines
 * @param lootEntry - the loot entry content
 * @param even - the indication if operation will be performed on even number of entities or all
 * @param cooldown - the cooldown options that will be added after interaction is performed.
 * @param textLines - the description text that will be added by this interaction
 * @param runFunctions - the list of functions that be run when interaction is performed
 * @param finishFunctions - the list of functions that will be run after cooldown of interaction finishes
 * @param sound - the sound that will be played when interaction is performed
 * @param redstoneSignal - the bit index of redstone signal that is affected by current interaction
 * @param ordering - the order in which interactions are processed and displayed. Lower values goes first
 */
public record AnimalInteraction(@NotNull String id,
                                @NotNull CustomIngredient ingredient,
                                @NotNull List<ConditionEntry> conditions,
                                @NotNull List<ConditionEntry> requirements,
                                boolean even,
                                @Nullable ConsumerEntry consumer,
                                @Nullable LootEntry lootEntry,
                                @Nullable CooldownEntry cooldown,
                                @NotNull List<TextEntry> textLines,
                                @NotNull List<FunctionKey> runFunctions,
                                @NotNull List<FunctionKey> finishFunctions,
                                @Nullable ResourceLocation sound,
                                int redstoneSignal,
                                int ordering)
{
    /**
     * This method checks if this interaction matches all conditions defined for it to operate.
     *
     * @param dataHolder The data holder of stored animal
     * @param pen The block entity where animal is stored
     * @return {@code true} if all conditions allows to run interaction, {@code false} otherwise
     */
    public boolean matchAllConditions(DataComponentHolder dataHolder, AbstractAnimalPenBlockEntity pen)
    {
        // Interactions that remove animals must always respect protected amount.
        return this.respectsProtection(pen.getAnimalCount(), pen.getProtectedAmount()) &&
            this.conditions().stream().allMatch(condition -> condition.matchCondition(dataHolder, pen));
    }


    /**
     * This method checks if this interaction applies to the mob at all. Unlike conditions, failed requirements
     * does not trigger `NOT_MATCH` text lines, as interaction is treated as missing.
     *
     * @param dataHolder The data holder of stored animal
     * @param pen The block entity where animal is stored
     * @return {@code true} if all requirements are matched, {@code false} otherwise
     */
    public boolean matchRequirements(DataComponentHolder dataHolder, AbstractAnimalPenBlockEntity pen)
    {
        return this.requirements().stream().allMatch(condition -> condition.matchCondition(dataHolder, pen));
    }


    /**
     * This method returns how many animals are removed from pen by this interaction functions.
     *
     * @return The amount of removed animals.
     */
    public long removedAnimals()
    {
        return this.runFunctions().stream().mapToLong(function -> function.id().removedAnimals()).sum();
    }


    /**
     * This method checks if interaction does not reduce animal count below protected amount.
     *
     * @param animalCount The current animal count.
     * @param protectedAmount The protected amount in pen.
     * @return {@code true} if interaction can be performed, {@code false} otherwise
     */
    private boolean respectsProtection(long animalCount, long protectedAmount)
    {
        long removed = this.removedAnimals();
        return removed == 0 || animalCount - removed >= protectedAmount;
    }


    /**
     * This method normalizes mob count if `even` is toggled.
     *
     * @param mobCount the input animal count
     * @return normalized animal count value
     */
    public long normalizeMobCount(long mobCount)
    {
        if (this.even && (mobCount & 1) == 1)
        {
            return mobCount - 1;
        }

        return mobCount;
    }


    /**
     * This method applies cooldown into mobNBT.
     *
     * @param mobNBT The NBT data where information is stored
     * @param mobCount The mob count for cooldown calculations
     * @return {@code true} if cooldown was applied, {@code false} otherwise
     */
    public boolean applyCooldown(ItemStack mobNBT, long mobCount)
    {
        if (this.cooldown == null)
        {
            return false;
        }

        StoredMobData storedMobData = mobNBT.get(AnimalPenDataComponentRegistry.MOB_DATA_COMPONENT.get());

        if (storedMobData == null)
        {
            return false;
        }

        Map<String, Long> cooldowns = new HashMap<>(storedMobData.cooldowns());
        cooldowns.put(this.id, this.cooldown.calculateCooldown(mobCount));

        // Need to put if it was missing before.
        mobNBT.set(AnimalPenDataComponentRegistry.MOB_DATA_COMPONENT.get(),
            StoredMobData.of(storedMobData.animalCount(), storedMobData.properties(), cooldowns));

        return true;
    }


    /**
     * This method triggers all functions invoked by player entity.
     *
     * @param player The player who triggers interaction
     * @param interactionHand The interaction hand
     * @param consumedItem The consumed item
     * @param consumedAmount The amount of consumed items
     * @param mob The mob that is interacted with
     * @param componentHolder The data component holder of mob
     * @param position The position of interaction
     * @return {@code true} if functions modified data, {@code false} otherwise.
     */
    public boolean triggerFunctions(@NotNull ServerPlayer player,
        InteractionHand interactionHand,
        ItemStack consumedItem,
        int consumedAmount,
        @NotNull Mob mob,
        @NotNull ItemStack componentHolder,
        @NotNull BlockPos position)
    {
        boolean dataUpdate = false;

        for (FunctionKey function : this.runFunctions)
        {
            dataUpdate |= function.id().interactPlayer(player,
                interactionHand,
                consumedItem,
                consumedAmount,
                mob,
                componentHolder,
                position,
                function.key(),
                function.value());
        }

        return dataUpdate;
    }


    /**
     * This method triggers all functions invoked by dispenser type block.
     *
     * @param level The level where interaction is triggered
     * @param container The container of block which interacted
     * @param consumedItem The consumed item
     * @param consumedAmount The amount of consumed items
     * @param mob The mob that is interacted with
     * @param componentHolder The data component holder of mob
     * @param position The position of interaction
     * @return {@code true} if functions modified data, {@code false} otherwise.
     */
    public boolean triggerFunctions(ServerLevel level,
        Container container,
        int index,
        ItemStack consumedItem,
        int consumedAmount,
        Mob mob,
        @NotNull ItemStack componentHolder,
        BlockPos position)
    {
        boolean dataUpdate = false;

        for (FunctionKey function : this.runFunctions)
        {
            dataUpdate |= function.id().interactDispenser(level,
                container,
                index,
                consumedItem,
                consumedAmount,
                mob,
                componentHolder,
                position,
                function.key(),
                function.value());
        }

        return dataUpdate;
    }


    /**
     * This codec allows to read AnimalInteraction from JSON.
     */
    public static final Codec<AnimalInteraction> CODEC =
        RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(a -> a.id),
            CustomIngredient.CODEC.optionalFieldOf("items", CustomIngredient.EMPTY)
                .forGetter(a -> a.ingredient),
            CustomCodec.strictOptionalListField("conditions", ConditionEntry.CODEC)
                .forGetter(a -> a.conditions),
            CustomCodec.strictOptionalListField("requirements", ConditionEntry.CODEC)
                .forGetter(a -> a.requirements),
            Codec.BOOL.optionalFieldOf("even_entity_count", false)
                .forGetter(a -> a.even),
            ConsumerEntry.CODEC.optionalFieldOf("consumer", new ConsumerEntry.Interact())
                .forGetter(a -> a.consumer),
            LootEntry.CODEC.optionalFieldOf("loot")
                .forGetter(a -> Optional.ofNullable(a.lootEntry)),
            CooldownEntry.CODEC.optionalFieldOf("cooldown")
                .forGetter(a -> Optional.ofNullable(a.cooldown)),
            CustomCodec.strictOptionalListField("text_lines", TextEntry.CODEC)
                .forGetter(a -> a.textLines),
            CustomCodec.strictOptionalListField("run_functions", FunctionKey.CODEC)
                .forGetter(a -> a.runFunctions),
            CustomCodec.strictOptionalListField("finish_functions", FunctionKey.CODEC)
                .forGetter(a -> a.finishFunctions),
            ResourceLocation.CODEC.optionalFieldOf("sound")
                .forGetter(a -> Optional.ofNullable(a.sound)),
            Codec.INT.optionalFieldOf("redstone_signal", 0)
                .forGetter(a -> a.redstoneSignal),
            Codec.INT.optionalFieldOf("ordering", 0)
                .forGetter(a -> a.ordering)
        ).apply(instance, (id, ingredient, conditions, requirements,
            even, consumer, lootEntry,
            cooldown, textLines, runFunctions, finishFunctions,
            sound, redstoneSignal, ordering) -> new AnimalInteraction(
                id,
                ingredient,
                conditions,
                requirements,
                even,
                consumer,
                lootEntry.orElse(null),
                cooldown.orElse(null),
                textLines,
                runFunctions,
                finishFunctions,
                sound.orElse(null),
                redstoneSignal,
                ordering)));

    /**
     * This codec is used to send AnimalInteractions over network.
     */
    public static final Codec<AnimalInteraction> STREAM_CODEC =
        RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(a -> a.id),
            CustomIngredient.STREAM_CODEC.optionalFieldOf("items", CustomIngredient.EMPTY)
                .forGetter(a -> a.ingredient),
            CustomCodec.strictOptionalListField("conditions", ConditionEntry.CODEC)
                .forGetter(a -> a.conditions),
            CustomCodec.strictOptionalListField("requirements", ConditionEntry.CODEC)
                .forGetter(a -> a.requirements),
            Codec.BOOL.optionalFieldOf("even_entity_count", false)
                .forGetter(a -> a.even),
            ConsumerEntry.CODEC.optionalFieldOf("consumer", new ConsumerEntry.Interact())
                .forGetter(a -> a.consumer),
            LootEntry.CODEC.optionalFieldOf("loot")
                .forGetter(a -> Optional.ofNullable(a.lootEntry)),
            CooldownEntry.CODEC.optionalFieldOf("cooldown")
                .forGetter(a -> Optional.ofNullable(a.cooldown)),
            CustomCodec.strictOptionalListField("text_lines", TextEntry.STREAM_CODEC)
                .forGetter(a -> a.textLines),
            CustomCodec.strictOptionalListField("run_functions", FunctionKey.CODEC)
                .forGetter(a -> a.runFunctions),
            CustomCodec.strictOptionalListField("finish_functions", FunctionKey.CODEC)
                .forGetter(a -> a.finishFunctions),
            ResourceLocation.CODEC.optionalFieldOf("sound")
                .forGetter(a -> Optional.ofNullable(a.sound)),
            Codec.INT.optionalFieldOf("redstone_signal", 0)
                .forGetter(a -> a.redstoneSignal),
            Codec.INT.optionalFieldOf("ordering", 0)
                .forGetter(a -> a.ordering)
        ).apply(instance, (id, ingredient, conditions, requirements,
            even, consumer, lootEntry,
            cooldown, textLines, runFunctions, finishFunctions,
            sound, redstoneSignal, ordering) -> new AnimalInteraction(
            id,
            ingredient,
            conditions,
            requirements,
            even,
            consumer,
            lootEntry.orElse(null),
            cooldown.orElse(null),
            textLines,
            runFunctions,
            finishFunctions,
            sound.orElse(null),
            redstoneSignal,
            ordering)));
}
