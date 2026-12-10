//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest;


import java.util.List;
import java.util.Optional;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.config.Configuration;
import lv.id.bonne.animalpen.gametest.util.PenFixture;
import lv.id.bonne.animalpen.gametest.util.PenKind;
import lv.id.bonne.animalpen.gametest.util.TestPlayers;
import lv.id.bonne.animalpen.interaction.cooldown.CooldownEntry;
import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import lv.id.bonne.animalpen.registries.AnimalPenInteractionRegistry;
import lv.id.bonne.animalpen.registries.AnimalPensItemRegistry;
import lv.id.bonne.animalpen.util.AnimalPenCompoundTags;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.TropicalFish;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.phys.AABB;

import static lv.id.bonne.animalpen.gametest.util.Checks.assertEquals;
import static lv.id.bonne.animalpen.gametest.util.Checks.assertFalse;
import static lv.id.bonne.animalpen.gametest.util.Checks.assertTrue;


/**
 * Behaviour that the generic interaction tests cannot see, because they only check that an interaction runs, what
 * it uses up and that it starts a cooldown. Each test here was added after breaking that behaviour on purpose and
 * seeing every other test still pass.
 */
public class FeatureGameTests
{
    /**
     * Shearing loot is rolled once per sheep: 8 sheep give at least 8 wool, not the 1 to 3 of a single roll.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void shearingLootRollsPerSheep(GameTestHelper helper)
    {
        ItemStack storage = PenFixture.createStorage(helper.getLevel(), PenKind.PEN, EntityType.SHEEP, 8);
        storage.getOrCreateTag().getCompound(AnimalPenCompoundTags.TAG_ANIMAL).
            putByte("Color", (byte) DyeColor.WHITE.getId());
        penWithStorage(helper, PenKind.PEN, storage);
        PenFixture.clearDroppedItems(helper);

        ServerPlayer player = TestPlayers.create(helper, "LootTester");

        assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(Items.SHEARS)), "8 sheep could not be sheared");

        int wool = PenFixture.countDropped(helper, Items.WHITE_WOOL) +
            player.getInventory().countItem(Items.WHITE_WOOL);
        assertTrue(wool >= 8, "8 sheep gave only " + wool + " wool: loot is not rolled per sheep");

        PenFixture.clearDroppedItems(helper);
        helper.succeed();
    }


    /**
     * Linear cooldown grows (or shrinks) with the animal count and stays between base and limit.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void linearCooldownFollowsAnimalCount(GameTestHelper helper)
    {
        CooldownEntry growing = new CooldownEntry.Linear(1000, 20, 6000);
        assertEquals(1200, growing.calculateCooldown(10), "growing cooldown for 10 animals");
        assertEquals(6000, growing.calculateCooldown(1000), "growing cooldown above its limit");

        CooldownEntry shrinking = new CooldownEntry.Linear(1200, -4, 4);
        assertEquals(800, shrinking.calculateCooldown(100), "shrinking cooldown for 100 animals");
        assertEquals(4, shrinking.calculateCooldown(1000), "shrinking cooldown below its limit");

        helper.succeed();
    }


    /**
     * Feeding counts only an even number of animals ({@code even_entity_count}): 5 cows use 4 wheat and get the
     * cooldown of 4 cows.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void feedingCountsEvenAnimals(GameTestHelper helper)
    {
        AnimalInteraction feeding = interaction(EntityType.COW, "feeding");

        assertTrue(feeding.even(), "Cow feeding does not use even_entity_count any more, pick another interaction");
        assertTrue(feeding.cooldown() != null &&
                feeding.cooldown().calculateCooldown(4) != feeding.cooldown().calculateCooldown(5),
            "Cow feeding cooldown does not depend on the count, so 4 and 5 cows cannot be told apart");

        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 5);
        ServerPlayer player = TestPlayers.create(helper, "EvenFeeder");

        assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(Items.WHEAT, 16)), "5 cows could not be fed");
        assertEquals(12, player.getItemInHand(InteractionHand.MAIN_HAND).getCount(), "wheat left after feeding 5 cows");
        assertEquals(feeding.cooldown().calculateCooldown(4), PenFixture.cooldowns(pen).getInt("feeding"),
            "feeding cooldown of 5 cows (should be the one for 4)");

        helper.succeed();
    }


    /**
     * A flower gives a brown mooshroom the flower's stew effect; a bowl then gives suspicious stew with that effect
     * and clears it from the mooshroom.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void brownMooshroomStoresAndGivesStewEffect(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = penWithStorage(helper, PenKind.PEN, mooshroomStorage(helper, "brown"));
        ServerPlayer player = TestPlayers.create(helper, "StewTester");
        FlowerBlock flower = (FlowerBlock) Blocks.DANDELION;
        int effectId = MobEffect.getId(flower.getSuspiciousStewEffect());

        assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(Items.DANDELION)),
            "Brown mooshroom did not take a dandelion");
        assertTrue(PenFixture.animalTag(pen).contains("EffectId"), "Brown mooshroom got no stew effect from a dandelion");
        assertEquals(effectId, PenFixture.animalTag(pen).getByte("EffectId"), "stew effect id after a dandelion");

        player.getInventory().clearContent();
        PenFixture.clearDroppedItems(helper);

        assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(Items.BOWL)), "Brown mooshroom gave no stew");

        ItemStack stew = findItem(helper, player, Items.SUSPICIOUS_STEW);
        assertFalse(stew.isEmpty(), "Bowl on a brown mooshroom with an effect gave no suspicious stew");

        ListTag effects = stew.getOrCreateTag().getList("Effects", Tag.TAG_COMPOUND);
        assertFalse(effects.isEmpty(), "Suspicious stew has no effect");
        assertEquals(effectId, effects.getCompound(0).getByte("EffectId"), "effect of the suspicious stew");
        assertFalse(PenFixture.animalTag(pen).contains("EffectId"),
            "Brown mooshroom kept its stew effect after giving suspicious stew");

        PenFixture.clearDroppedItems(helper);
        helper.succeed();
    }


    /**
     * Flower interactions require a brown mooshroom: a red one refuses the flower and gets no effect.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void redMooshroomRefusesFlowers(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = penWithStorage(helper, PenKind.PEN, mooshroomStorage(helper, "red"));
        ServerPlayer player = TestPlayers.create(helper, "StewTester");

        PenFixture.useOnPen(helper, player, new ItemStack(Items.DANDELION));

        assertFalse(PenFixture.animalTag(pen).contains("EffectId"), "Red mooshroom got a stew effect from a dandelion");
        assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.DANDELION),
            "Red mooshroom took the dandelion");

        helper.succeed();
    }


    /**
     * Dye changes the colour of sheep in the pen, from a player and from a dispenser.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void dyeChangesSheepColour(GameTestHelper helper)
    {
        ItemStack storage = PenFixture.createStorage(helper.getLevel(), PenKind.PEN, EntityType.SHEEP, 4);
        storage.getOrCreateTag().getCompound(AnimalPenCompoundTags.TAG_ANIMAL).
            putByte("Color", (byte) DyeColor.WHITE.getId());
        AbstractAnimalPenBlockEntity pen = penWithStorage(helper, PenKind.PEN, storage);
        ServerPlayer player = TestPlayers.create(helper, "Dyer");

        assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(Items.RED_DYE)), "Sheep could not be dyed red");
        assertEquals(DyeColor.RED.getId(), PenFixture.animalTag(pen).getByte("Color"), "sheep colour after red dye");

        DispenserBlockEntity dispenser = PenFixture.placeDispenser(helper);
        dispenser.setItem(0, new ItemStack(Items.BLUE_DYE));

        assertTrue(pen.interactWithPen(helper.getLevel(), dispenser, 0, dispenser.getItem(0)).success(),
            "Dispenser could not dye sheep blue");
        assertEquals(DyeColor.BLUE.getId(), PenFixture.animalTag(pen).getByte("Color"),
            "sheep colour after blue dye from a dispenser");

        helper.succeed();
    }


    /**
     * A tropical fish taken out with a water bucket keeps its variant in the bucket, from a player and from a
     * dispenser.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void fishBucketKeepsVariant(GameTestHelper helper)
    {
        int variant = TropicalFish.COMMON_VARIANTS[5];
        ItemStack storage = PenFixture.createStorage(helper.getLevel(), PenKind.AQUARIUM, EntityType.TROPICAL_FISH, 4);
        storage.getOrCreateTag().getCompound(AnimalPenCompoundTags.TAG_ANIMAL).putInt("Variant", variant);
        AbstractAnimalPenBlockEntity aquarium = penWithStorage(helper, PenKind.AQUARIUM, storage);
        ServerPlayer player = TestPlayers.create(helper, "Fisher");

        assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(Items.WATER_BUCKET)),
            "Tropical fish could not be taken out with a water bucket");
        checkFishBucket(player.getItemInHand(InteractionHand.MAIN_HAND), variant, "player");

        DispenserBlockEntity dispenser = PenFixture.placeDispenser(helper);
        dispenser.setItem(0, new ItemStack(Items.WATER_BUCKET));

        assertTrue(aquarium.interactWithPen(helper.getLevel(), dispenser, 0, dispenser.getItem(0)).success(),
            "Dispenser could not take a tropical fish out");
        checkFishBucket(dispenser.getItem(0), variant, "dispenser");

        helper.succeed();
    }


    /**
     * Baby animals cannot be caught.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void babyAnimalsAreRefused(GameTestHelper helper)
    {
        ServerPlayer player = TestPlayers.create(helper, "BabyCatcher");
        Cow calf = helper.spawn(EntityType.COW, CATCH_POS);

        try
        {
            calf.setBaby(true);
            PenFixture.clickEntity(player, calf, new ItemStack(AnimalPensItemRegistry.ANIMAL_CAGE.get()));

            assertFalse(calf.isRemoved(), "Calf was caught");
            assertEquals(0, PenFixture.storedAmount(player.getItemInHand(InteractionHand.MAIN_HAND)), "calves in cage");
        }
        finally
        {
            calf.discard();
        }

        helper.succeed();
    }


    /**
     * A cage that holds the maximal animal count catches no more.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void fullCageRefusesAnimals(GameTestHelper helper)
    {
        Configuration config = AnimalPen.config();
        long previousMaximum = config.getMaximalAnimalCount();
        ServerPlayer player = TestPlayers.create(helper, "FullCatcher");
        Cow cow = helper.spawn(EntityType.COW, CATCH_POS);

        // Config is global, but test methods run one at a time on the server thread, so this stays local.
        config.setMaximalAnimalCount(2);

        try
        {
            PenFixture.clickEntity(player, cow,
                PenFixture.createStorage(helper.getLevel(), PenKind.PEN, EntityType.COW, 2));

            assertFalse(cow.isRemoved(), "Full cage caught another cow");
            assertEquals(2, PenFixture.storedAmount(player.getItemInHand(InteractionHand.MAIN_HAND)),
                "cows in the full cage");
        }
        finally
        {
            config.setMaximalAnimalCount(previousMaximum);
            cow.discard();
        }

        helper.succeed();
    }


    /**
     * A released animal does not wear equipment stored with it, so the equipment cannot be duplicated.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void releasedAnimalHasNoEquipment(GameTestHelper helper)
    {
        ItemStack cage = PenFixture.createStorage(helper.getLevel(), PenKind.PEN, EntityType.COW, 1);
        ListTag handItems = new ListTag();
        handItems.add(new ItemStack(Items.DIAMOND_SWORD).save(new CompoundTag()));
        handItems.add(new CompoundTag());
        cage.getOrCreateTag().getCompound(AnimalPenCompoundTags.TAG_ANIMAL).put("HandItems", handItems);

        ServerPlayer player = TestPlayers.create(helper, "Releaser");
        player.setItemInHand(InteractionHand.MAIN_HAND, cage);
        helper.setBlock(RELEASE_FLOOR, Blocks.STONE);
        PenFixture.setCrouching(player, true);

        List<Cow> released = List.of();

        try
        {
            PenFixture.useItemOnTop(helper, player, RELEASE_FLOOR);
            released = helper.getLevel().getEntitiesOfClass(Cow.class,
                new AABB(helper.absolutePos(RELEASE_FLOOR.above())).inflate(2));

            assertEquals(1, released.size(), "released cows");
            assertTrue(released.get(0).getMainHandItem().isEmpty(),
                "Released cow holds " + released.get(0).getMainHandItem() + " that was stored with it");
        }
        finally
        {
            released.forEach(Cow::discard);
            PenFixture.setCrouching(player, false);
        }

        helper.succeed();
    }


    /**
     * A real dispenser, powered by redstone, feeds the pen in front of it (DispenserMixin). The interaction tests
     * call the pen directly, so they do not go through the dispenser itself.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void poweredDispenserFeedsPen(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 4);
        DispenserBlockEntity dispenser = PenFixture.placeDispenser(helper);
        dispenser.setItem(0, new ItemStack(Items.WHEAT, 16));

        helper.setBlock(PenFixture.DISPENSER_POS.south(), Blocks.REDSTONE_BLOCK);

        helper.succeedWhen(() ->
        {
            assertTrue(pen.getAnimalCount() > 4, "Powered dispenser did not feed the cows");
            assertEquals(12, dispenser.getItem(0).getCount(), "wheat left in the dispenser");
            assertEquals(0, PenFixture.countDropped(helper, Items.WHEAT), "wheat shot out of the dispenser");
        });
    }


    private static void checkFishBucket(ItemStack bucket, int variant, String who)
    {
        assertTrue(bucket.is(Items.TROPICAL_FISH_BUCKET), who + " got " + bucket + " instead of a tropical fish bucket");
        assertTrue(bucket.hasTag() && bucket.getTag().contains(TropicalFish.BUCKET_VARIANT_TAG),
            "Tropical fish bucket from " + who + " has no fish variant");
        assertEquals(variant, bucket.getTag().getInt(TropicalFish.BUCKET_VARIANT_TAG),
            "fish variant in the bucket from " + who);
    }


    private static AbstractAnimalPenBlockEntity penWithStorage(GameTestHelper helper, PenKind kind, ItemStack storage)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.placePen(helper, kind);
        PenFixture.fill(pen, storage);
        return pen;
    }


    /**
     * Storage with 4 mooshrooms of the given type; the type is the 1.18.2 save key {@code Type}.
     */
    private static ItemStack mooshroomStorage(GameTestHelper helper, String type)
    {
        ItemStack storage = PenFixture.createStorage(helper.getLevel(), PenKind.PEN, EntityType.MOOSHROOM, 4);
        storage.getOrCreateTag().getCompound(AnimalPenCompoundTags.TAG_ANIMAL).putString("Type", type);
        return storage;
    }


    private static AnimalInteraction interaction(EntityType<?> type, String id)
    {
        Optional<AnimalInteraction> found = Optional.ofNullable(AnimalPenInteractionRegistry.get(type)).
            flatMap(list -> list.stream().filter(interaction -> id.equals(interaction.id())).findFirst());

        assertTrue(found.isPresent(), "No '" + id + "' interaction for " + type);
        return found.get();
    }


    /**
     * First stack of the item in the player's inventory, or dropped near the pen.
     */
    private static ItemStack findItem(GameTestHelper helper, ServerPlayer player, Item item)
    {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++)
        {
            if (player.getInventory().getItem(i).is(item))
            {
                return player.getInventory().getItem(i);
            }
        }

        return PenFixture.droppedStacks(helper, item).stream().findFirst().orElse(ItemStack.EMPTY);
    }


    /**
     * Where animals to catch are spawned.
     */
    private static final BlockPos CATCH_POS = new BlockPos(5, 2, 5);

    /**
     * Block that animals are released on, away from the pen.
     */
    private static final BlockPos RELEASE_FLOOR = new BlockPos(6, 1, 1);
}
