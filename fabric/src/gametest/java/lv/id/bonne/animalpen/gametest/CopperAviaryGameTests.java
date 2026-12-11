//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest;


import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.gametest.util.Checks;
import lv.id.bonne.animalpen.gametest.util.CaseReport;
import lv.id.bonne.animalpen.gametest.util.PenFixture;
import lv.id.bonne.animalpen.gametest.util.PenKind;
import lv.id.bonne.animalpen.gametest.util.TestPlayers;
import lv.id.bonne.animalpen.registries.AnimalPenBlockRegistry;
import lv.id.bonne.animalpen.registries.AnimalPensItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;

import static lv.id.bonne.animalpen.gametest.util.Checks.assertEquals;
import static lv.id.bonne.animalpen.gametest.util.Checks.assertTrue;


/**
 * Waxing with honeycomb and scraping or removing wax with an axe, for every copper aviary stage. Each aviary
 * is rotated, decorated and holds birds, and all of that must survive the block change: the block entity is
 * kept because the new block is also an aviary.
 */
public class CopperAviaryGameTests
{
    /**
     * Honeycomb turns each stage into its waxed block and is used up.
     */
    @GameTest(maxTicks = 100)
    public void honeycombWaxesEveryStage(GameTestHelper helper)
    {
        CaseReport report = new CaseReport("copper_aviary/wax");
        ServerPlayer player = TestPlayers.create(helper, "WaxTester");

        for (WeatheringCopper.WeatherState stage : WeatheringCopper.WeatherState.values())
        {
            for (Direction facing : Direction.Plane.HORIZONTAL)
            {
                String name = caseName(stage, facing);

                report.guarded(name, () ->
                {
                    Block unwaxed = AnimalPenBlockRegistry.COPPER_AVIARIES.get(stage).get();
                    Block waxed = AnimalPenBlockRegistry.WAXED_COPPER_AVIARIES.get(stage).get();

                    BlockState before = placeAviary(helper, unwaxed, facing);
                    InteractionResult result =
                        useOnAviary(helper, player, new ItemStack(Items.HONEYCOMB, 2), report, name);

                    report.check(result.consumesAction(), () -> name + ": honeycomb was not used (" + result + ")");
                    checkChanged(helper, report, name, before, waxed);
                    report.check(player.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 1,
                        () -> name + ": honeycomb was not used up");
                    report.passed();
                });
            }
        }

        report.finish(helper);
    }


    /**
     * Axe removes wax: each waxed stage turns back into the same unwaxed stage, and the axe loses durability.
     */
    @GameTest(maxTicks = 100)
    public void axeRemovesWaxFromEveryStage(GameTestHelper helper)
    {
        CaseReport report = new CaseReport("copper_aviary/wax_off");
        ServerPlayer player = TestPlayers.create(helper, "WaxTester");

        for (WeatheringCopper.WeatherState stage : WeatheringCopper.WeatherState.values())
        {
            for (Direction facing : Direction.Plane.HORIZONTAL)
            {
                String name = caseName(stage, facing);

                report.guarded(name, () ->
                {
                    Block waxed = AnimalPenBlockRegistry.WAXED_COPPER_AVIARIES.get(stage).get();
                    Block unwaxed = AnimalPenBlockRegistry.COPPER_AVIARIES.get(stage).get();

                    BlockState before = placeAviary(helper, waxed, facing);
                    InteractionResult result =
                        useOnAviary(helper, player, new ItemStack(Items.IRON_AXE), report, name);

                    report.check(result.consumesAction(), () -> name + ": axe was not used (" + result + ")");
                    checkChanged(helper, report, name, before, unwaxed);
                    report.check(player.getItemInHand(InteractionHand.MAIN_HAND).getDamageValue() == 1,
                        () -> name + ": axe did not lose durability");
                    report.passed();
                });
            }
        }

        report.finish(helper);
    }


    /**
     * Axe scrapes one oxidation stage off each unwaxed stage. The unaffected stage has nothing to scrape, so it
     * stays as it is and the axe is not damaged.
     */
    @GameTest(maxTicks = 100)
    public void axeScrapesEveryStage(GameTestHelper helper)
    {
        CaseReport report = new CaseReport("copper_aviary/scrape");
        ServerPlayer player = TestPlayers.create(helper, "WaxTester");
        WeatheringCopper.WeatherState[] stages = WeatheringCopper.WeatherState.values();

        for (int i = 0; i < stages.length; i++)
        {
            WeatheringCopper.WeatherState stage = stages[i];
            WeatheringCopper.WeatherState previous = i > 0 ? stages[i - 1] : null;

            for (Direction facing : Direction.Plane.HORIZONTAL)
            {
                String name = caseName(stage, facing);

                report.guarded(name, () ->
                {
                    Block block = AnimalPenBlockRegistry.COPPER_AVIARIES.get(stage).get();
                    BlockState before = placeAviary(helper, block, facing);
                    InteractionResult result =
                        useOnAviary(helper, player, new ItemStack(Items.IRON_AXE), report, name);
                    int damage = player.getItemInHand(InteractionHand.MAIN_HAND).getDamageValue();

                    if (previous == null)
                    {
                        report.check(!result.consumesAction(), () -> name + ": axe was used on unaffected aviary");
                        report.check(helper.getBlockState(PenFixture.PEN_POS).equals(before),
                            () -> name + ": unaffected aviary changed to " +
                                helper.getBlockState(PenFixture.PEN_POS));
                        report.check(damage == 0, () -> name + ": axe lost durability with nothing to scrape");
                    }
                    else
                    {
                        report.check(result.consumesAction(), () -> name + ": axe was not used (" + result + ")");
                        checkChanged(helper, report, name, before,
                            AnimalPenBlockRegistry.COPPER_AVIARIES.get(previous).get());
                        report.check(damage == 1, () -> name + ": axe did not lose durability");
                    }

                    report.passed();
                });
            }
        }

        report.finish(helper);
    }


    /**
     * Lightning striking an oxidized aviary turns it back to unaffected copper at once (MixinLightingBolt), like
     * vanilla copper blocks, and keeps facing, decoration and birds.
     * <p>
     * After the strike, vanilla also takes a few random walks that scrape copper one stage per step, and these
     * sometimes clean a single oxidized aviary fully on their own. So with the mixin broken, one aviary would still
     * pass now and then (a broken mixin did pass once). Six separate aviaries, each struck once,
     * all have to be cleared from oxidized: random walks alone doing that for all six is practically impossible.
     */
    @GameTest(maxTicks = 100)
    public void lightningClearsOxidation(GameTestHelper helper)
    {
        Block oxidized = AnimalPenBlockRegistry.COPPER_AVIARIES.get(WeatheringCopper.WeatherState.OXIDIZED).get();
        Block expected = AnimalPenBlockRegistry.COPPER_AVIARIES.get(WeatheringCopper.WeatherState.UNAFFECTED).get();
        Map<BlockPos, BlockState> before = new LinkedHashMap<>();

        for (BlockPos pos : LIGHTNING_POSITIONS)
        {
            before.put(pos, placeAviaryAt(helper, pos, oxidized, Direction.EAST));
            strike(helper, pos);
        }

        helper.succeedWhen(() -> before.forEach((pos, state) ->
        {
            BlockState after = helper.getBlockState(pos);

            assertTrue(after.is(expected), "Struck aviary at " + pos.toShortString() + " is " +
                BuiltInRegistries.BLOCK.getKey(after.getBlock()) + " instead of " + BuiltInRegistries.BLOCK.getKey(expected));
            assertTrue(properties(after).equals(properties(state)),
                "Block properties at " + pos.toShortString() + " changed from " + properties(state) + " to " +
                    properties(after));
            assertBirdsKept(helper, pos);
        }));
    }


    /**
     * Waxed aviaries are not cleared by lightning, the same as waxed vanilla copper.
     */
    @GameTest(maxTicks = 100)
    public void lightningLeavesWaxedAviary(GameTestHelper helper)
    {
        BlockState before = placeAviary(helper,
            AnimalPenBlockRegistry.WAXED_COPPER_AVIARIES.get(WeatheringCopper.WeatherState.OXIDIZED).get());

        strike(helper, PenFixture.PEN_POS);

        helper.runAfterDelay(10, () ->
        {
            BlockState after = helper.getBlockState(PenFixture.PEN_POS);

            assertTrue(after.equals(before), "Struck waxed aviary changed to " + after);
            assertBirdsKept(helper, PenFixture.PEN_POS);
            helper.succeed();
        });
    }


    /**
     * Lightning bolt landing on top of the aviary, so the aviary is the struck block.
     */
    private static void strike(GameTestHelper helper, BlockPos pos)
    {
        LightningBolt bolt = helper.spawn(EntityTypes.LIGHTNING_BOLT, pos.above());
        bolt.setVisualOnly(false);
    }


    private static void assertBirdsKept(GameTestHelper helper, BlockPos pos)
    {
        if (helper.getBlockEntity(pos, BlockEntity.class) instanceof AbstractAnimalPenBlockEntity aviary)
        {
            assertEquals(BIRDS, aviary.getAnimalCount(), "birds in the struck aviary");
        }
        else
        {
            throw Checks.failure("Struck aviary lost its block entity");
        }
    }


    /**
     * Places the aviary facing east with its second decoration, holding birds.
     */
    private static BlockState placeAviary(GameTestHelper helper, Block block)
    {
        return placeAviary(helper, block, Direction.EAST);
    }


    /**
     * Places the aviary with the given facing and its second decoration, holding birds.
     */
    private static BlockState placeAviary(GameTestHelper helper, Block block, Direction facing)
    {
        // Removing the previous aviary drops its bird catcher, so clear drops and released birds after it.
        helper.setBlock(PenFixture.PEN_POS, Blocks.AIR);
        PenFixture.clearDroppedItems(helper);
        releasedBirds(helper).forEach(Entity::discard);

        return placeAviaryAt(helper, PenFixture.PEN_POS, block, facing);
    }


    /**
     * Places the aviary at the relative position with the given facing and its second decoration, holding birds.
     */
    private static BlockState placeAviaryAt(GameTestHelper helper, BlockPos pos, Block block, Direction facing)
    {
        helper.setBlock(pos, block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing));

        if (!(helper.getBlockEntity(pos, BlockEntity.class) instanceof AbstractAnimalPenBlockEntity aviary))
        {
            throw new IllegalStateException(BuiltInRegistries.BLOCK.getKey(block) + " has no animal pen block entity");
        }

        PenFixture.fill(aviary,
            PenFixture.createStorage(helper.getLevel(), PenKind.AVIARY, EntityTypes.PARROT, BIRDS));

        // Decoration index 1, so a reset to the default decoration is noticed.
        aviary.setAndUpdateBlockState(1);

        return helper.getBlockState(pos);
    }


    /**
     * Right-clicks the aviary like a player: the aviary block must pass the click on, so the item acts.
     */
    private static InteractionResult useOnAviary(GameTestHelper helper,
        ServerPlayer player,
        ItemStack item,
        CaseReport report,
        String name)
    {
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        return PenFixture.useItemOnTop(helper, player, PenFixture.PEN_POS);
    }


    /**
     * The block changed to the expected one, with all properties (facing, decoration) and the birds kept.
     */
    private static void checkChanged(GameTestHelper helper,
        CaseReport report,
        String name,
        BlockState before,
        Block expected)
    {
        BlockState after = helper.getBlockState(PenFixture.PEN_POS);

        report.check(after.is(expected),
            () -> name + ": became " + BuiltInRegistries.BLOCK.getKey(after.getBlock()) + " instead of " +
                BuiltInRegistries.BLOCK.getKey(expected));
        report.check(after.getValue(HorizontalDirectionalBlock.FACING) ==
                before.getValue(HorizontalDirectionalBlock.FACING),
            () -> name + ": aviary turned from " + before.getValue(HorizontalDirectionalBlock.FACING) + " to " +
                after.getValue(HorizontalDirectionalBlock.FACING));
        report.check(properties(after).equals(properties(before)),
            () -> name + ": block properties changed from " + properties(before) + " to " +
                properties(after));

        if (helper.getBlockEntity(PenFixture.PEN_POS, BlockEntity.class) instanceof AbstractAnimalPenBlockEntity aviary)
        {
            report.check(aviary.getAnimalCount() == BIRDS,
                () -> name + ": aviary holds " + aviary.getAnimalCount() + " birds instead of " + BIRDS);
        }
        else
        {
            report.fail(name + ": aviary lost its block entity");
        }

        report.check(PenFixture.droppedStacks(helper, AnimalPensItemRegistry.BIRD_CATCHER.get()).isEmpty(),
            () -> name + ": bird catcher dropped out of the aviary");
        report.check(releasedBirds(helper).isEmpty(),
            () -> name + ": " + releasedBirds(helper).size() + " parrot(s) came out of the aviary");
    }


    /**
     * Live parrots around the aviary: stored birds must never appear in the world.
     */
    /**
     * The block state's property values, in any order. Since 26.1 getValues gives a stream, not a map.
     */
    private static Set<Property.Value<?>> properties(BlockState state)
    {
        return Set.copyOf(state.getValues().toList());
    }


    private static List<Parrot> releasedBirds(GameTestHelper helper)
    {
        return helper.getLevel().getEntitiesOfClass(Parrot.class,
            new AABB(helper.absolutePos(PenFixture.PEN_POS)).inflate(4));
    }


    /**
     * Case name, e.g. "weathered facing south".
     */
    private static String caseName(WeatheringCopper.WeatherState stage, Direction facing)
    {
        return stage.name().toLowerCase() + " facing " + facing.getName();
    }


    private static final long BIRDS = 3;

    /**
     * Relative positions of the lightning test aviaries: at least two blocks apart, so no aviary touches another.
     */
    private static final List<BlockPos> LIGHTNING_POSITIONS = List.of(
        new BlockPos(1, 2, 1), new BlockPos(4, 2, 1), new BlockPos(7, 2, 1),
        new BlockPos(1, 2, 5), new BlockPos(4, 2, 5), new BlockPos(7, 2, 5));
}
