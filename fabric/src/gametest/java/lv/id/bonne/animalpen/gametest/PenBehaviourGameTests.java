//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest;


import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.config.Configuration;
import lv.id.bonne.animalpen.gametest.util.PenFixture;
import lv.id.bonne.animalpen.gametest.util.PenKind;
import lv.id.bonne.animalpen.gametest.util.TestPlayers;
import lv.id.bonne.animalpen.registries.AnimalPenDataComponentRegistry;
import lv.id.bonne.animalpen.registries.AnimalPensItemRegistry;
import lv.id.bonne.animalpen.util.AnimalPenCompoundTags;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;

import static lv.id.bonne.animalpen.gametest.util.Checks.assertEquals;
import static lv.id.bonne.animalpen.gametest.util.Checks.assertFalse;
import static lv.id.bonne.animalpen.gametest.util.Checks.assertTrue;


/**
 * Hand-written tests for pen behaviour that is not described by interaction data.
 */
public class PenBehaviourGameTests
{
    /**
     * Only owner can interact with protected pen. Dispensers are always blocked.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void ownerProtectionBlocksOthers(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 4);
        ServerPlayer owner = TestPlayers.create(helper, "PenOwner");
        ServerPlayer stranger = TestPlayers.create(helper, "PenStranger");
        pen.setOwner(owner.getUUID());

        PenFixture.useOnPen(helper, stranger, new ItemStack(Items.BUCKET));
        assertTrue(stranger.getItemInHand(InteractionHand.MAIN_HAND).is(Items.BUCKET),
            "Stranger could milk protected pen");

        DispenserBlockEntity dispenser = PenFixture.placeDispenser(helper);
        dispenser.setItem(0, new ItemStack(Items.BUCKET));
        assertTrue(!pen.interactWithPen(helper.getLevel(), dispenser, 0, dispenser.getItem(0)).success(),
            "Dispenser could interact with protected pen");

        PenFixture.useOnPen(helper, owner, new ItemStack(Items.BUCKET));
        assertTrue(owner.getItemInHand(InteractionHand.MAIN_HAND).is(Items.MILK_BUCKET),
            "Owner could not milk own pen");

        helper.succeed();
    }


    /**
     * Attack removes one animal, but never goes below protected amount.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void attackRespectsProtectedAmount(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 3);
        ServerPlayer player = TestPlayers.create(helper, "PenTester");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));

        PenFixture.attackPen(player, pen);
        assertEquals(2L, pen.getAnimalCount(), "animal count after attack");
        assertEquals(1, pen.getDeathTicker().size(), "death animations after attack");

        pen.setProtectedAmount(2);
        PenFixture.attackPen(player, pen);
        assertEquals(2L, pen.getAnimalCount(), "animal count after attack on protected amount");

        helper.succeed();
    }


    /**
     * Killing the last animal pops out empty storage item.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void attackOnLastAnimalDropsEmptyCage(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 1);
        ServerPlayer player = TestPlayers.create(helper, "PenTester");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));

        PenFixture.attackPen(player, pen);

        assertTrue(pen.getInventory().isEmpty(), "Pen still holds cage after last animal was killed");
        assertEquals(1, PenFixture.countDropped(helper, AnimalPensItemRegistry.ANIMAL_CAGE.get()),
            "dropped empty cages");

        ItemStack cage = PenFixture.droppedStacks(helper, AnimalPensItemRegistry.ANIMAL_CAGE.get()).get(0);
        assertTrue(PenFixture.storedEntityId(cage).isEmpty(), "Dropped cage still stores an animal");
        assertEquals(0, PenFixture.storedAmount(cage), "animals in dropped cage");
        assertFalse(cage.has(AnimalPenDataComponentRegistry.MOB_VARIANT_KEY.get()),
            "Dropped cage still points to variant storage");

        PenFixture.clearDroppedItems(helper);
        helper.succeed();
    }


    /**
     * A left click with something that is not an attack tool kills nothing, and after an attack the weapon is on
     * cooldown, so clicking again right away kills nothing until the cooldown ends.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void attackNeedsToolAndWaitsForCooldown(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 8);
        ServerPlayer player = TestPlayers.create(helper, "PenTester");
        Configuration config = AnimalPen.config();
        int previousCooldown = config.getAttackCooldown();

        try
        {
            config.setAttackCooldown(20);

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            PenFixture.attackPen(player, pen);
            assertEquals(8L, pen.getAnimalCount(), "cows after hitting the pen with a stick");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            PenFixture.attackPen(player, pen);
            assertEquals(7L, pen.getAnimalCount(), "cows after a sword attack");
            assertTrue(player.getCooldowns().isOnCooldown(new ItemStack(Items.IRON_SWORD)), "Sword has no cooldown after attack");

            // Clicking again at once, without waiting out the cooldown.
            PenFixture.attackBlock(player, pen.getBlockPos());
            assertEquals(7L, pen.getAnimalCount(), "cows after attacking again during the cooldown");

            PenFixture.attackPen(player, pen);
            assertEquals(6L, pen.getAnimalCount(), "cows after attacking again after the cooldown");
        }
        finally
        {
            config.setAttackCooldown(previousCooldown);
        }

        helper.succeed();
    }


    /**
     * Killing with a Fire Aspect sword sets the dying animal on fire, so vanilla loot drops cooked beef only.
     * A plain sword is the control: raw beef only.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void fireAspectDropsCookedFood(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 8);
        ServerPlayer player = TestPlayers.create(helper, "PenTester");
        PenFixture.clearDroppedItems(helper);

        ItemStack fireSword = new ItemStack(Items.IRON_SWORD);
        PenFixture.enchant(helper.getLevel(), fireSword, Enchantments.FIRE_ASPECT, 2);

        for (int i = 0; i < 3; i++)
        {
            player.setItemInHand(InteractionHand.MAIN_HAND, fireSword.copy());
            PenFixture.attackPen(player, pen);
        }

        assertTrue(PenFixture.countDropped(helper, Items.COOKED_BEEF) > 0, "Fire Aspect kills dropped no cooked beef");
        assertEquals(0, PenFixture.countDropped(helper, Items.BEEF), "raw beef dropped by Fire Aspect kills");

        PenFixture.clearDroppedItems(helper);

        for (int i = 0; i < 3; i++)
        {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            PenFixture.attackPen(player, pen);
        }

        assertTrue(PenFixture.countDropped(helper, Items.BEEF) > 0, "Plain sword kills dropped no raw beef");
        assertEquals(0, PenFixture.countDropped(helper, Items.COOKED_BEEF), "cooked beef dropped by plain sword kills");

        PenFixture.clearDroppedItems(helper);
        helper.succeed();
    }


    /**
     * Shearing marks sheep as sheared, and finish function restores wool when cooldown ends.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void shearingCooldownRegrowsWool(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.SHEEP, 2);
        ServerPlayer player = TestPlayers.create(helper, "PenTester");

        assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(Items.SHEARS)), "Sheep could not be sheared");
        assertTrue(PenFixture.animalTag(pen).getBoolean("Sheared"), "Sheep is not marked as sheared");

        long cooldown = PenFixture.cooldowns(pen).getLong("shearing");
        assertTrue(cooldown > 0, "Shearing has no cooldown");

        for (long tick = 0; tick <= cooldown; tick++)
        {
            pen.tick();
        }

        assertTrue(!PenFixture.cooldowns(pen).contains("shearing"), "Shearing cooldown did not end");
        assertTrue(!PenFixture.animalTag(pen).getBoolean("Sheared"), "Wool did not regrow after cooldown");

        helper.succeed();
    }


    /**
     * Harvesting honey uses up 5 pollen: a glass bottle and shears each take 5, and with less than 5 left nothing
     * can be harvested. Interaction tests only see that harvesting works, so a harvest that never used up pollen
     * (endless honey) would slip through them.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void honeyHarvestUsesPollen(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.AVIARY, EntityType.BEE, 3);
        ServerPlayer player = TestPlayers.create(helper, "BeeKeeper");

        PenFixture.editStorage(PenFixture.storage(pen), tag -> tag.getCompound(AnimalPenCompoundTags.TAG_ANIMAL_DATA).
            putInt(AnimalPenCompoundTags.TAG_POLLEN_LEVEL, 12));

        assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(Items.GLASS_BOTTLE)),
            "Honey could not be bottled with 12 pollen");
        assertEquals(7, animalData(pen).getInt(AnimalPenCompoundTags.TAG_POLLEN_LEVEL), "pollen after bottling");

        assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(Items.SHEARS)),
            "Honeycomb could not be sheared with 7 pollen");
        assertEquals(2, animalData(pen).getInt(AnimalPenCompoundTags.TAG_POLLEN_LEVEL), "pollen after shearing");

        // The click result may still be a success (the pen answers with a message), so check what changed instead.
        player.getInventory().clearContent();
        PenFixture.clearDroppedItems(helper);
        PenFixture.useOnPen(helper, player, new ItemStack(Items.GLASS_BOTTLE));
        assertTrue(player.getInventory().countItem(Items.HONEY_BOTTLE) == 0 &&
                PenFixture.countDropped(helper, Items.HONEY_BOTTLE) == 0,
            "Honey was bottled with only 2 pollen");
        assertEquals(2, animalData(pen).getInt(AnimalPenCompoundTags.TAG_POLLEN_LEVEL),
            "pollen after a refused harvest");

        helper.succeed();
    }


    /**
     * A copy of the {@code animal_data} of the animals in the pen; change it with {@link PenFixture#editStorage}.
     */
    private static CompoundTag animalData(AbstractAnimalPenBlockEntity pen)
    {
        return PenFixture.storageTag(pen).getCompound(AnimalPenCompoundTags.TAG_ANIMAL_DATA);
    }
}
