//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest;


import java.util.UUID;
import java.util.function.Consumer;

import lv.id.bonne.animalpen.gametest.util.PenFixture;
import lv.id.bonne.animalpen.gametest.util.TestPlayers;
import lv.id.bonne.animalpen.registries.AnimalPensItemRegistry;
import lv.id.bonne.animalpen.util.AnimalPenCompoundTags;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static lv.id.bonne.animalpen.gametest.util.Checks.assertEquals;
import static lv.id.bonne.animalpen.gametest.util.Checks.assertTrue;


/**
 * Catching horses with a real right-click. Horses handle the click themselves first: an untamed one gets angry and
 * a tamed one lets the player ride. FixChestedHorseInteraction passes storage item clicks on chested horses
 * (donkey, mule, llama) to the item, so the player is never put on them by a cage click. The cage itself refuses
 * animals with an owner and chested horses carrying a chest; it catches the rest.
 */
public class HorseCatchGameTests
{
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void untamedDonkeyIsCaught(GameTestHelper helper)
    {
        catchHorse(helper, EntityType.DONKEY, donkey -> {});
        helper.succeed();
    }


    /**
     * Without FixChestedHorseInteraction the player would ride this donkey instead of catching it.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void tamedDonkeyWithoutOwnerIsCaught(GameTestHelper helper)
    {
        catchHorse(helper, EntityType.DONKEY, donkey -> donkey.setTamed(true));
        helper.succeed();
    }


    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void ownedDonkeyIsRefused(GameTestHelper helper)
    {
        refuseHorse(helper, EntityType.DONKEY, donkey ->
        {
            donkey.setTamed(true);
            donkey.setOwnerUUID(SOMEONE_ELSE);
        });
        helper.succeed();
    }


    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void donkeyWithChestIsRefused(GameTestHelper helper)
    {
        refuseHorse(helper, EntityType.DONKEY, HorseCatchGameTests::tamedWithChest);
        helper.succeed();
    }


    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void muleWithChestIsRefused(GameTestHelper helper)
    {
        refuseHorse(helper, EntityType.MULE, HorseCatchGameTests::tamedWithChest);
        helper.succeed();
    }


    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void llamaWithChestIsRefused(GameTestHelper helper)
    {
        refuseHorse(helper, EntityType.LLAMA, HorseCatchGameTests::tamedWithChest);
        helper.succeed();
    }


    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void tamedSaddledHorseWithoutOwnerIsCaught(GameTestHelper helper)
    {
        CompoundTag animal = catchHorse(helper, EntityType.HORSE, horse ->
        {
            horse.setTamed(true);
            horse.equipSaddle(new ItemStack(Items.SADDLE), null);
        });

        assertTrue(animal.contains("SaddleItem"), "Stored horse lost its saddle");
        helper.succeed();
    }


    /**
     * Tamed, as a chest can only be put on a tamed animal, but without an owner, so only the chest refuses it.
     */
    private static void tamedWithChest(AbstractHorse horse)
    {
        horse.setTamed(true);
        ((AbstractChestedHorse) horse).setChest(true);
    }


    /**
     * Spawns the horse, prepares it and right-clicks it with an empty animal cage. The cage must refuse it: the
     * animal stays, the cage stays empty, and the player neither rides it nor opens its inventory.
     */
    private static void refuseHorse(GameTestHelper helper,
        EntityType<? extends AbstractHorse> type,
        Consumer<AbstractHorse> prepare)
    {
        String name = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
        ServerPlayer player = TestPlayers.create(helper, "HorseCatcher");
        AbstractHorse horse = helper.spawn(type, CATCH_POS);

        try
        {
            prepare.accept(horse);

            PenFixture.clickEntity(player, horse, new ItemStack(AnimalPensItemRegistry.ANIMAL_CAGE.get()));

            assertTrue(player.getVehicle() == null, "Player rides the " + name + " after a cage click");
            assertTrue(player.containerMenu == player.inventoryMenu, "Player opened the " + name + "'s inventory");
            assertTrue(!horse.isRemoved(), "Cage caught the " + name + " it should refuse");
            assertEquals(0, PenFixture.storedAmount(player.getItemInHand(InteractionHand.MAIN_HAND)),
                name + "s in cage");
        }
        finally
        {
            player.stopRiding();
            horse.discard();
        }
    }




    /**
     * Spawns the horse, prepares it and right-clicks it with an empty animal cage. The cage must catch it, and the
     * player must not end up riding it or in its inventory screen.
     *
     * @return stored animal tag
     */
    private static CompoundTag catchHorse(GameTestHelper helper,
        EntityType<? extends AbstractHorse> type,
        Consumer<AbstractHorse> prepare)
    {
        String name = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
        ServerPlayer player = TestPlayers.create(helper, "HorseCatcher");
        AbstractHorse horse = helper.spawn(type, CATCH_POS);

        try
        {
            prepare.accept(horse);

            InteractionResult result = PenFixture.clickEntity(player,
                horse,
                new ItemStack(AnimalPensItemRegistry.ANIMAL_CAGE.get()));
            ItemStack cage = player.getItemInHand(InteractionHand.MAIN_HAND);

            assertTrue(player.getVehicle() == null, "Player rides the " + name + " instead of catching it");
            assertTrue(player.containerMenu == player.inventoryMenu, "Player opened the " + name + "'s inventory");
            assertTrue(result.consumesAction(), "Cage click on the " + name + " was not used: " + result);
            assertTrue(horse.isRemoved(), "Caught " + name + " is still in the world");
            assertEquals(1, PenFixture.storedAmount(cage), name + "s in cage");

            CompoundTag animal = PenFixture.readStorage(cage).getCompound(AnimalPenCompoundTags.TAG_ANIMAL);
            return animal;
        }
        finally
        {
            player.stopRiding();
            horse.discard();
        }
    }


    private static final BlockPos CATCH_POS = new BlockPos(4, 2, 4);

    private static final UUID SOMEONE_ELSE = UUID.nameUUIDFromBytes("animal_pen_gametest:HorseOwner".getBytes());
}
