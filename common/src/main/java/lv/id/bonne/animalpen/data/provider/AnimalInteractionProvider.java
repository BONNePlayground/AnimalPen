package lv.id.bonne.animalpen.data.provider;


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
import lv.id.bonne.animalpen.util.DataOrderInjection;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.DataProvider;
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
        this.pathProvider = generator.createPathProvider(DataGenerator.Target.DATA_PACK, "animal_interactions");
    }


    @Override
    public void run(CachedOutput cache) throws IOException
    {
        DataOrderInjection.injectCustomOrder();
        this.generateData(cache);
        DataOrderInjection.removeCustomOrder();
    }


    public void generateData(CachedOutput cache) throws IOException
    {
        // Default minecraft animals with custom implementations
        this.generateAxolotl(cache);
        this.generateBee(cache);
        this.generateChicken(cache);
        this.generateCow(cache);
        this.generateGoat(cache);
        this.generateMooshroom(cache);
        this.generateSheep(cache);
        this.generateTurtle(cache);
        this.generateFrog(cache);
        this.generateAllay(cache);

        // Fishes
        this.generateFish(cache, EntityType.COD, Items.COD_BUCKET,
            CustomIngredient.of(Items.COD, Items.COOKED_COD, Items.BONE_MEAL));
        this.generateFish(cache, EntityType.PUFFERFISH, Items.PUFFERFISH_BUCKET,
            CustomIngredient.of(Items.PUFFERFISH, Items.BONE_MEAL));
        this.generateFish(cache, EntityType.SALMON, Items.SALMON_BUCKET,
            CustomIngredient.of(Items.SALMON, Items.COOKED_SALMON, Items.BONE_MEAL));
        this.generateFish(cache, EntityType.TROPICAL_FISH, Items.TROPICAL_FISH_BUCKET,
            CustomIngredient.of(Items.TROPICAL_FISH, Items.BONE_MEAL));
        this.generateFish(cache, EntityType.TADPOLE, Items.TADPOLE_BUCKET,
            CustomIngredient.EMPTY);

        // Only food animals
        this.generateWithFoodAndAmbient(cache, EntityType.CAT,
            CustomIngredient.of(Items.COD, Items.SALMON),
            SoundEvents.CAT_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.STRING));
        this.generateWithFoodAndAmbient(cache, EntityType.DOLPHIN,
            CustomIngredient.of(AnimalPenItemHelper.itemTag("fishes")),
            SoundEvents.DOLPHIN_AMBIENT,
            AQUARIUM_ATTACK_TOOLS,
            CustomIngredient.of(Items.COD, Items.COOKED_COD));
        this.generateWithFoodAndAmbient(cache, EntityType.FOX,
            CustomIngredient.of(AnimalPenItemHelper.itemTag("fox_food")),
            SoundEvents.FOX_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.EMPTY);
        this.generateWithFoodAndAmbient(cache, EntityType.GLOW_SQUID,
            CustomIngredient.of(AnimalPenItemHelper.itemTag("fishes")),
            SoundEvents.GLOW_SQUID_AMBIENT,
            AQUARIUM_ATTACK_TOOLS,
            CustomIngredient.of(Items.GLOW_INK_SAC));
        this.generateWithFoodAndAmbient(cache, EntityType.HOGLIN,
            CustomIngredient.of(Items.CRIMSON_FUNGUS),
            SoundEvents.HOGLIN_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.PORKCHOP, Items.COOKED_PORKCHOP, Items.LEATHER));
        this.generateWithFoodAndAmbient(cache, EntityType.LLAMA,
            CustomIngredient.of(Items.WHEAT, Items.HAY_BLOCK),
            SoundEvents.LLAMA_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.LEATHER));
        this.generateWithFoodAndAmbient(cache, EntityType.OCELOT,
            CustomIngredient.of(Items.COD, Items.SALMON),
            SoundEvents.OCELOT_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.EMPTY);
        this.generateWithFoodAndAmbient(cache, EntityType.PANDA,
            CustomIngredient.of(Items.BAMBOO),
            SoundEvents.PANDA_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.BAMBOO));
        this.generateWithFoodAndAmbient(cache, EntityType.PIG,
            CustomIngredient.of(Items.CARROT, Items.POTATO, Items.BEETROOT),
            SoundEvents.PIG_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.PORKCHOP, Items.COOKED_PORKCHOP));
        this.generateWithFoodAndAmbient(cache, EntityType.RABBIT,
            CustomIngredient.of(Items.CARROT, Items.GOLDEN_CARROT, Items.DANDELION),
            SoundEvents.RABBIT_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.RABBIT, Items.COOKED_RABBIT, Items.RABBIT_HIDE, Items.RABBIT_FOOT));
        this.generateWithFoodAndAmbient(cache, EntityType.SQUID,
            CustomIngredient.of(AnimalPenItemHelper.itemTag("fishes")),
            SoundEvents.SQUID_AMBIENT,
            AQUARIUM_ATTACK_TOOLS,
            CustomIngredient.of(Items.INK_SAC));
        this.generateWithFoodAndAmbient(cache, EntityType.STRIDER,
            CustomIngredient.of(Items.WARPED_FUNGUS),
            SoundEvents.STRIDER_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.STRING));
        this.generateWithFoodAndAmbient(cache, EntityType.TRADER_LLAMA,
            CustomIngredient.of(Items.WHEAT, Items.HAY_BLOCK),
            SoundEvents.LLAMA_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.LEATHER));

        this.generateWithFoodAndAmbient(cache, EntityType.WOLF,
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
        this.generateWithFoodAndAmbient(cache, EntityType.DONKEY, horseFood,
            SoundEvents.DONKEY_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.LEATHER));
        this.generateWithFoodAndAmbient(cache, EntityType.HORSE, horseFood,
            SoundEvents.HORSE_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.LEATHER));
        this.generateWithFoodAndAmbient(cache, EntityType.MULE, horseFood,
            SoundEvents.MULE_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.LEATHER));
        this.generateWithFoodAndAmbient(cache, EntityType.SKELETON_HORSE, horseFood,
            SoundEvents.SKELETON_HORSE_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.BONE));
        this.generateWithFoodAndAmbient(cache, EntityType.ZOMBIE_HORSE, horseFood,
            SoundEvents.ZOMBIE_HORSE_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.ROTTEN_FLESH));

        // Entities with only ambient
        this.generateAmbient(cache, EntityType.BAT, SoundEvents.BAT_AMBIENT,
            AVIARY_ATTACK_TOOLS,
            CustomIngredient.EMPTY);
        this.generateAmbient(cache, EntityType.PARROT, SoundEvents.PARROT_AMBIENT,
            AVIARY_ATTACK_TOOLS,
            CustomIngredient.of(Items.FEATHER));
        this.generateAmbient(cache, EntityType.POLAR_BEAR, SoundEvents.POLAR_BEAR_AMBIENT,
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
            sound(soundEvent.getLocation()).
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
    public void generateWithInteractions(CachedOutput cache,
        EntityType<?> entityType,
        List<AnimalInteraction> interactions,
        String... mods)
        throws IOException
    {
        this.generateInteractionsPerEntityName(cache, entityType, interactions, mods);
    }


    /**
     * This method generates all given interactions in single `<entity>.json` file.
     */
    public void generateInteractionsPerEntityName(CachedOutput cache,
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

        Path file = this.pathProvider.json(entityType.arch$registryName());
        Files.createDirectories(file.getParent());
        DataProvider.saveStable(cache, json, file);
    }


    /**
     * This method generates given interactions in `<entity>/<interactionName>.json` file. It allows to split entity
     * interactions into multiple files, f.e. `cow/feeding.json` and `cow/milk.json`.
     */
    public void generateInteractionsPerInteractionName(CachedOutput cache,
        EntityType<?> entityType,
        String interactionName,
        List<AnimalInteraction> interactions,
        String... mods)
        throws IOException
    {
        JsonElement json = AnimalInteractionEntry.CODEC.
            encodeStart(JsonOps.INSTANCE, new AnimalInteractionEntry(Optional.of(entityType),
                Arrays.stream(mods).toList(),
                interactions)).
            getOrThrow(false, IllegalStateException::new);

        ResourceLocation entityId = entityType.arch$registryName();
        Path file = this.pathProvider.json(
            new ResourceLocation(entityId.getNamespace(), entityId.getPath() + "/" + interactionName));
        Files.createDirectories(file.getParent());
        DataProvider.saveStable(cache, json, file);
    }


// ---------------------------------------------------------------------
// Section: Private constructors
// ---------------------------------------------------------------------


    private void generateAmbient(CachedOutput cache,
        EntityType<?> entityType,
        SoundEvent soundEvent,
        CustomIngredient attackTools,
        CustomIngredient attackDrops)
        throws IOException
    {
        this.generateInteractionsPerInteractionName(cache, entityType, "attack",
            List.of(this.generateAttackTextDisplays(attackTools, attackDrops)));
        this.generateInteractionsPerInteractionName(cache, entityType, "ambient",
            List.of(this.generateAmbientSound(soundEvent)));
    }


    private void generateWithFoodAndAmbient(CachedOutput cache,
        EntityType<?> entityType,
        CustomIngredient foodItem,
        SoundEvent soundEvent,
        CustomIngredient attackTools,
        CustomIngredient attackDrops)
        throws IOException
    {
        this.generateInteractionsPerInteractionName(cache, entityType, "feeding", this.generateFood(foodItem));
        this.generateAmbient(cache, entityType, soundEvent, attackTools, attackDrops);
    }


    private void generateAxolotl(CachedOutput cache) throws IOException
    {
        this.generateInteractionsPerInteractionName(cache, EntityType.AXOLOTL, "feeding",
            this.generateFood(CustomIngredient.of(AnimalPenItemHelper.itemTag("axolotl_tempt_items")), false));
        this.generateInteractionsPerInteractionName(cache, EntityType.AXOLOTL, "bucket",
            List.of(this.generateBucketable(Items.WATER_BUCKET, Items.AXOLOTL_BUCKET, 2)));
        this.generateAmbient(cache, EntityType.AXOLOTL, SoundEvents.AXOLOTL_IDLE_WATER,
            AQUARIUM_ATTACK_TOOLS,
            CustomIngredient.EMPTY);
    }


    private void generateChicken(CachedOutput cache) throws IOException
    {
        this.generateInteractionsPerInteractionName(cache, EntityType.CHICKEN, "feeding",
            this.generateFood(CustomIngredient.of(Items.WHEAT_SEEDS,
                Items.MELON_SEEDS,
                Items.PUMPKIN_SEEDS,
                Items.BEETROOT_SEEDS)));

        this.generateInteractionsPerInteractionName(cache, EntityType.CHICKEN, "eggs",
            List.of(AnimalInteractionBuilder.create("eggs").
                ingredient(CustomIngredient.of(Items.BUCKET)).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bucket/egg"), 80, true)).
                cooldown(new CooldownEntry.Linear(6000, -20, 200)).
                sound(SoundEvents.CHICKEN_EGG.getLocation()).
                redstoneBit(2).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.EGG))).
                textLines(TextEntry.cooldown("display.animal_pen.egg_cooldown", CustomIngredient.of(Items.EGG))).
                build()));

        this.generateAmbient(cache, EntityType.CHICKEN, SoundEvents.CHICKEN_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.CHICKEN, Items.COOKED_CHICKEN, Items.FEATHER));
    }


    private void generateBee(CachedOutput cache) throws IOException
    {
        this.generateInteractionsPerInteractionName(cache, EntityType.BEE, "feeding",
            this.generateFood(CustomIngredient.of(AnimalPenItemHelper.itemTag("small_flowers"))));

        // Honey harvesting
        this.generateInteractionsPerInteractionName(cache, EntityType.BEE, "honey", List.of(
            AnimalInteractionBuilder.create("shearing").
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
                sound(SoundEvents.BOTTLE_FILL.getLocation()).
                redstoneBit(2).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.HONEY_BOTTLE))).
                textLines(new TextEntry("",
                    "display.animal_pen.requires_pollen",
                    CustomIngredient.EMPTY,
                    CustomIngredient.of(Items.HONEYCOMB),
                    TextEntryVisibility.NOT_MATCH,
                    "5")).
                build()));

        // Pollen collector
        this.generateInteractionsPerInteractionName(cache, EntityType.BEE, "pollen", List.of(
            AnimalInteractionBuilder.create("pollen").
                sound(SoundEvents.BEEHIVE_WORK.getLocation()).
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
                build()));

        this.generateAmbient(cache, EntityType.BEE, SoundEvents.BEE_POLLINATE,
            AVIARY_ATTACK_TOOLS,
            CustomIngredient.EMPTY);
    }


    private void generateCow(CachedOutput cache) throws IOException
    {
        this.generateInteractionsPerInteractionName(cache, EntityType.COW, "feeding",
            this.generateFood(CustomIngredient.of(Items.WHEAT)));

        this.generateInteractionsPerInteractionName(cache, EntityType.COW, "milk",
            List.of(AnimalInteractionBuilder.create("milk").
                ingredient(CustomIngredient.of(Items.BUCKET)).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bucket/milk_bucket"))).
                consume(new ConsumerEntry.Replace()).
                sound(SoundEvents.COW_MILK.getLocation()).
                redstoneBit(2).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.MILK_BUCKET))).
                textLines(TextEntry.cooldown("display.animal_pen.milk_cooldown", CustomIngredient.of(Items.MILK_BUCKET))).
                build()));

        this.generateAmbient(cache, EntityType.COW, SoundEvents.COW_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.BEEF, Items.COOKED_BEEF, Items.LEATHER));
    }


    private void generateMooshroom(CachedOutput cache) throws IOException
    {
        this.generateInteractionsPerInteractionName(cache, EntityType.MOOSHROOM, "feeding",
            this.generateFood(CustomIngredient.of(Items.WHEAT)));

        this.generateInteractionsPerInteractionName(cache, EntityType.MOOSHROOM, "milk",
            List.of(AnimalInteractionBuilder.create("milk").
                ingredient(CustomIngredient.of(Items.BUCKET)).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bucket/milk_bucket"))).
                consume(new ConsumerEntry.Replace()).
                sound(SoundEvents.COW_MILK.getLocation()).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.MILK_BUCKET))).
                build()));

        // Soup pickup
        this.generateInteractionsPerInteractionName(cache, EntityType.MOOSHROOM, "stew", List.of(
            AnimalInteractionBuilder.create("stew").
                ingredient(CustomIngredient.of(Items.BOWL)).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bowl/mushroom_stew"))).
                consume(new ConsumerEntry.Replace()).
                conditions(new ConditionEntry.MobCondition("EffectId", Operator.HAS, new BoolValue(false))).
                sound(SoundEvents.MOOSHROOM_MILK.getLocation()).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.MUSHROOM_STEW))).
                build(),
            AnimalInteractionBuilder.create("stew").
                ingredient(CustomIngredient.of(Items.BOWL)).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bowl/suspicious_stew"))).
                consume(new ConsumerEntry.Replace()).
                conditions(new ConditionEntry.MobCondition("EffectId", Operator.HAS, new BoolValue(true))).
                requirements(new ConditionEntry.MobCondition("Type", Operator.MATCH, new StringValue("brown"))).
                runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.MOOSHROOM_REMOVE_EFFECT.get())).
                sound(SoundEvents.MOOSHROOM_MILK_SUSPICIOUSLY.getLocation()).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.SUSPICIOUS_STEW))).
                build()));

        // Flowers
        this.generateInteractionsPerInteractionName(cache, EntityType.MOOSHROOM, "flower", List.of(
            AnimalInteractionBuilder.create("flower").
                ingredient(CustomIngredient.of(AnimalPenItemHelper.itemTag("small_flowers"))).
                consume(new ConsumerEntry.Replace()).
                conditions(new ConditionEntry.MobCondition("EffectId", Operator.HAS, new BoolValue(false))).
                requirements(new ConditionEntry.MobCondition("Type", Operator.MATCH, new StringValue("brown"))).
                runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.MOOSHROOM_SET_EFFECT.get())).
                sound(SoundEvents.MOOSHROOM_EAT.getLocation()).
                ordering(ORDER_EXTRA).
                textLines(TextEntry.ready("display.animal_pen.apply_ready", CustomIngredient.of(Items.SUSPICIOUS_STEW))).
                build(),
            AnimalInteractionBuilder.create("flower").
                ingredient(CustomIngredient.of(AnimalPenItemHelper.itemTag("small_flowers"))).
                conditions(new ConditionEntry.MobCondition("EffectId", Operator.HAS, new BoolValue(true))).
                requirements(new ConditionEntry.MobCondition("Type", Operator.MATCH, new StringValue("brown"))).
                runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.MOOSHROOM_FAILED_EFFECT.get())).
                ordering(ORDER_EXTRA).
                build()));

        this.generateAmbient(cache, EntityType.MOOSHROOM, SoundEvents.COW_AMBIENT,
            PEN_ATTACK_TOOLS,
            CustomIngredient.of(Items.BEEF, Items.COOKED_BEEF, Items.LEATHER));
    }


    private void generateGoat(CachedOutput cache) throws IOException
    {
        this.generateInteractionsPerInteractionName(cache, EntityType.GOAT, "feeding",
            this.generateFood(CustomIngredient.of(Items.WHEAT)));

        this.generateInteractionsPerInteractionName(cache, EntityType.GOAT, "milk",
            List.of(AnimalInteractionBuilder.create("milk").
                ingredient(CustomIngredient.of(Items.BUCKET)).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bucket/milk_bucket"))).
                consume(new ConsumerEntry.Replace()).
                sound(SoundEvents.GOAT_MILK.getLocation()).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.MILK_BUCKET))).
                build()));

        this.generateInteractionsPerInteractionName(cache, EntityType.GOAT, "attack",
            List.of(this.generateAttackTextDisplays(PEN_ATTACK_TOOLS, CustomIngredient.EMPTY)));

        this.generateInteractionsPerInteractionName(cache, EntityType.GOAT, "ambient", List.of(
            this.generateAmbientSound(SoundEvents.GOAT_AMBIENT),
            AnimalInteractionBuilder.create("ambient_screaming").
                sound(SoundEvents.GOAT_SCREAMING_AMBIENT.getLocation()).
                cooldown(new CooldownEntry.Randomized(12000, 36000)).
                ordering(ORDER_AMBIENT).
                build()));
    }


    private void generateSheep(CachedOutput cache) throws IOException
    {
        this.generateInteractionsPerInteractionName(cache, EntityType.SHEEP, "feeding",
            this.generateFood(CustomIngredient.of(Items.WHEAT)));

        this.generateInteractionsPerInteractionName(cache, EntityType.SHEEP, "dye",
            List.of(AnimalInteractionBuilder.create("dye").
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
                ordering(ORDER_EXTRA).
                textLines(TextEntry.ready("display.animal_pen.color_ready",
                    CustomIngredient.of(AnimalPenItemHelper.ITEM_BY_DYE.values().stream().map(ItemStack::new)))).
                build()));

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
                    CustomIngredient.of(AnimalPenTags.FORGE_SHEARS),
                    CustomIngredient.of(AnimalPenTags.COMMON_SHEARS))).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/shear/wool"), 320, true)).
                requirements(colorRequirement).
                consume(new ConsumerEntry.Damage(1)).
                cooldown(new CooldownEntry.Static(1200)).
                sound(SoundEvents.SHEEP_SHEAR.getLocation()).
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

        this.generateInteractionsPerInteractionName(cache, EntityType.SHEEP, "shearing", shearing);
        this.generateInteractionsPerInteractionName(cache, EntityType.SHEEP, "attack", attack);

        this.generateInteractionsPerInteractionName(cache, EntityType.SHEEP, "ambient",
            List.of(this.generateAmbientSound(SoundEvents.SHEEP_AMBIENT)));
    }


    private void generateTurtle(CachedOutput cache) throws IOException
    {
        this.generateInteractionsPerInteractionName(cache, EntityType.TURTLE, "feeding",
            this.generateFood(CustomIngredient.of(Items.SEAGRASS),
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

        this.generateInteractionsPerInteractionName(cache, EntityType.TURTLE, "eggs",
            List.of(AnimalInteractionBuilder.create("eggs").
                ingredient(CustomIngredient.of(Items.BUCKET)).
                lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/bucket/turtle_egg"), 320, true)).
                cooldown(new CooldownEntry.Linear(6000, -20, 200)).
                sound(SoundEvents.TURTLE_LAY_EGG.getLocation()).
                redstoneBit(2).
                ordering(ORDER_PRODUCE).
                textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(Items.TURTLE_EGG))).
                textLines(TextEntry.cooldown("display.animal_pen.egg_cooldown", CustomIngredient.of(Items.TURTLE_EGG))).
                build()));

        this.generateAmbient(cache, EntityType.TURTLE, SoundEvents.TURTLE_SWIM,
            AQUARIUM_ATTACK_TOOLS,
            CustomIngredient.of(Items.SEAGRASS));
    }


    private void generateFish(CachedOutput cache,
        EntityType<?> entityType,
        Item resultItem,
        CustomIngredient attackDrops)
        throws IOException
    {
        if (entityType != EntityType.TADPOLE)
        {
            this.generateInteractionsPerInteractionName(cache, entityType, "feeding",
                this.generateFood(CustomIngredient.of(Items.KELP, Items.SEAGRASS)));
        }

        this.generateInteractionsPerInteractionName(cache, entityType, "bucket",
            List.of(this.generateBucketable(Items.WATER_BUCKET, resultItem, 2)));

        SoundEvent ambientSound;

        if (entityType == EntityType.COD)
        {
            ambientSound = SoundEvents.COD_AMBIENT;
        }
        else if (entityType == EntityType.PUFFERFISH)
        {
            ambientSound = SoundEvents.PUFFER_FISH_AMBIENT;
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

        this.generateAmbient(cache, entityType, ambientSound, AQUARIUM_ATTACK_TOOLS, attackDrops);
    }


    private void generateFrog(CachedOutput cache) throws IOException
    {
        this.generateInteractionsPerInteractionName(cache, EntityType.FROG, "feeding",
            this.generateFood(CustomIngredient.of(Items.SLIME_BALL)));

        this.generateInteractionsPerInteractionName(cache, EntityType.FROG, "froglight", List.of(
            this.generateFroglight("minecraft:temperate", Items.OCHRE_FROGLIGHT),
            this.generateFroglight("minecraft:warm", Items.PEARLESCENT_FROGLIGHT),
            this.generateFroglight("minecraft:cold", Items.VERDANT_FROGLIGHT)));

        this.generateAmbient(cache, EntityType.FROG, SoundEvents.FROG_AMBIENT,
            CustomIngredient.merge(PEN_ATTACK_TOOLS, AQUARIUM_ATTACK_TOOLS),
            CustomIngredient.EMPTY);
    }


    private AnimalInteraction generateFroglight(String variant, Item froglight)
    {
        return AnimalInteractionBuilder.create("froglight").
            ingredient(CustomIngredient.of(Items.MAGMA_BLOCK)).
            lootEntry(LootEntry.of(AnimalPen.resourceOf("animal_interactions/magma_cube/froglight"))).
            consume(new ConsumerEntry.Consume(true)).
            requirements(new ConditionEntry.MobCondition("variant", Operator.MATCH, new StringValue(variant))).
            cooldown(new CooldownEntry.Linear(6000, -20, 200)).
            sound(SoundEvents.FROG_EAT.getLocation()).
            redstoneBit(2).
            ordering(ORDER_PRODUCE).
            textLines(TextEntry.ready("display.animal_pen.full_ready", CustomIngredient.of(froglight))).
            textLines(TextEntry.cooldown("display.animal_pen.frog_light_cooldown", CustomIngredient.of(froglight))).
            build();
    }


    private void generateAllay(CachedOutput cache) throws IOException
    {
        CustomIngredient food = CustomIngredient.of(Items.AMETHYST_SHARD);

        this.generateInteractionsPerInteractionName(cache, EntityType.ALLAY, "feeding",
            List.of(AnimalInteractionBuilder.create("feeding").
                ingredient(food).
                consume(new ConsumerEntry.Consume(true)).
                conditions(new ConditionEntry.AmountCondition(Operator.LT, -1)).
                runFunctions(FunctionKey.of(AnimalPenFunctionRegistry.DUPLICATE.get())).
                cooldown(new CooldownEntry.Linear(1160, 20, 6000)).
                textLines(TextEntry.ready("display.animal_pen.food_ready", food)).
                textLines(TextEntry.cooldown("display.animal_pen.food_cooldown", food)).
                sound(SoundEvents.AMETHYST_BLOCK_CHIME.getLocation()).
                redstoneBit(1).
                ordering(ORDER_FEEDING).
                build()));

        this.generateAmbient(cache, EntityType.ALLAY, SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM,
            AVIARY_ATTACK_TOOLS,
            CustomIngredient.EMPTY);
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


    protected final DataGenerator.PathProvider pathProvider;
}