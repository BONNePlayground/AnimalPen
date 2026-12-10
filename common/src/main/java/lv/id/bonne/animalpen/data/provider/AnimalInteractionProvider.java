package lv.id.bonne.animalpen.data.provider;


import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import org.jetbrains.annotations.NotNull;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.data.listener.AnimalInteractionEntry;
import lv.id.bonne.animalpen.interaction.condition.ConditionEntry;
import lv.id.bonne.animalpen.interaction.condition.Operator;
import lv.id.bonne.animalpen.interaction.cooldown.CooldownEntry;
import lv.id.bonne.animalpen.interaction.function.FunctionKey;
import lv.id.bonne.animalpen.interaction.ingredient.ConsumerEntry;
import lv.id.bonne.animalpen.interaction.ingredient.CustomIngredient;
import lv.id.bonne.animalpen.interaction.loot.LootEntry;
import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import lv.id.bonne.animalpen.interaction.model.AnimalInteractionBuilder;
import lv.id.bonne.animalpen.interaction.textentry.TextEntry;
import lv.id.bonne.animalpen.interaction.textentry.TextEntryVisibility;
import lv.id.bonne.animalpen.interaction.value.BoolValue;
import lv.id.bonne.animalpen.interaction.value.IntValue;
import lv.id.bonne.animalpen.interaction.value.StringValue;
import lv.id.bonne.animalpen.registries.AnimalPenFunctionRegistry;
import lv.id.bonne.animalpen.registries.AnimalPenTags;
import lv.id.bonne.animalpen.util.AnimalPenCompoundTags;
import lv.id.bonne.animalpen.util.AnimalPenItemHelper;
import lv.id.bonne.animalpen.util.DataOrderInjection;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.chicken.ChickenSoundVariants;
import net.minecraft.world.entity.animal.cow.CowSoundVariants;
import net.minecraft.world.entity.animal.feline.CatSoundVariants;
import net.minecraft.world.entity.animal.pig.PigSoundVariants;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariants;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;


/**
 * Animal Interaction Data Provider.
 */
public class AnimalInteractionProvider implements DataProvider
{
    public AnimalInteractionProvider(PackOutput generator, CompletableFuture<HolderLookup.Provider> lookupProvider)
    {
        this.pathProvider = generator.createPathProvider(PackOutput.Target.DATA_PACK, "animal_interactions");
        this.registries = lookupProvider;
    }


    @Override
    public CompletableFuture<?> run(CachedOutput cache)
    {
        DataOrderInjection.injectCustomOrder();
        return this.generateData(cache).
            whenComplete(((o, throwable) -> DataOrderInjection.removeCustomOrder()));
    }


    public CompletableFuture<?> generateData(CachedOutput cache)
    {
        return this.registries.thenCompose((provider) ->
        {
            List<CompletableFuture<?>> featureList = new ArrayList<>();

            // Default minecraft animals with custom implementations
            featureList.add(this.generateAxolotl(cache));
            featureList.add(this.generateBee(cache));
            featureList.add(this.generateChicken(cache));
            featureList.add(this.generateCow(cache));
            featureList.add(this.generateGoat(cache));
            featureList.add(this.generateMooshroom(cache));
            featureList.add(this.generateSheep(cache));
            featureList.add(this.generateTurtle(cache));
            featureList.add(this.generateFrog(cache));
            featureList.add(this.generateAllay(cache));
            featureList.add(this.generateSniffer(cache));
            featureList.add(this.generateArmadillo(cache));

            // Fishes
            featureList.add(this.generateFish(cache, EntityType.COD, Items.COD_BUCKET,
                CustomIngredient.of(Items.COD, Items.COOKED_COD, Items.BONE_MEAL)));
            featureList.add(this.generateFish(cache, EntityType.PUFFERFISH, Items.PUFFERFISH_BUCKET,
                CustomIngredient.of(Items.PUFFERFISH, Items.BONE_MEAL)));
            featureList.add(this.generateFish(cache, EntityType.SALMON, Items.SALMON_BUCKET,
                CustomIngredient.of(Items.SALMON, Items.COOKED_SALMON, Items.BONE_MEAL)));
            featureList.add(this.generateFish(cache, EntityType.TROPICAL_FISH, Items.TROPICAL_FISH_BUCKET,
                CustomIngredient.of(Items.TROPICAL_FISH, Items.BONE_MEAL)));
            featureList.add(this.generateFish(cache, EntityType.TADPOLE, Items.TADPOLE_BUCKET,
                CustomIngredient.EMPTY));

            // Only food animals
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.CAT,
                CustomIngredient.of(ItemTags.CAT_FOOD),
                SoundEvents.CAT_SOUNDS.get(CatSoundVariants.SoundSet.CLASSIC).adultSounds().ambientSound().value(),
                PEN_ATTACK_TOOLS,
                CustomIngredient.of(Items.STRING)));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.DOLPHIN,
                CustomIngredient.of(ItemTags.NAUTILUS_FOOD),
                false,
                SoundEvents.DOLPHIN_AMBIENT,
                AQUARIUM_ATTACK_TOOLS,
                CustomIngredient.of(Items.COD, Items.COOKED_COD)));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.FOX,
                CustomIngredient.of(ItemTags.FOX_FOOD),
                SoundEvents.FOX_AMBIENT,
                PEN_ATTACK_TOOLS,
                CustomIngredient.EMPTY));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.GLOW_SQUID,
                CustomIngredient.of(ItemTags.NAUTILUS_FOOD),
                false,
                SoundEvents.GLOW_SQUID_AMBIENT,
                AQUARIUM_ATTACK_TOOLS,
                CustomIngredient.of(Items.GLOW_INK_SAC)));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.HOGLIN,
                CustomIngredient.of(ItemTags.HOGLIN_FOOD),
                SoundEvents.HOGLIN_AMBIENT,
                PEN_ATTACK_TOOLS,
                CustomIngredient.of(Items.PORKCHOP, Items.COOKED_PORKCHOP, Items.LEATHER)));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.LLAMA,
                CustomIngredient.of(ItemTags.LLAMA_FOOD),
                SoundEvents.LLAMA_AMBIENT,
                PEN_ATTACK_TOOLS,
                CustomIngredient.of(Items.LEATHER)));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.OCELOT,
                CustomIngredient.of(ItemTags.OCELOT_FOOD),
                SoundEvents.OCELOT_AMBIENT,
                PEN_ATTACK_TOOLS,
                CustomIngredient.EMPTY));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.PANDA,
                CustomIngredient.of(ItemTags.PANDA_FOOD),
                SoundEvents.PANDA_AMBIENT,
                PEN_ATTACK_TOOLS,
                CustomIngredient.of(Items.BAMBOO)));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.PIG,
                CustomIngredient.of(ItemTags.PIG_FOOD),
                SoundEvents.PIG_SOUNDS.get(PigSoundVariants.SoundSet.CLASSIC).adultSounds().ambientSound().value(),
                PEN_ATTACK_TOOLS,
                CustomIngredient.of(Items.PORKCHOP, Items.COOKED_PORKCHOP)));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.RABBIT,
                CustomIngredient.of(ItemTags.RABBIT_FOOD),
                SoundEvents.RABBIT_AMBIENT,
                PEN_ATTACK_TOOLS,
                CustomIngredient.of(Items.RABBIT, Items.COOKED_RABBIT, Items.RABBIT_HIDE, Items.RABBIT_FOOT)));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.SQUID,
                CustomIngredient.of(ItemTags.NAUTILUS_FOOD),
                false,
                SoundEvents.SQUID_AMBIENT,
                AQUARIUM_ATTACK_TOOLS,
                CustomIngredient.of(Items.INK_SAC)));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.STRIDER,
                CustomIngredient.of(ItemTags.STRIDER_FOOD),
                SoundEvents.STRIDER_AMBIENT,
                PEN_ATTACK_TOOLS,
                CustomIngredient.of(Items.STRING)));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.TRADER_LLAMA,
                CustomIngredient.of(ItemTags.LLAMA_FOOD),
                SoundEvents.LLAMA_AMBIENT,
                PEN_ATTACK_TOOLS,
                CustomIngredient.of(Items.LEATHER)));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.PARROT,
                CustomIngredient.of(ItemTags.PARROT_FOOD),
                SoundEvents.PARROT_AMBIENT,
                AVIARY_ATTACK_TOOLS,
                CustomIngredient.of(Items.FEATHER)));

            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.WOLF,
                CustomIngredient.merge(CustomIngredient.of(ItemTags.WOLF_FOOD)),
                SoundEvents.WOLF_SOUNDS.get(WolfSoundVariants.SoundSet.CLASSIC).adultSounds().ambientSound().value(),
                PEN_ATTACK_TOOLS,
                CustomIngredient.EMPTY));

            CustomIngredient horseFood = CustomIngredient.of(ItemTags.HORSE_FOOD);
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.DONKEY, horseFood,
                SoundEvents.DONKEY_AMBIENT,
                PEN_ATTACK_TOOLS,
                CustomIngredient.of(Items.LEATHER)));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.HORSE, horseFood,
                SoundEvents.HORSE_AMBIENT,
                PEN_ATTACK_TOOLS,
                CustomIngredient.of(Items.LEATHER)));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.MULE, horseFood,
                SoundEvents.MULE_AMBIENT,
                PEN_ATTACK_TOOLS,
                CustomIngredient.of(Items.LEATHER)));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.SKELETON_HORSE, horseFood,
                SoundEvents.SKELETON_HORSE_AMBIENT,
                PEN_ATTACK_TOOLS,
                CustomIngredient.of(Items.BONE)));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.ZOMBIE_HORSE,
                CustomIngredient.of(ItemTags.ZOMBIE_HORSE_FOOD),
                SoundEvents.ZOMBIE_HORSE_AMBIENT,
                PEN_ATTACK_TOOLS,
                CustomIngredient.of(Items.ROTTEN_FLESH)));

            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.CAMEL,
                CustomIngredient.of(ItemTags.CAMEL_FOOD),
                SoundEvents.CAMEL_AMBIENT,
                PEN_ATTACK_TOOLS,
                CustomIngredient.EMPTY));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.CAMEL_HUSK,
                CustomIngredient.of(ItemTags.CAMEL_HUSK_FOOD),
                SoundEvents.CAMEL_HUSK_AMBIENT,
                PEN_ATTACK_TOOLS,
                CustomIngredient.of(Items.ROTTEN_FLESH)));

            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.NAUTILUS,
                CustomIngredient.of(ItemTags.NAUTILUS_FOOD),
                false,
                SoundEvents.NAUTILUS_AMBIENT,
                AQUARIUM_ATTACK_TOOLS,
                CustomIngredient.of(Items.NAUTILUS_SHELL)));
            featureList.add(this.generateWithFoodAndAmbient(cache, EntityType.ZOMBIE_NAUTILUS,
                CustomIngredient.of(ItemTags.NAUTILUS_FOOD),
                false,
                SoundEvents.ZOMBIE_NAUTILUS_AMBIENT,
                AQUARIUM_ATTACK_TOOLS,
                CustomIngredient.of(Items.ROTTEN_FLESH)));

            // Entities with only ambient
            featureList.add(this.generateAmbient(cache, EntityType.BAT, SoundEvents.BAT_AMBIENT,
                AVIARY_ATTACK_TOOLS,
                CustomIngredient.EMPTY));
            featureList.add(this.generateAmbient(cache, EntityType.POLAR_BEAR, SoundEvents.POLAR_BEAR_AMBIENT,
                PEN_ATTACK_TOOLS,
                CustomIngredient.of(Items.COD, Items.COOKED_COD, Items.SALMON, Items.COOKED_SALMON)));
            featureList.add(this.generateAmbient(cache, EntityType.HAPPY_GHAST, SoundEvents.HAPPY_GHAST_AMBIENT,
                AVIARY_ATTACK_TOOLS,
                CustomIngredient.EMPTY));

            return CompletableFuture.allOf(featureList.toArray(CompletableFuture[]::new));
        });
    }


    @Override
    @NotNull
    public String getName()
    {
        return "Animal Interactions";
    }


// ---------------------------------------------------------------------
// Section: Generators
// ---------------------------------------------------------------------


    public List<AnimalInteraction> generateFood(CustomIngredient food, FunctionKey... finishFunctions)
    {
        return this.generateFood(food, true, finishFunctions);
    }


    public List<AnimalInteraction> generateFood(CustomIngredient food, boolean stackLimit, FunctionKey... finishFunctions)
    {
        return this.generateFood(food, stackLimit, Collections.emptyList(), finishFunctions);
    }


    public List<AnimalInteraction> generateFood(CustomIngredient food, boolean stackLimit, List<TextEntry> textLines, FunctionKey... finishFunctions)
    {
        AnimalInteractionBuilder feeding = AnimalInteractionBuilder.create("feeding").
            ingredient(food).
            even(true).
            consume(new ConsumerEntry.Consume(stackLimit)).
            conditions(new ConditionEntry.AmountCondition(Operator.GTE, 2)).
            conditions(new ConditionEntry.AmountCondition(Operator.LT, -1)).
            runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.FEEDING.get())).
            finishFunctions(finishFunctions).
            cooldown(new CooldownEntry.Linear(1160, 20, 6000)).
            textLines(TextEntry.ready("display.animal_pen.food_ready", food)).
            textLines(TextEntry.cooldown("display.animal_pen.food_cooldown", food)).
            redstoneBit(1).
            ordering(ORDER_FEEDING);

        textLines.forEach(feeding::textLines);

        return List.of(feeding.build(),
            AnimalInteractionBuilder.create("feeding_not_enough").
                conditions(new ConditionEntry.AmountCondition(Operator.LT, 2)).
                textLines(new TextEntry("",
                    "display.animal_pen.requires_food",
                    food,
                    food,
                    TextEntryVisibility.ON_MATCH,
                    "2")).
                ordering(ORDER_FEEDING).
                build(),
            AnimalInteractionBuilder.create("feeding_max_reached").
                conditions(new ConditionEntry.AmountCondition(Operator.GTE, -1)).
                textLines(new TextEntry("",
                    "display.animal_pen.reached_max",
                    food,
                    food,
                    TextEntryVisibility.ON_MATCH)).
                ordering(ORDER_FEEDING).
                build()
        );
    }


    public AnimalInteraction generateAmbientSound(SoundEvent soundEvent)
    {
        return AnimalInteractionBuilder.create("ambient").
            sound(BuiltInRegistries.SOUND_EVENT.getKey(soundEvent)).
            cooldown(new CooldownEntry.Randomized(1200, 6000)).
            ordering(ORDER_AMBIENT).
            build();
    }


    public AnimalInteraction generateBucketable(Item bucketItem, Item resultItem, int redstoneSignal)
    {
        return AnimalInteractionBuilder.create("bucketable_pickup").
            ingredient(CustomIngredient.of(bucketItem)).
            runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.BUCKETABLE_PICKUP.get())).
            redstoneBit(redstoneSignal).
            textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(resultItem))).
            textLines(new TextEntry("display.animal_pen.protected",
                "display.animal_pen.full_protected",
                CustomIngredient.of(bucketItem),
                CustomIngredient.of(resultItem),
                TextEntryVisibility.NOT_MATCH)).
            ordering(ORDER_PRODUCE).
            build();
    }


    /**
     * This method generates display only interaction that informs if animal can be attacked to get loot.
     * It does not have ingredient or functions, so it is never performed.
     */
    public AnimalInteraction generateAttackTextDisplays(CustomIngredient attackTools,
        CustomIngredient drops,
        ConditionEntry... requirements)
    {
        AnimalInteractionBuilder attack = AnimalInteractionBuilder.create("attack").
            requirements(List.of(requirements)).
            ordering(ORDER_ATTACK).
            conditions(new ConditionEntry.ProtectionCondition()).
            textLines(new TextEntry("display.animal_pen.protected",
                "display.animal_pen.full_protected",
                attackTools,
                CustomIngredient.EMPTY,
                TextEntryVisibility.NOT_MATCH));

        if (drops.isEmpty())
        {
            attack.textLines(new TextEntry("display.animal_pen.attack",
                "display.animal_pen.full_attack_empty",
                attackTools,
                drops,
                TextEntryVisibility.READY));
        }
        else
        {
            attack.textLines(new TextEntry("display.animal_pen.attack",
                "display.animal_pen.full_attack",
                attackTools,
                drops,
                TextEntryVisibility.READY));
        }

        return attack.build();
    }


// ---------------------------------------------------------------------
// Section: Modded generators
// ---------------------------------------------------------------------


    @Deprecated
    public CompletableFuture<?> generateWithInteractions(CachedOutput cache,
        EntityType<?> entityType,
        List<AnimalInteraction> interactions,
        String... mods)
    {
        List<CompletableFuture<?>> futures = new ArrayList<>();

        futures.add(this.generateInteractionsPerEntityName(cache, entityType, interactions, mods));

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }


    /**
     * This method generates all given interactions in single `<entity>.json` file.
     */
    public CompletableFuture<?> generateInteractionsPerEntityName(CachedOutput cache,
        EntityType<?> entityType,
        List<AnimalInteraction> interactions,
        String... mods)
    {
        JsonElement json = AnimalInteractionEntry.CODEC.
            encodeStart(JsonOps.INSTANCE, new AnimalInteractionEntry(Optional.of(entityType.builtInRegistryHolder().key()),
                Arrays.stream(mods).toList(),
                interactions)).
            getOrThrow();

        Path file = this.pathProvider.json(entityType.builtInRegistryHolder().key());

        return DataProvider.saveStable(cache, json, file);
    }


    /**
     * This method generates given interactions in `<entity>/<interactionName>.json` file. It allows to split entity
     * interactions into multiple files, f.e. `cow/feeding.json` and `cow/milk.json`.
     */
    public CompletableFuture<?> generateInteractionsPerInteractionName(CachedOutput cache,
        EntityType<?> entityType,
        String interactionName,
        List<AnimalInteraction> interactions,
        String... mods)
    {
        JsonElement json = AnimalInteractionEntry.CODEC.
            encodeStart(JsonOps.INSTANCE, new AnimalInteractionEntry(Optional.of(entityType.builtInRegistryHolder().key()),
                Arrays.stream(mods).toList(),
                interactions)).
            getOrThrow();

        Identifier entityId = entityType.builtInRegistryHolder().key().identifier();
        Path file = this.pathProvider.json(
            Identifier.fromNamespaceAndPath(entityId.getNamespace(), entityId.getPath() + "/" + interactionName));

        return DataProvider.saveStable(cache, json, file);
    }


// ---------------------------------------------------------------------
// Section: Private constructors
// ---------------------------------------------------------------------


    private CompletableFuture<?> generateAmbient(CachedOutput cache,
        EntityType<?> entityType,
        SoundEvent soundEvent,
        CustomIngredient attackTools,
        CustomIngredient attackDrops)
    {
        List<CompletableFuture<?>> futures = new ArrayList<>();

        futures.add(this.generateInteractionsPerInteractionName(cache, entityType, "attack",
            List.of(this.generateAttackTextDisplays(attackTools, attackDrops))));
        futures.add(this.generateInteractionsPerInteractionName(cache, entityType, "ambient",
            List.of(this.generateAmbientSound(soundEvent))));

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }


    private CompletableFuture<?> generateWithFoodAndAmbient(CachedOutput cache,
        EntityType<?> entityType,
        CustomIngredient foodItem,
        SoundEvent soundEvent,
        CustomIngredient attackTools,
        CustomIngredient attackDrops)
    {
        return this.generateWithFoodAndAmbient(cache, entityType, foodItem, true, soundEvent, attackTools, attackDrops);
    }


    private CompletableFuture<?> generateWithFoodAndAmbient(CachedOutput cache,
        EntityType<?> entityType,
        CustomIngredient foodItem,
        boolean withStackLimit,
        SoundEvent soundEvent,
        CustomIngredient attackTools,
        CustomIngredient attackDrops)
    {
        List<CompletableFuture<?>> futures = new ArrayList<>();

        futures.add(this.generateInteractionsPerInteractionName(cache,
            entityType,
            "feeding",
            this.generateFood(foodItem, withStackLimit)));
        futures.add(this.generateAmbient(cache, entityType, soundEvent, attackTools, attackDrops));

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }


    private CompletableFuture<?> generateAxolotl(CachedOutput cache)
    {
        List<CompletableFuture<?>> futures = new ArrayList<>();

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.AXOLOTL, "feeding",
            this.generateFood(CustomIngredient.of(ItemTags.AXOLOTL_FOOD), false)));
        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.AXOLOTL, "bucket",
            List.of(this.generateBucketable(Items.WATER_BUCKET, Items.AXOLOTL_BUCKET, 2))));
        futures.add(this.generateAmbient(cache, EntityType.AXOLOTL, SoundEvents.AXOLOTL_IDLE_WATER,
            AQUARIUM_ATTACK_TOOLS,
            CustomIngredient.EMPTY));

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }


    private CompletableFuture<?> generateChicken(CachedOutput cache)
    {
        List<CompletableFuture<?>> futures = new ArrayList<>();

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.CHICKEN, "feeding",
            this.generateFood(CustomIngredient.of(ItemTags.CHICKEN_FOOD))));

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.CHICKEN, "eggs", List.of(
            this.generateChickenEggs("minecraft:temperate", Items.EGG),
            this.generateChickenEggs("minecraft:warm", Items.BROWN_EGG),
            this.generateChickenEggs("minecraft:cold", Items.BLUE_EGG))));

        futures.add(this.generateAmbient(cache, EntityType.CHICKEN, SoundEvents.CHICKEN_SOUNDS.get(ChickenSoundVariants.SoundSet.CLASSIC).adultSounds().ambientSound().value(),
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.CHICKEN, Items.COOKED_CHICKEN, Items.FEATHER)));

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }


    private CompletableFuture<?> generateBee(CachedOutput cache)
    {
        List<CompletableFuture<?>> futures = new ArrayList<>();

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.BEE, "feeding",
            this.generateFood(CustomIngredient.of(ItemTags.BEE_FOOD))));

        // Honey harvesting
        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.BEE, "honey", List.of(
            AnimalInteractionBuilder.create("shearing").
                ingredient(CustomIngredient.merge(CustomIngredient.of(Items.SHEARS),
                    CustomIngredient.of(AnimalPenTags.COMMON_SHEARS))).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/shear/honeycomb"))).
                consume(new ConsumerEntry.Damage(1)).
                conditions(new ConditionEntry.PropertiesCondition(AnimalPenCompoundTags.TAG_POLLEN_LEVEL,
                    Operator.GTE,
                    new IntValue(5))).
                runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.INCREMENT_KEY.get(),
                    AnimalPenCompoundTags.TAG_POLLEN_LEVEL,
                    -5)).
                sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.BEEHIVE_SHEAR)).
                redstoneBit(2).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.HONEYCOMB))).
                textLines(new TextEntry("",
                    "display.animal_pen.requires_pollen",
                    CustomIngredient.EMPTY,
                    CustomIngredient.of(Items.HONEYCOMB),
                    TextEntryVisibility.NOT_MATCH,
                    "5")).
                build(),
            AnimalInteractionBuilder.create("glass_bottle").
                ingredient(CustomIngredient.of(Items.GLASS_BOTTLE)).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/glass_bottle/honey_bottle"))).
                consume(new ConsumerEntry.Replace()).
                conditions(new ConditionEntry.PropertiesCondition(AnimalPenCompoundTags.TAG_POLLEN_LEVEL,
                    Operator.GTE,
                    new IntValue(5))).
                runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.INCREMENT_KEY.get(),
                    AnimalPenCompoundTags.TAG_POLLEN_LEVEL,
                    -5)).
                sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.BOTTLE_FILL)).
                redstoneBit(2).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.HONEY_BOTTLE))).
                textLines(new TextEntry("",
                    "display.animal_pen.requires_pollen",
                    CustomIngredient.EMPTY,
                    CustomIngredient.of(Items.HONEYCOMB),
                    TextEntryVisibility.NOT_MATCH,
                    "5")).
                build())));

        // Pollen collector
        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.BEE, "pollen", List.of(
            AnimalInteractionBuilder.create("pollen").
                sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.BEEHIVE_WORK)).
                conditions(new ConditionEntry.PropertiesCondition(AnimalPenCompoundTags.TAG_POLLEN_LEVEL,
                    Operator.LT,
                    new IntValue(10))).
                finishFunctions(FunctionKey.of(AnimalPenFunctionRegistry.INCREMENT_KEY.get(),
                    AnimalPenCompoundTags.TAG_POLLEN_LEVEL)).
                runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.INCREMENT_KEY.get(),
                    AnimalPenCompoundTags.TAG_POLLEN_LEVEL, 0)).
                cooldown(new CooldownEntry.Linear(1200, -4, 4)).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.cooldown("display.animal_pen.pollen_cooldown",
                    CustomIngredient.of(Items.HONEY_BLOCK),
                    CustomIngredient.of(Items.HONEY_BLOCK))).
                textLines(new TextEntry("display.animal_pen.pollen_level",
                    "display.animal_pen.pollen_level",
                    CustomIngredient.of(Items.HONEY_BLOCK),
                    CustomIngredient.of(Items.HONEY_BLOCK),
                    TextEntryVisibility.COOLDOWN,
                    "[" + AnimalPenCompoundTags.TAG_POLLEN_LEVEL + "]", "10")).
                textLines(new TextEntry("display.animal_pen.pollen_level_max",
                    "display.animal_pen.pollen_level_max",
                    CustomIngredient.of(Items.HONEY_BLOCK),
                    CustomIngredient.of(Items.HONEY_BLOCK),
                    TextEntryVisibility.NOT_MATCH,
                    "10")).
                build())));

        futures.add(this.generateAmbient(cache, EntityType.BEE, SoundEvents.BEE_POLLINATE,
            AVIARY_ATTACK_TOOLS,
            CustomIngredient.EMPTY));

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }


    private CompletableFuture<?> generateCow(CachedOutput cache)
    {
        List<CompletableFuture<?>> futures = new ArrayList<>();

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.COW, "feeding",
            this.generateFood(CustomIngredient.of(ItemTags.COW_FOOD))));

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.COW, "milk",
            List.of(AnimalInteractionBuilder.create("milk").
                ingredient(CustomIngredient.of(Items.BUCKET)).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bucket/milk_bucket"))).
                consume(new ConsumerEntry.Replace()).
                sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.COW_MILK)).
                redstoneBit(2).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.MILK_BUCKET))).
                textLines(TextEntry.cooldown("display.animal_pen.milk_cooldown", CustomIngredient.of(Items.MILK_BUCKET))).
                build())));

        futures.add(this.generateAmbient(cache, EntityType.COW, SoundEvents.COW_SOUNDS.get(CowSoundVariants.SoundSet.CLASSIC).ambientSound().value(),
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.BEEF, Items.COOKED_BEEF, Items.LEATHER)));

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }


    private CompletableFuture<?> generateMooshroom(CachedOutput cache)
    {
        List<CompletableFuture<?>> futures = new ArrayList<>();

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.MOOSHROOM, "feeding",
            this.generateFood(CustomIngredient.of(ItemTags.COW_FOOD))));

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.MOOSHROOM, "milk",
            List.of(AnimalInteractionBuilder.create("milk").
                ingredient(CustomIngredient.of(Items.BUCKET)).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bucket/milk_bucket"))).
                consume(new ConsumerEntry.Replace()).
                sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.COW_MILK)).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.MILK_BUCKET))).
                build())));

        // Soup pickup
        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.MOOSHROOM, "stew", List.of(
            AnimalInteractionBuilder.create("stew").
                ingredient(CustomIngredient.of(Items.BOWL)).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bowl/mushroom_stew"))).
                consume(new ConsumerEntry.Replace()).
                conditions(new ConditionEntry.MobCondition("stew_effects", Operator.HAS, new BoolValue(false))).
                sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.MOOSHROOM_MILK)).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.MUSHROOM_STEW))).
                build(),
            AnimalInteractionBuilder.create("stew").
                ingredient(CustomIngredient.of(Items.BOWL)).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bowl/suspicious_stew"))).
                consume(new ConsumerEntry.Replace()).
                conditions(new ConditionEntry.MobCondition("stew_effects", Operator.HAS, new BoolValue(true))).
                requirements(new ConditionEntry.MobCondition("Type", Operator.MATCH, new StringValue("brown"))).
                runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.MOOSHROOM_REMOVE_EFFECT.get())).
                sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.MOOSHROOM_MILK_SUSPICIOUSLY)).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.SUSPICIOUS_STEW))).
                build())));

        // Flowers
        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.MOOSHROOM, "flower", List.of(
            AnimalInteractionBuilder.create("flower").
                ingredient(CustomIngredient.of(ItemTags.SMALL_FLOWERS)).
                consume(new ConsumerEntry.Replace()).
                conditions(new ConditionEntry.MobCondition("stew_effects", Operator.HAS, new BoolValue(false))).
                requirements(new ConditionEntry.MobCondition("Type", Operator.MATCH, new StringValue("brown"))).
                runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.MOOSHROOM_SET_EFFECT.get())).
                sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.MOOSHROOM_EAT)).
                ordering(ORDER_EXTRA).
                textLines(TextEntry.ready("display.animal_pen.apply_ready", CustomIngredient.of(Items.SUSPICIOUS_STEW))).
                build(),
            AnimalInteractionBuilder.create("flower").
                ingredient(CustomIngredient.of(ItemTags.SMALL_FLOWERS)).
                conditions(new ConditionEntry.MobCondition("stew_effects", Operator.HAS, new BoolValue(true))).
                requirements(new ConditionEntry.MobCondition("Type", Operator.MATCH, new StringValue("brown"))).
                runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.MOOSHROOM_FAILED_EFFECT.get())).
                ordering(ORDER_EXTRA).
                build())));

        futures.add(this.generateAmbient(cache, EntityType.MOOSHROOM, SoundEvents.COW_SOUNDS.get(CowSoundVariants.SoundSet.CLASSIC).ambientSound().value(),
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.BEEF, Items.COOKED_BEEF, Items.LEATHER)));

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }


    private CompletableFuture<?> generateGoat(CachedOutput cache)
    {
        List<CompletableFuture<?>> futures = new ArrayList<>();

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.GOAT, "feeding",
            this.generateFood(CustomIngredient.of(ItemTags.GOAT_FOOD))));

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.GOAT, "milk",
            List.of(AnimalInteractionBuilder.create("milk").
                ingredient(CustomIngredient.of(Items.BUCKET)).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bucket/milk_bucket"))).
                consume(new ConsumerEntry.Replace()).
                sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.GOAT_MILK)).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.MILK_BUCKET))).
                build())));

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.GOAT, "attack",
            List.of(this.generateAttackTextDisplays(PEN_ATTACK_TOOLS, CustomIngredient.EMPTY))));

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.GOAT, "ambient", List.of(
            this.generateAmbientSound(SoundEvents.GOAT_AMBIENT),
            AnimalInteractionBuilder.create("ambient_screaming").
                sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.GOAT_SCREAMING_AMBIENT)).
                cooldown(new CooldownEntry.Randomized(12000, 36000)).
                ordering(ORDER_AMBIENT).
                build())));

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }


    private CompletableFuture<?> generateSheep(CachedOutput cache)
    {
        List<CompletableFuture<?>> futures = new ArrayList<>();

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.SHEEP, "feeding",
            this.generateFood(CustomIngredient.of(ItemTags.SHEEP_FOOD))));

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.SHEEP, "dye",
            List.of(AnimalInteractionBuilder.create("dye").
                ingredient(CustomIngredient.of(ItemTags.DYES)).
                consume(new ConsumerEntry.Replace()).
                sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.DYE_USE)).
                runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.SHEEP_CHANGE_COLOR.get())).
                ordering(ORDER_EXTRA).
                textLines(TextEntry.ready("display.animal_pen.color_ready",
                    CustomIngredient.of(AnimalPenItemHelper.ITEM_BY_DYE.values().stream().
                        map(ItemLike::asItem).map(ItemStackTemplate::new)))).
                build())));

        // Shearing and attack drops depends on wool color.
        List<AnimalInteraction> shearing = new ArrayList<>(16);
        List<AnimalInteraction> attack = new ArrayList<>(17);

        attack.add(this.generateAttackTextDisplays(PEN_ATTACK_TOOLS, CustomIngredient.EMPTY));

        for (DyeColor value : DyeColor.values())
        {
            CustomIngredient wool = CustomIngredient.of(AnimalPenItemHelper.ITEM_BY_DYE.get(value));
            ConditionEntry colorRequirement =
                new ConditionEntry.MobCondition("Color", Operator.EQ, new IntValue(value.getId()));

            shearing.add(AnimalInteractionBuilder.create("shearing").
                ingredient(CustomIngredient.merge(CustomIngredient.of(Items.SHEARS),
                    CustomIngredient.of(AnimalPenTags.COMMON_SHEARS))).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/shear/wool"), 320, true)).
                requirements(colorRequirement).
                consume(new ConsumerEntry.Damage(1)).
                cooldown(new CooldownEntry.Static(1200)).
                sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.SHEEP_SHEAR)).
                redstoneBit(2).
                ordering(ORDER_PRODUCE).
                runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.MOB_SET_SHEARED.get(), null, true)).
                finishFunctions(FunctionKey.of(AnimalPenFunctionRegistry.MOB_SET_SHEARED.get(), null, false)).
                textLines(TextEntry.ready("display.animal_pen.full_ready", wool)).
                textLines(TextEntry.cooldown("display.animal_pen.wool_cooldown", wool)).
                build());

            attack.add(this.generateAttackTextDisplays(PEN_ATTACK_TOOLS,
                CustomIngredient.merge(CustomIngredient.of(Items.MUTTON, Items.COOKED_MUTTON), wool),
                colorRequirement));
        }

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.SHEEP, "shearing", shearing));
        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.SHEEP, "attack", attack));

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.SHEEP, "ambient",
            List.of(this.generateAmbientSound(SoundEvents.SHEEP_AMBIENT))));

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }


    private CompletableFuture<?> generateTurtle(CachedOutput cache)
    {
        List<CompletableFuture<?>> futures = new ArrayList<>();

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.TURTLE, "feeding",
            this.generateFood(CustomIngredient.of(ItemTags.TURTLE_FOOD),
                true,
                List.of(new TextEntry("",
                        "display.animal_pen.scute_ready",
                        CustomIngredient.EMPTY,
                        CustomIngredient.of(Items.TURTLE_SCUTE),
                        TextEntryVisibility.READY),
                    new TextEntry("",
                        "display.animal_pen.scute_cooldown",
                        CustomIngredient.EMPTY,
                        CustomIngredient.of(Items.TURTLE_SCUTE),
                        TextEntryVisibility.COOLDOWN,
                        "[cooldown]")),
                FunctionKey.of(AnimalPenFunctionRegistry.TURTLE_DROP_SCUTE.get()))));

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.TURTLE, "eggs",
            List.of(AnimalInteractionBuilder.create("eggs").
                ingredient(CustomIngredient.of(Items.BUCKET)).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bucket/turtle_egg"), 320, true)).
                cooldown(new CooldownEntry.Linear(6000, -20, 200)).
                sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.TURTLE_LAY_EGG)).
                redstoneBit(2).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.TURTLE_EGG))).
                textLines(TextEntry.cooldown("display.animal_pen.egg_cooldown", CustomIngredient.of(Items.TURTLE_EGG))).
                build())));

        futures.add(this.generateAmbient(cache, EntityType.TURTLE, SoundEvents.TURTLE_SWIM,
            AQUARIUM_ATTACK_TOOLS,
            CustomIngredient.of(Items.SEAGRASS)));

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }


    private CompletableFuture<?> generateFish(CachedOutput cache,
        EntityType<?> entityType,
        Item resultItem,
        CustomIngredient attackDrops)
    {
        List<CompletableFuture<?>> futures = new ArrayList<>();

        if (entityType != EntityType.TADPOLE)
        {
            futures.add(this.generateInteractionsPerInteractionName(cache, entityType, "feeding",
                this.generateFood(CustomIngredient.of(Items.KELP, Items.SEAGRASS))));
        }

        futures.add(this.generateInteractionsPerInteractionName(cache, entityType, "bucket",
            List.of(this.generateBucketable(Items.WATER_BUCKET, resultItem, 2))));

        SoundEvent ambientSound;

        if (entityType == EntityType.COD)
        {
            ambientSound = SoundEvents.COD_AMBIENT;
        }
        else if (entityType == EntityType.PUFFERFISH)
        {
            ambientSound = SoundEvents.PUFFER_FISH_FLOP;
        }
        else if (entityType == EntityType.SALMON)
        {
            ambientSound = SoundEvents.SALMON_AMBIENT;
        }
        else if (entityType == EntityType.TADPOLE)
        {
            ambientSound = SoundEvents.TADPOLE_FLOP;
        }
        else
        {
            ambientSound = SoundEvents.TROPICAL_FISH_AMBIENT;
        }

        futures.add(this.generateAmbient(cache, entityType, ambientSound, AQUARIUM_ATTACK_TOOLS, attackDrops));

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }


    private CompletableFuture<?> generateFrog(CachedOutput cache)
    {
        List<CompletableFuture<?>> futures = new ArrayList<>();

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.FROG, "feeding",
            this.generateFood(CustomIngredient.of(ItemTags.FROG_FOOD))));

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.FROG, "froglight", List.of(
            this.generateFroglight("minecraft:temperate", Items.OCHRE_FROGLIGHT),
            this.generateFroglight("minecraft:warm", Items.PEARLESCENT_FROGLIGHT),
            this.generateFroglight("minecraft:cold", Items.VERDANT_FROGLIGHT))));

        futures.add(this.generateAmbient(cache, EntityType.FROG, SoundEvents.FROG_AMBIENT,
            CustomIngredient.merge(PEN_ATTACK_TOOLS, AQUARIUM_ATTACK_TOOLS),
            CustomIngredient.EMPTY));

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }


    /**
     * Generates egg interaction for chicken variant, so text lines show the egg that variant lays.
     * Loot comes from vanilla chicken_lay table, which picks the egg by chicken variant itself.
     *
     * @param variant The chicken variant id.
     * @param egg The egg that variant lays.
     * @return Egg interaction for given variant.
     */
    private AnimalInteraction generateChickenEggs(String variant, Item egg)
    {
        return AnimalInteractionBuilder.create("eggs").
            ingredient(CustomIngredient.of(Items.BUCKET)).
            lootEntry(LootEntry.of(BuiltInLootTables.CHICKEN_LAY.identifier(), 80, true)).
            requirements(new ConditionEntry.MobCondition("variant", Operator.MATCH, new StringValue(variant))).
            cooldown(new CooldownEntry.Linear(6000, -20, 200)).
            sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.CHICKEN_EGG)).
            redstoneBit(2).
            ordering(ORDER_PRODUCE).
            textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(egg))).
            textLines(TextEntry.cooldown("display.animal_pen.egg_cooldown", CustomIngredient.of(egg))).
            build();
    }

    private AnimalInteraction generateFroglight(String variant, Item froglight)
    {
        return AnimalInteractionBuilder.create("froglight").
            ingredient(CustomIngredient.of(Items.MAGMA_BLOCK)).
            lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/magma_cube/froglight"))).
            consume(new ConsumerEntry.Consume(true)).
            requirements(new ConditionEntry.MobCondition("variant", Operator.MATCH, new StringValue(variant))).
            cooldown(new CooldownEntry.Linear(6000, -20, 200)).
            sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.FROG_EAT)).
            redstoneBit(2).
            ordering(ORDER_PRODUCE).
            textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(froglight))).
            textLines(TextEntry.cooldown("display.animal_pen.frog_light_cooldown", CustomIngredient.of(froglight))).
            build();
    }


    private CompletableFuture<?> generateAllay(CachedOutput cache)
    {
        List<CompletableFuture<?>> futures = new ArrayList<>();

        CustomIngredient food = CustomIngredient.of(Items.AMETHYST_SHARD);

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.ALLAY, "feeding",
            List.of(AnimalInteractionBuilder.create("feeding").
                ingredient(food).
                consume(new ConsumerEntry.Consume(true)).
                conditions(new ConditionEntry.AmountCondition(Operator.LT, -1)).
                runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.DUPLICATE.get())).
                cooldown(new CooldownEntry.Linear(1160, 20, 6000)).
                textLines(TextEntry.ready("display.animal_pen.food_ready", food)).
                textLines(TextEntry.cooldown("display.animal_pen.food_cooldown", food)).
                sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.AMETHYST_BLOCK_CHIME)).
                redstoneBit(1).
                ordering(ORDER_FEEDING).
                build(),
                AnimalInteractionBuilder.create("feeding_need_2").
                    ingredient(food).
                    conditions(new ConditionEntry.AmountCondition(Operator.LT, 2)).
                    textLines(new TextEntry("",
                        "display.animal_pen.requires_food",
                        CustomIngredient.EMPTY,
                        food,
                        TextEntryVisibility.ON_MATCH,
                        "2")).
                    ordering(ORDER_FEEDING).
                    build(),
                AnimalInteractionBuilder.create("feeding_max_reached").
                    ingredient(food).
                    conditions(new ConditionEntry.AmountCondition(Operator.GTE, -1)).
                    textLines(new TextEntry("",
                        "display.animal_pen.reached_max",
                        CustomIngredient.EMPTY,
                        food,
                        TextEntryVisibility.ON_MATCH)).
                    ordering(ORDER_FEEDING).
                    build())));

        futures.add(this.generateAmbient(cache, EntityType.ALLAY, SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM,
            AVIARY_ATTACK_TOOLS,
            CustomIngredient.EMPTY));

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }


    private CompletableFuture<?> generateSniffer(CachedOutput cache)
    {
        List<CompletableFuture<?>> futures = new ArrayList<>();

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.SNIFFER, "feeding",
            this.generateFood(CustomIngredient.of(ItemTags.SNIFFER_FOOD))));

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.SNIFFER, "eggs",
            List.of(AnimalInteractionBuilder.create("eggs").
                ingredient(CustomIngredient.of(Items.BUCKET)).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bucket/sniffer_egg"), 320, true)).
                cooldown(new CooldownEntry.Linear(6000, -20, 200)).
                sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.SNIFFER_EGG_PLOP)).
                redstoneBit(2).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.SNIFFER_EGG))).
                textLines(TextEntry.cooldown("display.animal_pen.egg_cooldown", CustomIngredient.of(Items.SNIFFER_EGG))).
                build())));

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.SNIFFER, "sniff",
            List.of(AnimalInteractionBuilder.create("sniff").
                ingredient(CustomIngredient.of(Items.BOWL)).
                lootEntry(LootEntry.of(BuiltInLootTables.SNIFFER_DIGGING.identifier(), 320, true)).
                cooldown(new CooldownEntry.Linear(6000, -20, 200)).
                consume(new ConsumerEntry.Interact()).
                sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.SNIFFER_DIGGING)).
                redstoneBit(3).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready",
                    CustomIngredient.of(Items.TORCHFLOWER_SEEDS, Items.PITCHER_POD))).
                textLines(TextEntry.cooldown("display.animal_pen.sniff_cooldown",
                    CustomIngredient.of(Items.TORCHFLOWER_SEEDS, Items.PITCHER_POD))).
                build())));

        futures.add(this.generateAmbient(cache, EntityType.SNIFFER, SoundEvents.SNIFFER_IDLE,
            PEN_ATTACK_TOOLS,
            CustomIngredient.EMPTY));

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }


    private CompletableFuture<?> generateArmadillo(CachedOutput cache)
    {
        List<CompletableFuture<?>> futures = new ArrayList<>();

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.ARMADILLO, "feeding",
            this.generateFood(CustomIngredient.of(ItemTags.ARMADILLO_FOOD))));

        futures.add(this.generateInteractionsPerInteractionName(cache, EntityType.ARMADILLO, "brush",
            List.of(AnimalInteractionBuilder.create("brush").
                ingredient(CustomIngredient.merge(CustomIngredient.of(Items.BRUSH),
                    CustomIngredient.of(AnimalPenTags.COMMON_BRUSHES))).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/brush/armadillo_scute"))).
                consume(new ConsumerEntry.Damage(16)).
                sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.ARMADILLO_BRUSH)).
                redstoneBit(2).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.ARMADILLO_SCUTE))).
                textLines(TextEntry.cooldown("display.animal_pen.brush_cooldown", CustomIngredient.of(Items.ARMADILLO_SCUTE))).
                build())));

        futures.add(this.generateAmbient(cache, EntityType.ARMADILLO, SoundEvents.ARMADILLO_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.EMPTY));

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }



// ---------------------------------------------------------------------
// Section: Variables
// ---------------------------------------------------------------------


    /**
     * Interaction ordering values. Lower values are processed and displayed first.
     */
    public static final int ORDER_FEEDING = 10;

    public static final int ORDER_PRODUCE = 20;

    public static final int ORDER_EXTRA = 30;

    public static final int ORDER_ATTACK = 80;

    public static final int ORDER_AMBIENT = 90;


    public static final CustomIngredient PEN_ATTACK_TOOLS =
        CustomIngredient.of(AnimalPenTags.ANIMAL_PEN_ATTACK_TOOLS);

    public static final CustomIngredient AQUARIUM_ATTACK_TOOLS =
        CustomIngredient.of(AnimalPenTags.AQUARIUM_ATTACK_TOOLS);

    public static final CustomIngredient AVIARY_ATTACK_TOOLS =
        CustomIngredient.of(AnimalPenTags.AVIARY_ATTACK_TOOLS);


    protected final PackOutput.PathProvider pathProvider;

    protected final CompletableFuture<HolderLookup.Provider> registries;
}