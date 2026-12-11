//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest;


import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.config.Configuration;
import lv.id.bonne.animalpen.gametest.util.Checks;
import lv.id.bonne.animalpen.data.saveddata.IndividualPenStorage;
import lv.id.bonne.animalpen.gametest.util.PenFixture;
import lv.id.bonne.animalpen.gametest.util.PenKind;
import lv.id.bonne.animalpen.gametest.util.TestPlayers;
import lv.id.bonne.animalpen.items.component.StoredMobVariantKey;
import lv.id.bonne.animalpen.registries.AnimalPenDataComponentRegistry;
import lv.id.bonne.animalpen.registries.AnimalPensItemRegistry;
import lv.id.bonne.animalpen.util.AnimalPenCompoundTags;
import lv.id.bonne.animalpen.util.AnimalPenVariantHelper;
import net.minecraft.core.BlockPos;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static lv.id.bonne.animalpen.gametest.util.Checks.assertEquals;
import static lv.id.bonne.animalpen.gametest.util.Checks.assertFalse;
import static lv.id.bonne.animalpen.gametest.util.Checks.assertTrue;


/**
 * Tests for the life of animals in storage items and pens: catching, releasing, depositing, splitting, saving,
 * breaking, count limit, cooldowns and redstone output.
 */
public class PenLifecycleGameTests
{
    /**
     * Empty cage catches animals one by one, and releases them one by one until it is empty again.
     */
    @GameTest(maxTicks = 100)
    public void catchAndReleaseAnimals(GameTestHelper helper)
    {
        ServerPlayer player = TestPlayers.create(helper, "PenCatcher");
        ItemStack cage = new ItemStack(AnimalPensItemRegistry.ANIMAL_CAGE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, cage);

        for (int caught = 1; caught <= 2; caught++)
        {
            Cow cow = helper.spawn(EntityTypes.COW, CATCH_POS);
            InteractionResult result = player.interactOn(cow, InteractionHand.MAIN_HAND, Vec3.ZERO);

            assertTrue(result.consumesAction(), "Cage did not catch cow #" + caught + ": " + result);
            assertTrue(cow.isRemoved(), "Caught cow #" + caught + " is still in the world");
            assertEquals(caught, PenFixture.storedAmount(hand(player)), "cows in cage");
        }

        assertTrue(PenFixture.storedEntityId(hand(player)).equals("minecraft:cow"),
            "Cage stores " + PenFixture.storedEntityId(hand(player)) + " instead of minecraft:cow");
        assertTrue(hand(player).has(AnimalPenDataComponentRegistry.MOB_VARIANT_KEY.get()),
            "Cage has no variant storage after catching");

        helper.setBlock(RELEASE_FLOOR, Blocks.STONE);
        PenFixture.setCrouching(player, true);

        try
        {
            for (int left = 1; left >= 0; left--)
            {
                PenFixture.useItemOnTop(helper, player, RELEASE_FLOOR);
                assertEquals(left, PenFixture.storedAmount(hand(player)), "cows in cage after release");
            }

            assertEquals(2, releasedCows(helper).size(), "released cows");
            assertTrue(hand(player).is(AnimalPensItemRegistry.ANIMAL_CAGE.get()), "Cage disappeared after release");
            assertTrue(PenFixture.storedEntityId(hand(player)).isEmpty(), "Empty cage still stores an animal");
            assertFalse(hand(player).has(AnimalPenDataComponentRegistry.MOB_VARIANT_KEY.get()),
                "Empty cage still points to variant storage");
        }
        finally
        {
            releasedCows(helper).forEach(Cow::discard);
        }

        helper.succeed();
    }


    /**
     * A cage holding one kind of animal refuses another kind, and a storage item refuses animals of other
     * containers.
     */
    @GameTest(maxTicks = 100)
    public void storageRefusesWrongAnimals(GameTestHelper helper)
    {
        ServerPlayer player = TestPlayers.create(helper, "PenCatcher");
        Pig pig = helper.spawn(EntityTypes.PIG, CATCH_POS);
        Cow cow = helper.spawn(EntityTypes.COW, CATCH_POS.east());

        try
        {
            player.setItemInHand(InteractionHand.MAIN_HAND,
                PenFixture.createStorage(helper.getLevel(), PenKind.PEN, EntityTypes.COW, 1));
            player.interactOn(pig, InteractionHand.MAIN_HAND, Vec3.ZERO);

            assertFalse(pig.isRemoved(), "Cage with a cow caught a pig");
            assertEquals(1, PenFixture.storedAmount(hand(player)), "cows in cage after trying to catch a pig");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AnimalPensItemRegistry.BIRD_CATCHER.get()));
            player.interactOn(cow, InteractionHand.MAIN_HAND, Vec3.ZERO);

            assertFalse(cow.isRemoved(), "Bird catcher caught a cow");
            assertEquals(0, PenFixture.storedAmount(hand(player)), "animals in bird catcher");
        }
        finally
        {
            pig.discard();
            cow.discard();
        }

        helper.succeed();
    }


    /**
     * Cage goes into an empty pen, a cage of the same animal merges into it, a cage of another animal is refused,
     * crouching with an empty cage takes half, and crouching with an empty hand takes the cage out.
     */
    @GameTest(maxTicks = 100)
    public void depositMergeSplitAndTakeOut(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.placePen(helper, PenKind.PEN);
        ServerPlayer player = TestPlayers.create(helper, "PenTester");

        assertTrue(PenFixture.useOnPen(helper, player, cowCage(helper, 2)), "Cage was not put into empty pen");
        assertEquals(2, pen.getAnimalCount(), "cows in pen after deposit");
        assertTrue(hand(player).isEmpty(), "Player still holds deposited cage");

        assertTrue(PenFixture.useOnPen(helper, player, cowCage(helper, 3)), "Cage of cows did not merge into pen");
        assertEquals(5, pen.getAnimalCount(), "cows in pen after merge");
        assertEquals(0, PenFixture.storedAmount(hand(player)), "cows left in merged cage");
        assertTrue(PenFixture.storedEntityId(hand(player)).isEmpty(), "Merged cage still stores an animal");

        ItemStack pigCage = PenFixture.createStorage(helper.getLevel(), PenKind.PEN, EntityTypes.PIG, 1);
        assertFalse(PenFixture.useOnPen(helper, player, pigCage), "Cage of pigs merged into pen of cows");
        assertEquals(5, pen.getAnimalCount(), "cows in pen after trying to merge pigs");
        assertEquals(1, PenFixture.storedAmount(hand(player)), "pigs in refused cage");

        PenFixture.setCrouching(player, true);

        assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(AnimalPensItemRegistry.ANIMAL_CAGE.get())),
            "Crouching with empty cage did not split the pen");
        assertEquals(3, pen.getAnimalCount(), "cows in pen after split");
        assertEquals(2, PenFixture.storedAmount(hand(player)), "cows in cage after split");
        assertTrue(PenFixture.storedEntityId(hand(player)).equals("minecraft:cow"),
            "Split cage stores " + PenFixture.storedEntityId(hand(player)) + " instead of minecraft:cow");

        PenFixture.useOnPen(helper, player, ItemStack.EMPTY);
        assertTrue(pen.getInventory().isEmpty(), "Crouching with empty hand did not take the cage out");
        assertEquals(3, PenFixture.storedAmount(hand(player)), "cows in taken out cage");

        helper.succeed();
    }


    /**
     * Pen state survives saving and loading.
     */
    @GameTest(maxTicks = 100)
    public void saveAndLoadKeepsPenState(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityTypes.COW, 6);
        UUID owner = UUID.randomUUID();

        pen.setOwner(owner);
        pen.setProtectedAmount(2);
        pen.setAnimalDisplaySize(3);
        // Pen has no cooldowns yet, so add one to the stored animal data.
        CompoundTag cooldowns = new CompoundTag();
        cooldowns.putLong("feeding", 500);
        PenFixture.editStorage(PenFixture.storage(pen), tag -> tag.getCompoundOrEmpty(AnimalPenCompoundTags.TAG_ANIMAL_DATA).
            put(AnimalPenCompoundTags.TAG_COOLDOWN, cooldowns));

        CompoundTag saved = pen.saveWithoutMetadata(helper.getLevel().registryAccess());

        helper.setBlock(PenFixture.SECOND_PEN_POS, PenKind.PEN.block());
        BlockEntity blockEntity = helper.getBlockEntity(PenFixture.SECOND_PEN_POS, BlockEntity.class);

        if (!(blockEntity instanceof AbstractAnimalPenBlockEntity loaded))
        {
            throw Checks.failure("Second pen has no animal pen block entity");
        }

        loaded.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved));

        assertEquals(6, loaded.getAnimalCount(), "loaded animal count");
        assertTrue(loaded.getOwner().filter(owner::equals).isPresent(), "Loaded pen lost its owner");
        assertEquals(2, loaded.getProtectedAmount(), "loaded protected amount");
        assertEquals(3, loaded.getAnimalDisplaySize(), "loaded display size");
        assertEquals(500, PenFixture.cooldowns(loaded).getLongOr("feeding", 0L), "loaded feeding cooldown");
        assertTrue(loaded.getStoredAnimal().map(Mob::getType).filter(EntityTypes.COW::equals).isPresent(),
            "Loaded pen does not hold a cow");

        helper.succeed();
    }


    /**
     * The stored animal's own data (sheep colour) and the pen's animal data survive saving and loading.
     */
    @GameTest(maxTicks = 100)
    public void saveAndLoadKeepsAnimalProperties(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityTypes.SHEEP, 3);

        PenFixture.editStorage(PenFixture.storage(pen), tag ->
        {
            tag.getCompoundOrEmpty(AnimalPenCompoundTags.TAG_ANIMAL).putByte("Color", (byte) DyeColor.BLACK.getId());
            tag.getCompoundOrEmpty(AnimalPenCompoundTags.TAG_ANIMAL_DATA).
                putInt(AnimalPenCompoundTags.TAG_LAST_FEEDING_AMOUNT, 2);
        });

        CompoundTag saved = pen.saveWithoutMetadata(helper.getLevel().registryAccess());
        AbstractAnimalPenBlockEntity loaded = secondPen(helper);
        loaded.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved));

        assertEquals(3, loaded.getAnimalCount(), "loaded sheep count");
        assertEquals(DyeColor.BLACK.getId(), PenFixture.animalTag(loaded).getByteOr("Color", (byte) 0), "loaded sheep colour");
        assertTrue(loaded.getStoredAnimal().
                filter(animal -> animal instanceof Sheep sheep && sheep.getColor() == DyeColor.BLACK).isPresent(),
            "Loaded pen does not hold a black sheep");
        assertEquals(2, PenFixture.storageTag(loaded).getCompoundOrEmpty(AnimalPenCompoundTags.TAG_ANIMAL_DATA).
            getIntOr(AnimalPenCompoundTags.TAG_LAST_FEEDING_AMOUNT, 0), "loaded last feeding amount");

        helper.succeed();
    }


    /**
     * Splitting a pen copies its cooldowns into the new cage, so the cage cannot be fed again in another pen
     * before the cooldown ends.
     */
    @GameTest(maxTicks = 100)
    public void splitCopiesCooldowns(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityTypes.COW, 6);
        ServerPlayer player = TestPlayers.create(helper, "PenTester");
        setCooldowns(PenFixture.storage(pen), cooldownTag("feeding", 500));

        PenFixture.setCrouching(player, true);
        assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(AnimalPensItemRegistry.ANIMAL_CAGE.get())),
            "Crouching with empty cage did not split the pen");

        assertEquals(3, PenFixture.storedAmount(hand(player)), "cows in cage after split");
        assertEquals(500, cageCooldowns(hand(player)).getLongOr("feeding", 0L), "feeding cooldown in split cage");
        assertEquals(500, PenFixture.cooldowns(pen).getLongOr("feeding", 0L), "feeding cooldown left in pen");

        helper.succeed();
    }


    /**
     * Depositing a cage keeps the longer cooldown of the pen and the cage for each interaction, so depositing
     * cannot skip a cooldown.
     */
    @GameTest(maxTicks = 100)
    public void mergeKeepsLongerCooldown(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityTypes.COW, 2);
        ServerPlayer player = TestPlayers.create(helper, "PenTester");
        CompoundTag penCooldowns = cooldownTag("feeding", 100);
        penCooldowns.putLong("milk", 800);
        setCooldowns(PenFixture.storage(pen), penCooldowns);

        ItemStack cage = cowCage(helper, 3);
        CompoundTag cageCooldowns = cooldownTag("feeding", 900);
        cageCooldowns.putLong("milk", 50);
        setCooldowns(cage, cageCooldowns);

        assertTrue(PenFixture.useOnPen(helper, player, cage), "Cage of cows did not merge into pen");
        assertEquals(5, pen.getAnimalCount(), "cows in pen after merge");
        assertEquals(900, PenFixture.cooldowns(pen).getLongOr("feeding", 0L), "feeding cooldown after merge");
        assertEquals(800, PenFixture.cooldowns(pen).getLongOr("milk", 0L), "milk cooldown after merge");

        helper.succeed();
    }


    /**
     * Depositing a whole cage moves its variants into the pen and deletes the cage's own variant storage.
     */
    @GameTest(maxTicks = 100)
    public void mergeDeletesCageVariantStorage(GameTestHelper helper)
    {
        ServerLevel level = helper.getLevel();
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityTypes.COW, 2);
        ServerPlayer player = TestPlayers.create(helper, "PenTester");
        ItemStack cage = cowCage(helper, 2);
        Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.TRIGGERED);

        if (cow == null)
        {
            throw Checks.failure("Could not create a cow");
        }

        UUID cageStorage = null;

        try
        {
            assertTrue(AnimalPenVariantHelper.storeAnimalVariant(cage, cow, null, error -> {}),
                "Cow variant was not stored in the cage");
            cageStorage = cage.get(AnimalPenDataComponentRegistry.MOB_VARIANT_KEY.get()).key();
            level.getServer().getDataStorage().saveAndJoin();
            Path file = PenFixture.variantStorageFile(level, cageStorage);
            assertTrue(Files.exists(file), "Cage variant storage was not saved to " + file);

            assertTrue(PenFixture.useOnPen(helper, player, cage), "Cage of cows did not merge into pen");

            assertFalse(Files.exists(file), "Merged cage variant storage file was not deleted");
            assertFalse(hand(player).has(AnimalPenDataComponentRegistry.MOB_VARIANT_KEY.get()),
                "Merged cage still points to variant storage");
            assertEquals(1, AnimalPenVariantHelper.getAnimalVariants(pen.getInventory().getItem(0), level).
                map(storage -> storage.getVariants().size()).orElse(0), "variants in pen after merge");
        }
        finally
        {
            cow.discard();

            if (cageStorage != null)
            {
                IndividualPenStorage.delete(level, cageStorage);
            }

            StoredMobVariantKey penVariants =
                PenFixture.storage(pen).get(AnimalPenDataComponentRegistry.MOB_VARIANT_KEY.get());

            if (penVariants != null)
            {
                IndividualPenStorage.delete(level, penVariants.key());
            }
        }

        helper.succeed();
    }


    /**
     * Breaking the pen drops its cage with all animals inside.
     */
    @GameTest(maxTicks = 100)
    public void breakingPenDropsFilledCage(GameTestHelper helper)
    {
        PenFixture.penWith(helper, PenKind.PEN, EntityTypes.COW, 5);
        helper.setBlock(PenFixture.PEN_POS, Blocks.AIR);

        List<ItemStack> cages = PenFixture.droppedStacks(helper, AnimalPensItemRegistry.ANIMAL_CAGE.get());

        assertEquals(1, cages.size(), "dropped cages");
        assertEquals(5, PenFixture.storedAmount(cages.get(0)), "cows in dropped cage");
        assertTrue(PenFixture.storedEntityId(cages.get(0)).equals("minecraft:cow"), "Dropped cage lost its cows");

        PenFixture.clearDroppedItems(helper);
        helper.succeed();
    }


    /**
     * Feeding never grows the pen past the configured maximum, and a full pen does not take food.
     */
    @GameTest(maxTicks = 100)
    public void feedingStopsAtMaximalCount(GameTestHelper helper)
    {
        Configuration config = AnimalPen.config();
        long previousMaximum = config.getMaximalAnimalCount();

        // Config is global, but test methods run one at a time on the server thread, so this stays local.
        config.setMaximalAnimalCount(MAXIMUM);

        try
        {
            AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityTypes.COW, MAXIMUM - 1);
            ServerPlayer player = TestPlayers.create(helper, "PenTester");

            PenFixture.useOnPen(helper, player, new ItemStack(Items.WHEAT, 16));
            assertEquals(MAXIMUM, pen.getAnimalCount(), "cows after feeding one below maximum");

            PenFixture.fill(pen, PenFixture.createStorage(helper.getLevel(), PenKind.PEN, EntityTypes.COW, MAXIMUM));
            PenFixture.useOnPen(helper, player, new ItemStack(Items.WHEAT, 16));

            assertEquals(MAXIMUM, pen.getAnimalCount(), "cows after feeding a full pen");
            assertEquals(16, hand(player).getCount(), "wheat left after feeding a full pen");
        }
        finally
        {
            config.setMaximalAnimalCount(previousMaximum);
        }

        helper.succeed();
    }


    /**
     * Feeding starts a cooldown that clears the feeding redstone bit. When cooldown ends, the bit comes back and
     * animals can be fed again.
     */
    @GameTest(maxTicks = 100)
    public void feedingCooldownEndsAndRedstoneFollows(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityTypes.COW, 4);
        ServerPlayer player = TestPlayers.create(helper, "PenTester");

        assertTrue((pen.getRedStoneSignal() & ANIMAL_BIT) != 0, "Pen with animals has no animal redstone bit");
        assertTrue((pen.getRedStoneSignal() & FEEDING_BIT) != 0, "Hungry cows have no feeding redstone bit");

        assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(Items.WHEAT, 16)), "Cows could not be fed");
        long fedCount = pen.getAnimalCount();
        long cooldown = PenFixture.cooldowns(pen).getLongOr("feeding", 0L);

        assertTrue(fedCount > 4, "Feeding did not add cows");
        assertTrue(cooldown > 0, "Feeding has no cooldown");
        assertTrue((pen.getRedStoneSignal() & FEEDING_BIT) == 0, "Feeding redstone bit is set during cooldown");

        for (long tick = 0; tick <= cooldown; tick++)
        {
            pen.tick();
        }

        assertFalse(PenFixture.cooldowns(pen).contains("feeding"), "Feeding cooldown did not end");
        assertTrue((pen.getRedStoneSignal() & FEEDING_BIT) != 0, "Feeding redstone bit did not come back");

        assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(Items.WHEAT, 16)),
            "Cows could not be fed after cooldown");
        assertTrue(pen.getAnimalCount() > fedCount, "Second feeding did not add cows");

        helper.succeed();
    }


    private static ItemStack hand(ServerPlayer player)
    {
        return player.getItemInHand(InteractionHand.MAIN_HAND);
    }


    /**
     * Places an empty pen at the second pen position and returns its block entity.
     */
    private static AbstractAnimalPenBlockEntity secondPen(GameTestHelper helper)
    {
        helper.setBlock(PenFixture.SECOND_PEN_POS, PenKind.PEN.block());
        BlockEntity blockEntity = helper.getBlockEntity(PenFixture.SECOND_PEN_POS, BlockEntity.class);

        if (!(blockEntity instanceof AbstractAnimalPenBlockEntity pen))
        {
            throw Checks.failure("Second pen has no animal pen block entity");
        }

        return pen;
    }


    private static CompoundTag cooldownTag(String key, long ticks)
    {
        CompoundTag cooldowns = new CompoundTag();
        cooldowns.putLong(key, ticks);
        return cooldowns;
    }


    /**
     * Replaces the cooldowns of the animals in the storage item.
     */
    private static void setCooldowns(ItemStack storage, CompoundTag cooldowns)
    {
        PenFixture.editStorage(storage, tag -> tag.getCompoundOrEmpty(AnimalPenCompoundTags.TAG_ANIMAL_DATA).
            put(AnimalPenCompoundTags.TAG_COOLDOWN, cooldowns));
    }


    private static CompoundTag cageCooldowns(ItemStack cage)
    {
        return PenFixture.readStorage(cage).
            getCompoundOrEmpty(AnimalPenCompoundTags.TAG_ANIMAL_DATA).
            getCompoundOrEmpty(AnimalPenCompoundTags.TAG_COOLDOWN);
    }


    private static ItemStack cowCage(GameTestHelper helper, long amount)
    {
        return PenFixture.createStorage(helper.getLevel(), PenKind.PEN, EntityTypes.COW, amount);
    }


    private static List<Cow> releasedCows(GameTestHelper helper)
    {
        AABB area = new AABB(helper.absolutePos(RELEASE_FLOOR.above())).inflate(2);
        return helper.getLevel().getEntitiesOfClass(Cow.class, area);
    }


    /**
     * Where animals to catch are spawned. Away from the release spot, so caught cows are not counted as released.
     */
    private static final BlockPos CATCH_POS = new BlockPos(5, 2, 5);

    /**
     * Block that animals are released on.
     */
    private static final BlockPos RELEASE_FLOOR = new BlockPos(1, 1, 1);

    private static final long MAXIMUM = 10;

    /**
     * Bit 0 is set for any stored animal; feeding uses redstone_signal 1, which is bit 1.
     */
    private static final int ANIMAL_BIT = 1;

    private static final int FEEDING_BIT = 1 << 1;
}
