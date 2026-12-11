//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest;


import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.data.saveddata.IndividualPenStorage;
import lv.id.bonne.animalpen.gametest.util.Checks;
import lv.id.bonne.animalpen.gametest.util.PenFixture;
import lv.id.bonne.animalpen.gametest.util.PenKind;
import lv.id.bonne.animalpen.processing.function.core.TurtleScuteDrop;
import lv.id.bonne.animalpen.util.AnimalPenCompoundTags;
import lv.id.bonne.animalpen.platform.Services;
import net.minecraft.core.BlockPos;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.animal.turtle.Turtle;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.SavedDataStorage;
import net.minecraft.world.level.storage.LevelResource;

import static lv.id.bonne.animalpen.gametest.util.Checks.assertEquals;
import static lv.id.bonne.animalpen.gametest.util.Checks.assertFalse;
import static lv.id.bonne.animalpen.gametest.util.Checks.assertNoThrow;
import static lv.id.bonne.animalpen.gametest.util.Checks.assertTrue;


/**
 * Tests for bugs listed in MERGE_FIXES.md. Each test names its item, so a failure points to the open fix.
 */
public class RegressionGameTests
{
    /**
     * MERGE_FIXES 5b: loot tables can roll count 0, which gives an empty stack. Passing it to a storage below
     * the pen must not throw (Fabric: "Transfer variant may not be blank").
     */
    @GameTest(maxTicks = 100)
    public void emptyStackOverStorageDoesNotThrow(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityTypes.COW, 2);
        Container chest = placeChestBelowPen(helper);

        assertNoThrow(() -> Services.ITEM_TRANSFER.insertBellowOrDrop(helper.getLevel(),
                ItemStack.EMPTY,
                pen.getBlockPos(),
                pen.dropPosition()),
            "MERGE_FIXES 5b: inserting an empty stack into a chest below the pen threw");

        assertTrue(chest.isEmpty(), "Chest below the pen received items from an empty stack");

        // Normal stack still goes into the chest.
        Services.ITEM_TRANSFER.insertBellowOrDrop(helper.getLevel(),
            new ItemStack(Items.LEATHER, 2),
            pen.getBlockPos(),
            pen.dropPosition());
        assertEquals(2, chest.countItem(Items.LEATHER), "leather inserted into chest below the pen");

        helper.succeed();
    }


    /**
     * Turtle feeding drops one scute per added turtle, into the storage below the pen.
     */
    @GameTest(maxTicks = 100)
    public void turtleScutesGoIntoStorageBelow(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityTypes.COW, 2);
        Container chest = placeChestBelowPen(helper);
        ServerLevel level = helper.getLevel();
        Turtle turtle = EntityTypes.TURTLE.create(level, EntitySpawnReason.TRIGGERED);

        if (turtle == null)
        {
            throw Checks.failure("Could not create a turtle");
        }

        try
        {
            new TurtleScuteDrop().processFunction(level, turtle, feedingStorage(level, 3), pen.getBlockPos(), null, null);

            assertEquals(3, chest.countItem(Items.TURTLE_SCUTE), "scutes put into chest after feeding 3 turtles");
            assertEquals(0, PenFixture.countDropped(helper, Items.TURTLE_SCUTE), "scutes dropped next to the pen");
        }
        finally
        {
            turtle.discard();
        }

        helper.succeed();
    }


    /**
     * MERGE_FIXES 2 / #59: deleting variant storage removes its file, and nothing writes it back on next save.
     */
    @GameTest(maxTicks = 100)
    public void deletedVariantStorageStaysDeleted(GameTestHelper helper)
    {
        ServerLevel level = helper.getLevel();
        SavedDataStorage dataStorage = level.getServer().getDataStorage();
        UUID penId = UUID.randomUUID();
        // Since 26.1 pen data is server saved data: <world>/data/animal_pen/<pen id>.dat.
        Path file = level.getServer().getWorldPath(LevelResource.DATA).
            resolve("animal_pen").
            resolve(penId + ".dat");

        try
        {
            List<CompoundTag> variants = new ArrayList<>();
            variants.add(new CompoundTag());
            IndividualPenStorage.getOrCreate(level, penId).setVariants(variants);
            dataStorage.saveAndJoin();

            assertTrue(Files.exists(file), "Variant storage was not saved to " + file);

            IndividualPenStorage.delete(level, penId);
            assertFalse(Files.exists(file), "Variant storage file was not deleted");

            assertTrue(IndividualPenStorage.getOrCreate(level, penId).getVariants().isEmpty(),
                "Deleted variant storage still returns old variants");

            dataStorage.saveAndJoin();
            assertFalse(Files.exists(file), "Deleted variant storage was written again on save");
        }
        finally
        {
            IndividualPenStorage.delete(level, penId);
        }

        helper.succeed();
    }


    /**
     * MERGE_FIXES 3: the configuration packet passes client values as they are. Out-of-range values must never
     * make the pen show more animals than it holds, or protect a negative amount.
     */
    @GameTest(maxTicks = 100)
    public void configurationValuesStayInRange(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityTypes.COW, 4);

        pen.setAnimalDisplaySize(-5);
        assertEquals(4, pen.getAnimalDisplaySize(), "display size after setting -5");

        pen.setAnimalDisplaySize(Long.MAX_VALUE);
        assertEquals(4, pen.getAnimalDisplaySize(), "display size after setting Long.MAX_VALUE");

        pen.setAnimalDisplaySize(2);
        assertEquals(2, pen.getAnimalDisplaySize(), "display size after setting 2");

        pen.setProtectedAmount(-3);
        assertEquals(0, pen.getProtectedAmount(), "protected amount after setting -3");

        pen.setProtectedAmount(10);
        assertEquals(0, pen.getRemovableAmount(), "removable amount when protecting more than stored");

        helper.succeed();
    }


    private static Container placeChestBelowPen(GameTestHelper helper)
    {
        BlockPos chestPos = PenFixture.PEN_POS.below();
        helper.setBlock(chestPos, Blocks.CHEST);

        if (!(helper.getBlockEntity(chestPos, BlockEntity.class) instanceof Container chest))
        {
            throw Checks.failure("Chest block entity was not created");
        }

        return chest;
    }


    /**
     * Creates turtle storage item with given last feeding increment in its properties, as Feeding function stores it.
     */
    private static ItemStack feedingStorage(ServerLevel level, int added)
    {
        ItemStack storage = PenFixture.createStorage(level, PenKind.AQUARIUM, EntityTypes.TURTLE, added);
        PenFixture.editStorage(storage, tag -> tag.getCompoundOrEmpty(AnimalPenCompoundTags.TAG_ANIMAL_DATA).
            putInt(AnimalPenCompoundTags.TAG_LAST_FEEDING_AMOUNT, added));
        return storage;
    }
}
