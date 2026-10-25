package lv.id.bonne.animalpen.data.provider;


import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import org.jetbrains.annotations.NotNull;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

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
import net.minecraft.data.DataGenerator;
import net.minecraft.data.DataProvider;
import net.minecraft.data.HashCache;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;


/**
 * Animal Interaction Data Provider.
 */
public class AnimalInteractionProvider implements DataProvider
{
    public AnimalInteractionProvider(DataGenerator generator)
    {
        this.generator = generator;
    }


    @Override
    public void run(HashCache cache) throws IOException
    {
        Path basePath = this.generator.getOutputFolder().resolve("data").
            resolve("minecraft").
            resolve("animal_interactions");

        // Default minecraft animals with custom implementations
        this.generateAxolotl(basePath, cache);
        this.generateBee(basePath, cache);
        this.generateChicken(basePath, cache);
        this.generateCow(basePath, cache);
        this.generateGoat(basePath, cache);
        this.generateMooshroom(basePath, cache);
        this.generateSheep(basePath, cache);
        this.generateTurtle(basePath, cache);

        // Fishes
        this.generateFish(basePath, cache, EntityType.COD, Items.COD_BUCKET,
            CustomIngredient.of(Items.COD, Items.COOKED_COD, Items.BONE_MEAL));
        this.generateFish(basePath, cache, EntityType.PUFFERFISH, Items.PUFFERFISH_BUCKET,
            CustomIngredient.of(Items.PUFFERFISH, Items.BONE_MEAL));
        this.generateFish(basePath, cache, EntityType.SALMON, Items.SALMON_BUCKET,
            CustomIngredient.of(Items.SALMON, Items.COOKED_SALMON, Items.BONE_MEAL));
        this.generateFish(basePath, cache, EntityType.TROPICAL_FISH, Items.TROPICAL_FISH_BUCKET,
            CustomIngredient.of(Items.TROPICAL_FISH, Items.BONE_MEAL));

        // Only food animals
        this.generateWithFoodAndAmbient(basePath, cache, EntityType.CAT,
            CustomIngredient.of(Items.COD, Items.SALMON),
            SoundEvents.CAT_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.STRING));
        this.generateWithFoodAndAmbient(basePath, cache, EntityType.DOLPHIN,
            CustomIngredient.of(AnimalPenItemHelper.itemTag("fishes")),
            SoundEvents.DOLPHIN_AMBIENT,
            AQUARIUM_ATTACK_TOOLS,
            CustomIngredient.of(Items.COD, Items.COOKED_COD));
        this.generateWithFoodAndAmbient(basePath, cache, EntityType.FOX,
            CustomIngredient.of(AnimalPenItemHelper.itemTag("fox_food")),
            SoundEvents.FOX_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.EMPTY);
        this.generateWithFoodAndAmbient(basePath, cache, EntityType.GLOW_SQUID,
            CustomIngredient.of(AnimalPenItemHelper.itemTag("fishes")),
            SoundEvents.GLOW_SQUID_AMBIENT,
            AQUARIUM_ATTACK_TOOLS,
            CustomIngredient.of(Items.GLOW_INK_SAC));
        this.generateWithFoodAndAmbient(basePath, cache, EntityType.HOGLIN,
            CustomIngredient.of(Items.CRIMSON_FUNGUS),
            SoundEvents.HOGLIN_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.PORKCHOP, Items.COOKED_PORKCHOP, Items.LEATHER));
        this.generateWithFoodAndAmbient(basePath, cache, EntityType.LLAMA,
            CustomIngredient.of(Items.WHEAT, Items.HAY_BLOCK),
            SoundEvents.LLAMA_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.LEATHER));
        this.generateWithFoodAndAmbient(basePath, cache, EntityType.OCELOT,
            CustomIngredient.of(Items.COD, Items.SALMON),
            SoundEvents.OCELOT_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.EMPTY);
        this.generateWithFoodAndAmbient(basePath, cache, EntityType.PANDA,
            CustomIngredient.of(Items.BAMBOO),
            SoundEvents.PANDA_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.BAMBOO));
        this.generateWithFoodAndAmbient(basePath, cache, EntityType.PIG,
            CustomIngredient.of(Items.CARROT, Items.POTATO, Items.BEETROOT),
            SoundEvents.PIG_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.PORKCHOP, Items.COOKED_PORKCHOP));
        this.generateWithFoodAndAmbient(basePath, cache, EntityType.RABBIT,
            CustomIngredient.of(Items.CARROT, Items.GOLDEN_CARROT, Items.DANDELION),
            SoundEvents.RABBIT_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.RABBIT, Items.COOKED_RABBIT, Items.RABBIT_HIDE, Items.RABBIT_FOOT));
        this.generateWithFoodAndAmbient(basePath, cache, EntityType.SQUID,
            CustomIngredient.of(AnimalPenItemHelper.itemTag("fishes")),
            SoundEvents.SQUID_AMBIENT,
            AQUARIUM_ATTACK_TOOLS,
            CustomIngredient.of(Items.INK_SAC));
        this.generateWithFoodAndAmbient(basePath, cache, EntityType.STRIDER,
            CustomIngredient.of(Items.WARPED_FUNGUS),
            SoundEvents.STRIDER_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.STRING));
        this.generateWithFoodAndAmbient(basePath, cache, EntityType.TRADER_LLAMA,
            CustomIngredient.of(Items.WHEAT, Items.HAY_BLOCK),
            SoundEvents.LLAMA_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.LEATHER));

        this.generateWithFoodAndAmbient(basePath, cache, EntityType.WOLF,
            CustomIngredient.merge(CustomIngredient.of(AnimalPenItemHelper.itemTag("meat")),
                CustomIngredient.of(Items.COD,
                    Items.COOKED_COD,
                    Items.SALMON,
                    Items.COOKED_SALMON,
                    Items.TROPICAL_FISH,
                    Items.PUFFERFISH,
                    Items.RABBIT_STEW)),
            SoundEvents.WOLF_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.EMPTY);

        CustomIngredient horseFood = CustomIngredient.of(Items.WHEAT,
            Items.SUGAR,
            Items.HAY_BLOCK,
            Items.APPLE,
            Items.GOLDEN_CARROT,
            Items.GOLDEN_APPLE,
            Items.ENCHANTED_GOLDEN_APPLE);
        this.generateWithFoodAndAmbient(basePath, cache, EntityType.DONKEY, horseFood,
            SoundEvents.DONKEY_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.LEATHER));
        this.generateWithFoodAndAmbient(basePath, cache, EntityType.HORSE, horseFood,
            SoundEvents.HORSE_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.LEATHER));
        this.generateWithFoodAndAmbient(basePath, cache, EntityType.MULE, horseFood,
            SoundEvents.MULE_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.LEATHER));
        this.generateWithFoodAndAmbient(basePath, cache, EntityType.SKELETON_HORSE, horseFood,
            SoundEvents.SKELETON_HORSE_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.BONE));
        this.generateWithFoodAndAmbient(basePath, cache, EntityType.ZOMBIE_HORSE, horseFood,
            SoundEvents.ZOMBIE_HORSE_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.ROTTEN_FLESH));

        // Entities with only ambient
        this.generateAmbient(basePath, cache, EntityType.BAT, SoundEvents.BAT_AMBIENT,
            AVIARY_ATTACK_TOOLS,
            CustomIngredient.EMPTY);
        this.generateAmbient(basePath, cache, EntityType.PARROT, SoundEvents.PARROT_AMBIENT,
            AVIARY_ATTACK_TOOLS,
            CustomIngredient.of(Items.FEATHER));
        this.generateAmbient(basePath, cache, EntityType.POLAR_BEAR, SoundEvents.POLAR_BEAR_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.COD, Items.COOKED_COD, Items.SALMON, Items.COOKED_SALMON));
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
            redstoneBit(1);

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
                build(),
            AnimalInteractionBuilder.create("feeding_max_reached").
                conditions(new ConditionEntry.AmountCondition(Operator.GTE, -1)).
                textLines(new TextEntry("",
                    "display.animal_pen.reached_max",
                    food,
                    food,
                    TextEntryVisibility.ON_MATCH)).
                build()
        );
    }


    public AnimalInteraction generateAmbientSound(SoundEvent soundEvent)
    {
        return AnimalInteractionBuilder.create("ambient").
            sound(soundEvent.getLocation()).
            cooldown(new CooldownEntry.Randomized(1200, 6000)).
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
            build();
    }


    /**
     * This method generates display only interaction that informs if animal can be attacked to get loot.
     * It does not have ingredient or functions, so it is never performed.
     */
    public AnimalInteraction generateAttackTextDisplays(CustomIngredient attackTools, CustomIngredient drops)
    {
        AnimalInteractionBuilder attack = AnimalInteractionBuilder.create("attack").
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


    public void generateWithInteractions(Path basePath,
        HashCache cache,
        EntityType<?> entityType,
        List<AnimalInteraction> interactions,
        String... mods)
        throws IOException
    {
        JsonElement json = AnimalInteractionEntry.CODEC.
            encodeStart(JsonOps.INSTANCE, new AnimalInteractionEntry(Optional.of(entityType),
                Arrays.stream(mods).toList(),
                interactions)).
            getOrThrow(false, IllegalStateException::new);

        Path file = basePath.resolve(entityType.arch$registryName().getPath() + ".json");
        Files.createDirectories(file.getParent());
        DataProvider.save(GSON, cache, json, file);
    }


// ---------------------------------------------------------------------
// Section: Private constructors
// ---------------------------------------------------------------------


    private void generateAmbient(Path basePath,
        HashCache cache,
        EntityType<?> entityType,
        SoundEvent soundEvent,
        CustomIngredient attackTools,
        CustomIngredient attackDrops)
        throws IOException
    {
        JsonElement json = AnimalInteractionEntry.CODEC.
            encodeStart(JsonOps.INSTANCE, AnimalInteractionEntry.of(entityType,
                List.of(this.generateAmbientSound(soundEvent),
                    this.generateAttackTextDisplays(attackTools, attackDrops)))).
            getOrThrow(false, IllegalStateException::new);

        Path file = basePath.resolve(entityType.arch$registryName().getPath() + ".json");
        Files.createDirectories(file.getParent());
        DataProvider.save(GSON, cache, json, file);
    }


    private void generateWithFoodAndAmbient(Path basePath,
        HashCache cache,
        EntityType<?> entityType,
        CustomIngredient foodItem,
        SoundEvent soundEvent,
        CustomIngredient attackTools,
        CustomIngredient attackDrops)
        throws IOException
    {
        List<AnimalInteraction> interactions = new ArrayList<>(5);
        interactions.addAll(this.generateFood(foodItem));
        interactions.add(this.generateAmbientSound(soundEvent));
        interactions.add(this.generateAttackTextDisplays(attackTools, attackDrops));

        JsonElement json = AnimalInteractionEntry.CODEC.
            encodeStart(JsonOps.INSTANCE, AnimalInteractionEntry.of(entityType, interactions)).
            getOrThrow(false, IllegalStateException::new);

        Path file = basePath.resolve(entityType.arch$registryName().getPath() + ".json");
        Files.createDirectories(file.getParent());
        DataProvider.save(GSON, cache, json, file);
    }


    private void generateAxolotl(Path basePath, HashCache cache) throws IOException
    {
        List<AnimalInteraction> interactions = new ArrayList<>(3);

        // Food
        interactions.addAll(this.generateFood(CustomIngredient.of(AnimalPenItemHelper.itemTag("axolotl_tempt_items")), false));
        // Water Pickup
        interactions.add(this.generateBucketable(Items.WATER_BUCKET, Items.AXOLOTL_BUCKET, 2));
        // Attack
        interactions.add(this.generateAttackTextDisplays(AQUARIUM_ATTACK_TOOLS,
            CustomIngredient.EMPTY));

        // ambient
        interactions.add(this.generateAmbientSound(SoundEvents.AXOLOTL_IDLE_WATER));

        JsonElement json = AnimalInteractionEntry.CODEC.
            encodeStart(JsonOps.INSTANCE, AnimalInteractionEntry.of(EntityType.AXOLOTL, interactions)).
            getOrThrow(false, IllegalStateException::new);

        Path file = basePath.resolve("axolotl.json");
        Files.createDirectories(file.getParent());
        DataProvider.save(GSON, cache, json, file);
    }


    private void generateChicken(Path basePath, HashCache cache) throws IOException
    {
        List<AnimalInteraction> interactions = new ArrayList<>(2);

        // Food
        interactions.addAll(this.generateFood(CustomIngredient.of(Items.WHEAT_SEEDS,
            Items.MELON_SEEDS,
            Items.PUMPKIN_SEEDS,
            Items.BEETROOT_SEEDS)));

        // Egg Dropping
        interactions.add(AnimalInteractionBuilder.create("eggs").
            ingredient(CustomIngredient.of(Items.BUCKET)).
            lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bucket/egg"), 80, true)).
            cooldown(new CooldownEntry.Linear(6000, -20, 200)).
            sound(SoundEvents.CHICKEN_EGG.getLocation()).
            redstoneBit(2).
            textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.EGG))).
            textLines(TextEntry.cooldown("display.animal_pen.egg_cooldown", CustomIngredient.of(Items.EGG))).
            build());

        // Attack
        interactions.add(this.generateAttackTextDisplays(PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.CHICKEN, Items.COOKED_CHICKEN, Items.FEATHER)));

        // ambient
        interactions.add(this.generateAmbientSound(SoundEvents.CHICKEN_AMBIENT));

        JsonElement json = AnimalInteractionEntry.CODEC.
            encodeStart(JsonOps.INSTANCE, AnimalInteractionEntry.of(EntityType.CHICKEN, interactions)).
            getOrThrow(false, IllegalStateException::new);

        Path file = basePath.resolve("chicken.json");
        Files.createDirectories(file.getParent());
        DataProvider.save(GSON, cache, json, file);
    }


    private void generateBee(Path basePath, HashCache cache) throws IOException
    {
        List<AnimalInteraction> interactions = new ArrayList<>(2);

        // Food
        interactions.addAll(this.generateFood(CustomIngredient.of(AnimalPenItemHelper.itemTag("small_flowers"))));

        // Shears
        interactions.add(AnimalInteractionBuilder.create("shearing").
            ingredient(CustomIngredient.merge(CustomIngredient.of(Items.SHEARS),
                CustomIngredient.of(AnimalPenTags.FORGE_SHEARS),
                CustomIngredient.of(AnimalPenTags.COMMON_SHEARS))).
            lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/shear/honeycomb"))).
            consume(new ConsumerEntry.Damage(1)).
            conditions(new ConditionEntry.PropertiesCondition(AnimalPenCompoundTags.TAG_POLLEN_LEVEL,
                Operator.GTE,
                new IntValue(5))).
            runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.INCREMENT_KEY.get(),
                AnimalPenCompoundTags.TAG_POLLEN_LEVEL,
                -5)).
            sound(SoundEvents.BEEHIVE_SHEAR.getLocation()).
            redstoneBit(2).
            textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.HONEYCOMB))).
            textLines(new TextEntry("",
                "display.animal_pen.requires_pollen",
                CustomIngredient.EMPTY,
                CustomIngredient.of(Items.HONEYCOMB),
                TextEntryVisibility.NOT_MATCH,
                "5")).
            build());
        // glass bottle
        interactions.add(AnimalInteractionBuilder.create("glass_bottle").
            ingredient(CustomIngredient.of(Items.GLASS_BOTTLE)).
            lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/glass_bottle/honey_bottle"))).
            consume(new ConsumerEntry.Replace()).
            conditions(new ConditionEntry.PropertiesCondition(AnimalPenCompoundTags.TAG_POLLEN_LEVEL,
                Operator.GTE,
                new IntValue(5))).
            runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.INCREMENT_KEY.get(),
                AnimalPenCompoundTags.TAG_POLLEN_LEVEL,
                -5)).
            sound(SoundEvents.BOTTLE_FILL.getLocation()).
            redstoneBit(2).
            textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.HONEY_BOTTLE))).
            textLines(new TextEntry("",
                "display.animal_pen.requires_pollen",
                CustomIngredient.EMPTY,
                CustomIngredient.of(Items.HONEYCOMB),
                TextEntryVisibility.NOT_MATCH,
                "5")).
            build());
        // Pollen collector
        interactions.add(AnimalInteractionBuilder.create("pollen").
            sound(SoundEvents.BEEHIVE_WORK.getLocation()).
            conditions(new ConditionEntry.PropertiesCondition(AnimalPenCompoundTags.TAG_POLLEN_LEVEL,
                Operator.LT,
                new IntValue(10))).
            finishFunctions(FunctionKey.of(AnimalPenFunctionRegistry.INCREMENT_KEY.get(),
                AnimalPenCompoundTags.TAG_POLLEN_LEVEL)).
            runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.INCREMENT_KEY.get(),
                AnimalPenCompoundTags.TAG_POLLEN_LEVEL, 0)).
            cooldown(new CooldownEntry.Linear(1200, -4, 4)).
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
            build());

        // Attack
        interactions.add(this.generateAttackTextDisplays(AVIARY_ATTACK_TOOLS,
            CustomIngredient.EMPTY));

        // ambient
        interactions.add(this.generateAmbientSound(SoundEvents.BEE_POLLINATE));

        JsonElement json = AnimalInteractionEntry.CODEC.
            encodeStart(JsonOps.INSTANCE, AnimalInteractionEntry.of(EntityType.BEE, interactions)).
            getOrThrow(false, IllegalStateException::new);

        Path file = basePath.resolve("bee.json");
        Files.createDirectories(file.getParent());
        DataProvider.save(GSON, cache, json, file);
    }


    private void generateCow(Path basePath, HashCache cache) throws IOException
    {
        List<AnimalInteraction> interactions = new ArrayList<>(2);

        // Food
        interactions.addAll(this.generateFood(CustomIngredient.of(Items.WHEAT)));
        // Milk Pickup
        interactions.add(AnimalInteractionBuilder.create("milk").
            ingredient(CustomIngredient.of(Items.BUCKET)).
            lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bucket/milk_bucket"))).
            consume(new ConsumerEntry.Replace()).
            sound(SoundEvents.COW_MILK.getLocation()).
            redstoneBit(2).
            textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.MILK_BUCKET))).
            textLines(TextEntry.cooldown("display.animal_pen.milk_cooldown", CustomIngredient.of(Items.MILK_BUCKET))).
            build());
        // Attack
        interactions.add(this.generateAttackTextDisplays(PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.BEEF, Items.COOKED_BEEF, Items.LEATHER)));
        // ambient
        interactions.add(this.generateAmbientSound(SoundEvents.COW_AMBIENT));

        JsonElement json = AnimalInteractionEntry.CODEC.
            encodeStart(JsonOps.INSTANCE, AnimalInteractionEntry.of(EntityType.COW, interactions)).
            getOrThrow(false, IllegalStateException::new);

        Path file = basePath.resolve("cow.json");
        Files.createDirectories(file.getParent());
        DataProvider.save(GSON, cache, json, file);
    }


    private void generateMooshroom(Path basePath, HashCache cache) throws IOException
    {
        List<AnimalInteraction> interactions = new ArrayList<>(2);

        // Food
        interactions.addAll(this.generateFood(CustomIngredient.of(Items.WHEAT)));
        // Milk Pickup
        interactions.add(AnimalInteractionBuilder.create("milk").
            ingredient(CustomIngredient.of(Items.BUCKET)).
            lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bucket/milk_bucket"))).
            consume(new ConsumerEntry.Replace()).
            sound(SoundEvents.COW_MILK.getLocation()).
            textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.MILK_BUCKET))).
            build());
        // Soup pickup
        interactions.add(AnimalInteractionBuilder.create("stew").
            ingredient(CustomIngredient.of(Items.BOWL)).
            lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bowl/mushroom_stew"))).
            consume(new ConsumerEntry.Replace()).
            conditions(new ConditionEntry.MobCondition("EffectId", Operator.HAS, new BoolValue(false))).
            sound(SoundEvents.MOOSHROOM_MILK.getLocation()).
            textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.MUSHROOM_STEW))).
            build());
        interactions.add(AnimalInteractionBuilder.create("stew").
            ingredient(CustomIngredient.of(Items.BOWL)).
            lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bowl/suspicious_stew"))).
            consume(new ConsumerEntry.Replace()).
            conditions(new ConditionEntry.MobCondition("EffectId", Operator.HAS, new BoolValue(true))).
            conditions(new ConditionEntry.MobCondition("Type", Operator.MATCH, new StringValue("brown"))).
            runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.MOOSHROOM_REMOVE_EFFECT.get())).
            sound(SoundEvents.MOOSHROOM_MILK_SUSPICIOUSLY.getLocation()).
            textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.SUSPICIOUS_STEW))).
            build());
        // Flowers
        interactions.add(AnimalInteractionBuilder.create("flower").
            ingredient(CustomIngredient.of(AnimalPenItemHelper.itemTag("small_flowers"))).
            consume(new ConsumerEntry.Replace()).
            conditions(new ConditionEntry.MobCondition("EffectId", Operator.HAS, new BoolValue(false))).
            conditions(new ConditionEntry.MobCondition("Type", Operator.MATCH, new StringValue("brown"))).
            runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.MOOSHROOM_SET_EFFECT.get())).
            sound(SoundEvents.MOOSHROOM_EAT.getLocation()).
            textLines(TextEntry.ready("display.animal_pen.apply_ready", CustomIngredient.of(Items.SUSPICIOUS_STEW))).
            build());
        interactions.add(AnimalInteractionBuilder.create("flower").
            ingredient(CustomIngredient.of(AnimalPenItemHelper.itemTag("small_flowers"))).
            conditions(new ConditionEntry.MobCondition("EffectId", Operator.HAS, new BoolValue(true))).
            conditions(new ConditionEntry.MobCondition("Type", Operator.MATCH, new StringValue("brown"))).
            runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.MOOSHROOM_FAILED_EFFECT.get())).
            build());
        // Attack
        interactions.add(this.generateAttackTextDisplays(PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.BEEF, Items.COOKED_BEEF, Items.LEATHER)));
        // ambient
        interactions.add(this.generateAmbientSound(SoundEvents.COW_AMBIENT));

        JsonElement json = AnimalInteractionEntry.CODEC.
            encodeStart(JsonOps.INSTANCE, AnimalInteractionEntry.of(EntityType.MOOSHROOM, interactions)).
            getOrThrow(false, IllegalStateException::new);

        Path file = basePath.resolve("mooshroom.json");
        Files.createDirectories(file.getParent());
        DataProvider.save(GSON, cache, json, file);
    }


    private void generateGoat(Path basePath, HashCache cache) throws IOException
    {
        List<AnimalInteraction> interactions = new ArrayList<>(2);

        // Food
        interactions.addAll(this.generateFood(CustomIngredient.of(Items.WHEAT)));
        // Milk Pickup
        interactions.add(AnimalInteractionBuilder.create("milk").
            ingredient(CustomIngredient.of(Items.BUCKET)).
            lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bucket/milk_bucket"))).
            consume(new ConsumerEntry.Replace()).
            sound(SoundEvents.GOAT_MILK.getLocation()).
            textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.MILK_BUCKET))).
            build());
        // Attack
        interactions.add(this.generateAttackTextDisplays(PEN_ATTACK_TOOLS,
            CustomIngredient.EMPTY));

        // ambient
        interactions.add(this.generateAmbientSound(SoundEvents.GOAT_AMBIENT));
        interactions.add(AnimalInteractionBuilder.create("ambient_screaming").
            sound(SoundEvents.GOAT_SCREAMING_AMBIENT.getLocation()).
            cooldown(new CooldownEntry.Randomized(12000, 36000)).
            build());

        JsonElement json = AnimalInteractionEntry.CODEC.
            encodeStart(JsonOps.INSTANCE, AnimalInteractionEntry.of(EntityType.GOAT, interactions)).
            getOrThrow(false, IllegalStateException::new);

        Path file = basePath.resolve("goat.json");
        Files.createDirectories(file.getParent());
        DataProvider.save(GSON, cache, json, file);
    }


    private void generateSheep(Path basePath, HashCache cache) throws IOException
    {
        List<AnimalInteraction> interactions = new ArrayList<>(18);

        // Food
        interactions.addAll(this.generateFood(CustomIngredient.of(Items.WHEAT)));

        // Shearing
        for (DyeColor value : DyeColor.values())
        {
            interactions.add(AnimalInteractionBuilder.create("shearing").
                ingredient(CustomIngredient.merge(CustomIngredient.of(Items.SHEARS),
                    CustomIngredient.of(AnimalPenTags.FORGE_SHEARS),
                    CustomIngredient.of(AnimalPenTags.COMMON_SHEARS))).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/shear/wool"), 320, true)).
                conditions(new ConditionEntry.MobCondition("Color", Operator.EQ, new IntValue(value.getId()))).
                consume(new ConsumerEntry.Damage(1)).
                cooldown(new CooldownEntry.Static(1200)).
                sound(SoundEvents.SHEEP_SHEAR.getLocation()).
                redstoneBit(2).
                runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.MOB_SET_SHEARED.get(), null, true)).
                finishFunctions(FunctionKey.of(AnimalPenFunctionRegistry.MOB_SET_SHEARED.get(), null, false)).
                textLines(TextEntry.ready("display.animal_pen.full_ready",
                    CustomIngredient.of(AnimalPenItemHelper.ITEM_BY_DYE.get(value)))).
                textLines(TextEntry.cooldown("display.animal_pen.wool_cooldown",
                    CustomIngredient.of(AnimalPenItemHelper.ITEM_BY_DYE.get(value)))).
                build());
        }

        // Dye
        interactions.add(AnimalInteractionBuilder.create("dye").
            ingredient(CustomIngredient.of(Items.WHITE_DYE,
                Items.ORANGE_DYE,
                Items.MAGENTA_DYE,
                Items.LIGHT_BLUE_DYE,
                Items.YELLOW_DYE,
                Items.LIME_DYE,
                Items.PINK_DYE,
                Items.GRAY_DYE,
                Items.LIGHT_GRAY_DYE,
                Items.CYAN_DYE,
                Items.PURPLE_DYE,
                Items.BLUE_DYE,
                Items.BROWN_DYE,
                Items.GREEN_DYE,
                Items.RED_DYE,
                Items.BLACK_DYE)).
            consume(new ConsumerEntry.Replace()).
            sound(SoundEvents.DYE_USE.getLocation()).
            runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.SHEEP_CHANGE_COLOR.get())).
            textLines(TextEntry.ready("display.animal_pen.color_ready",
                CustomIngredient.of(AnimalPenItemHelper.ITEM_BY_DYE.values().stream().map(ItemStack::new)))).
            build());

        // Attack
        interactions.add(AnimalInteractionBuilder.create("attack").
            conditions(new ConditionEntry.ProtectionCondition()).
            textLines(new TextEntry("display.animal_pen.protected",
                "display.animal_pen.full_protected",
                PEN_ATTACK_TOOLS,
                CustomIngredient.EMPTY,
                TextEntryVisibility.NOT_MATCH)).
            textLines(new TextEntry("display.animal_pen.attack",
                "display.animal_pen.full_attack",
                PEN_ATTACK_TOOLS,
                CustomIngredient.of(Items.MUTTON, Items.COOKED_MUTTON, Items.WHITE_WOOL),
                TextEntryVisibility.READY)).
            build());

        // ambient
        interactions.add(this.generateAmbientSound(SoundEvents.SHEEP_AMBIENT));

        JsonElement json = AnimalInteractionEntry.CODEC.
            encodeStart(JsonOps.INSTANCE, AnimalInteractionEntry.of(EntityType.SHEEP, interactions)).
            getOrThrow(false, IllegalStateException::new);

        Path file = basePath.resolve("sheep.json");
        Files.createDirectories(file.getParent());
        DataProvider.save(GSON, cache, json, file);
    }


    private void generateTurtle(Path basePath, HashCache cache) throws IOException
    {
        List<AnimalInteraction> interactions = new ArrayList<>(2);

        // Food
        interactions.addAll(this.generateFood(CustomIngredient.of(Items.SEAGRASS),
            true,
            List.of(new TextEntry("",
                    "display.animal_pen.scute_ready",
                    CustomIngredient.EMPTY,
                    CustomIngredient.of(Items.SCUTE),
                    TextEntryVisibility.READY),
                new TextEntry("",
                    "display.animal_pen.scute_cooldown",
                    CustomIngredient.EMPTY,
                    CustomIngredient.of(Items.SCUTE),
                    TextEntryVisibility.COOLDOWN,
                    "[cooldown]")),
            FunctionKey.of(AnimalPenFunctionRegistry.TURTLE_DROP_SCUTE.get())));

        // Egg Dropping
        interactions.add(AnimalInteractionBuilder.create("eggs").
            ingredient(CustomIngredient.of(Items.BUCKET)).
            lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bucket/turtle_egg"), 320, true)).
            cooldown(new CooldownEntry.Linear(6000, -20, 200)).
            sound(SoundEvents.TURTLE_LAY_EGG.getLocation()).
            redstoneBit(2).
            textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.TURTLE_EGG))).
            textLines(TextEntry.cooldown("display.animal_pen.egg_cooldown", CustomIngredient.of(Items.TURTLE_EGG))).
            build());

        // Attack
        interactions.add(this.generateAttackTextDisplays(AQUARIUM_ATTACK_TOOLS,
            CustomIngredient.of(Items.SEAGRASS)));

        // ambient
        interactions.add(this.generateAmbientSound(SoundEvents.TURTLE_SWIM));

        JsonElement json = AnimalInteractionEntry.CODEC.
            encodeStart(JsonOps.INSTANCE, AnimalInteractionEntry.of(EntityType.TURTLE, interactions)).
            getOrThrow(false, IllegalStateException::new);

        Path file = basePath.resolve("turtle.json");
        Files.createDirectories(file.getParent());
        DataProvider.save(GSON, cache, json, file);
    }


    private void generateFish(Path basePath,
        HashCache cache,
        EntityType<?> entityType,
        Item resultItem,
        CustomIngredient attackDrops)
        throws IOException
    {
        List<AnimalInteraction> interactions = new ArrayList<>(2);

        // Food
        interactions.addAll(this.generateFood(CustomIngredient.of(Items.KELP, Items.SEAGRASS)));
        // Water Pickup
        interactions.add(this.generateBucketable(Items.WATER_BUCKET, resultItem, 2));
        // Attack
        interactions.add(this.generateAttackTextDisplays(AQUARIUM_ATTACK_TOOLS, attackDrops));

        // ambient
        if (entityType == EntityType.COD)
        {
            interactions.add(this.generateAmbientSound(SoundEvents.COD_AMBIENT));
        }
        else if (entityType == EntityType.PUFFERFISH)
        {
            interactions.add(this.generateAmbientSound(SoundEvents.PUFFER_FISH_AMBIENT));
        }
        else if (entityType == EntityType.SALMON)
        {
            interactions.add(this.generateAmbientSound(SoundEvents.SALMON_AMBIENT));
        }
        else if (entityType == EntityType.TROPICAL_FISH)
        {
            interactions.add(this.generateAmbientSound(SoundEvents.TROPICAL_FISH_AMBIENT));
        }

        JsonElement json = AnimalInteractionEntry.CODEC.
            encodeStart(JsonOps.INSTANCE, AnimalInteractionEntry.of(entityType, interactions)).
            getOrThrow(false, IllegalStateException::new);

        Path file = basePath.resolve(entityType.arch$registryName().getPath() + ".json");
        Files.createDirectories(file.getParent());
        DataProvider.save(GSON, cache, json, file);
    }


// ---------------------------------------------------------------------
// Section: Variables
// ---------------------------------------------------------------------


    public static final CustomIngredient PEN_ATTACK_TOOLS =
        CustomIngredient.of(AnimalPenTags.ANIMAL_PEN_ATTACK_TOOLS);

    public static final CustomIngredient AQUARIUM_ATTACK_TOOLS =
        CustomIngredient.of(AnimalPenTags.AQUARIUM_ATTACK_TOOLS);

    public static final CustomIngredient AVIARY_ATTACK_TOOLS =
        CustomIngredient.of(AnimalPenTags.AVIARY_ATTACK_TOOLS);


    private final DataGenerator generator;

    private static final Gson GSON = new GsonBuilder().
        registerTypeAdapter(ResourceLocation.class, new ResourceLocation.Serializer()).
        setPrettyPrinting().
        disableHtmlEscaping().
        create();
}