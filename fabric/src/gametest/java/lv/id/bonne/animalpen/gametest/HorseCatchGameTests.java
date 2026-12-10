//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest;


import java.util.function.Consumer;

import lv.id.bonne.animalpen.gametest.util.PenFixture;
import lv.id.bonne.animalpen.gametest.util.TestPlayers;
import lv.id.bonne.animalpen.registries.AnimalPensItemRegistry;
import lv.id.bonne.animalpen.util.AnimalPenCompoundTags;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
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

import static lv.id.bonne.animalpen.gametest.util.Checks.assertEquals;
import static lv.id.bonne.animalpen.gametest.util.Checks.assertTrue;


/**
 * Catching horses with a real right-click. Horses handle the click themselves first: an untamed one gets angry,
 * a tamed one lets the player ride, and chested ones (donkey, mule, llama) do so before even asking the item.
 * FixChestedHorseInteraction lets storage items through, so the cage must catch them instead.
 */
public class HorseCatchGameTests
{
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void untamedDonkeyIsCaught(GameTestHelper helper)
    {
        catchHorse(helper, EntityType.DONKEY, donkey -> {});
        helper.succeed();
    }


    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void tamedDonkeyWithChestIsCaught(GameTestHelper helper)
    {
        CompoundTag animal = catchHorse(helper, EntityType.DONKEY, donkey ->
        {
            donkey.setTamed(true);
            ((AbstractChestedHorse) donkey).setChest(true);
        });

        assertTrue(animal.getBoolean("ChestedHorse"), "Stored donkey lost its chest");
        helper.succeed();
    }


    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void tamedMuleWithChestIsCaught(GameTestHelper helper)
    {
        CompoundTag animal = catchHorse(helper, EntityType.MULE, mule ->
        {
            mule.setTamed(true);
            ((AbstractChestedHorse) mule).setChest(true);
        });

        assertTrue(animal.getBoolean("ChestedHorse"), "Stored mule lost its chest");
        helper.succeed();
    }


    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void tamedLlamaWithChestIsCaught(GameTestHelper helper)
    {
        CompoundTag animal = catchHorse(helper, EntityType.LLAMA, llama ->
        {
            llama.setTamed(true);
            ((AbstractChestedHorse) llama).setChest(true);
        });

        assertTrue(animal.getBoolean("ChestedHorse"), "Stored llama lost its chest");
        helper.succeed();
    }


    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void tamedSaddledHorseIsCaught(GameTestHelper helper)
    {
        CompoundTag animal = catchHorse(helper, EntityType.HORSE, horse ->
        {
            horse.setTamed(true);
            horse.equipSaddle(null);
        });

        assertTrue(animal.contains("SaddleItem"), "Stored horse lost its saddle");
        helper.succeed();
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
        String name = Registry.ENTITY_TYPE.getKey(type).getPath();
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

            CompoundTag animal = cage.getOrCreateTag().getCompound(AnimalPenCompoundTags.TAG_ANIMAL);
            return animal;
        }
        finally
        {
            player.stopRiding();
            horse.discard();
        }
    }


    private static final BlockPos CATCH_POS = new BlockPos(4, 2, 4);
}
