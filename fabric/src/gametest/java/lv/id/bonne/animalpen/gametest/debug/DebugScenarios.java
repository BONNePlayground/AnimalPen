//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.debug;


import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.blocks.AviaryBlock;
import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.gametest.util.InteractionSetup;
import lv.id.bonne.animalpen.gametest.util.PenFixture;
import lv.id.bonne.animalpen.gametest.util.PenKind;
import lv.id.bonne.animalpen.gametest.util.TestPlayers;
import lv.id.bonne.animalpen.interaction.ingredient.ConsumerEntry;
import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import lv.id.bonne.animalpen.registries.AnimalPenBlockRegistry;
import lv.id.bonne.animalpen.registries.AnimalPenInteractionRegistry;
import lv.id.bonne.animalpen.registries.AnimalPensItemRegistry;
import lv.id.bonne.animalpen.util.AnimalPenCompoundTags;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static lv.id.bonne.animalpen.gametest.util.Checks.assertEquals;
import static lv.id.bonne.animalpen.gametest.util.Checks.assertFalse;
import static lv.id.bonne.animalpen.gametest.util.Checks.assertTrue;


/**
 * Scenarios for the debug world stations. Each scenario first resets its station, so it can be run again at
 * any time, then acts as a test player and checks the results.
 */
public class DebugScenarios
{
    public DebugScenarios(ServerLevel level)
    {
        this.level = level;
        this.builder = new DebugWorldBuilder(level);
    }


    /**
     * Scenarios of all stations. {@code run all} adds {@link #animals()} after these.
     */
    public List<ScenarioRunner.Scenario> all()
    {
        List<ScenarioRunner.Scenario> scenarios = new ArrayList<>();

        for (Station station : Station.values())
        {
            scenarios.add(this.of(station));
        }

        return scenarios;
    }


    /**
     * Earns the advancements no station or animal scenario earns (holding a storage item, waxing and scraping a
     * copper aviary, changing the displayed variant), then checks every expected advancement one by one. Run it
     * last: catching, releasing and the animal interactions earn the rest.
     */
    public ScenarioRunner.Scenario advancements()
    {
        BlockPos pos = this.builder.advancementPos();
        BlockPos viewPos = pos.south(4);
        Plan plan = new Plan(this.level, viewPos);
        Block unwaxed = AnimalPenBlockRegistry.COPPER_AVIARIES.get(WeatheringCopper.WeatherState.UNAFFECTED).get();
        Block waxed = AnimalPenBlockRegistry.WAXED_COPPER_AVIARIES.get(WeatheringCopper.WeatherState.UNAFFECTED).get();

        plan.check(0, "pick up an animal cage (root: inventory changed)", () ->
        {
            // Scenario players are never ticked, so start the inventory listener and send the change by hand.
            plan.player.initInventoryMenu();
            plan.player.getInventory().clearContent();
            plan.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AnimalPensItemRegistry.ANIMAL_CAGE.get()));
            plan.player.inventoryMenu.broadcastChanges();
        });

        plan.check(ANIMAL_STEP_DELAY, "honeycomb on a copper aviary (wax on)", () ->
        {
            this.level.setBlock(pos, unwaxed.defaultBlockState(), Block.UPDATE_ALL);
            this.useOnTop(plan.player, pos, new ItemStack(Items.HONEYCOMB));
            assertTrue(this.level.getBlockState(pos).is(waxed), "aviary was not waxed");
        });

        plan.check(ANIMAL_STEP_DELAY, "axe on the waxed copper aviary (wax off)", () ->
        {
            this.level.setBlock(pos, waxed.defaultBlockState(), Block.UPDATE_ALL);
            this.useOnTop(plan.player, pos, new ItemStack(Items.IRON_AXE));
            assertTrue(this.level.getBlockState(pos).is(unwaxed), "wax was not removed");
        });

        plan.check(ANIMAL_STEP_DELAY, "change the sheep pen's displayed variant (as the variant screen does)", () ->
        {
            int index = DebugWorldBuilder.animalsOf(PenKind.PEN).indexOf(EntityTypes.SHEEP);

            if (index < 0)
            {
                throw new ScenarioRunner.Skip("no sheep pen in the debug world");
            }

            AbstractAnimalPenBlockEntity pen = this.pen(this.builder.animalPos(PenKind.PEN, index));

            if (pen.getEntityVariants().size() < 2)
            {
                throw new ScenarioRunner.Skip("sheep pen has no variants to change to, rebuild the debug world");
            }

            // Same as the server side of the UpdateDisplayAnimalData packet; it also triggers the advancement.
            pen.updateAnimalVariant(plan.player, 1);
        });

        plan.cleanup(ANIMAL_STEP_DELAY, "remove the copper aviary", () ->
        {
            this.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            this.droppedItems(pos).forEach(Entity::discard);
        });

        for (AdvancementHolder advancement : AdvancementTracker.expected(this.level.getServer()))
        {
            plan.check(1, "advancement " + advancement.id(), () ->
            {
                List<String> missing = AdvancementTracker.missingCriteria(advancement);
                assertTrue(missing.isEmpty(), "not earned, missing " + missing);
            });
        }

        return new ScenarioRunner.Scenario("advancements", viewPos, plan.steps);
    }


    /**
     * Uses the item on the top of the block, the way a player's click reaches the item.
     */
    private void useOnTop(ServerPlayer player, BlockPos pos, ItemStack item)
    {
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, item);

        PenFixture.clickBlock(this.level, pos, player);
    }


    /**
     * One scenario per animal in the animal rows, in the order they were built.
     */
    public List<ScenarioRunner.Scenario> animals()
    {
        List<ScenarioRunner.Scenario> scenarios = new ArrayList<>();

        for (PenKind kind : PenKind.values())
        {
            List<EntityType<?>> types = DebugWorldBuilder.animalsOf(kind);

            for (int index = 0; index < types.size(); index++)
            {
                scenarios.add(this.animal(kind, types.get(index), this.builder.animalPos(kind, index)));
            }
        }

        return scenarios;
    }


    public ScenarioRunner.Scenario of(Station station)
    {
        BlockPos pos = this.builder.stationPos(station);
        // A few blocks south, looking north at the station.
        BlockPos viewPos = pos.south(4);
        Plan plan = new Plan(this.level, viewPos);

        switch (station)
        {
            case HOPPER -> this.hopper(plan, pos);
            case DISPENSER -> this.dispenser(plan, pos);
            case COMPARATOR -> this.comparator(plan, pos);
            case LOCKED -> this.locked(plan, pos);
            case PROTECTED -> this.protectedAmount(plan, pos);
            case MAXIMUM -> this.maximum(plan, pos);
            case DYING_SHEEP -> this.dyingSheep(plan, pos);
            case DEPOSIT -> this.deposit(plan, pos);
            case CATCH -> this.catchAndRelease(plan, pos);
            case MOOSHROOM_RED -> this.redMooshroom(plan, pos);
            case MOOSHROOM_BROWN -> this.brownMooshroom(plan, pos);
            case FIRE_ASPECT -> this.fireAspect(plan, pos);
            case COPPER_AVIARY -> this.copperAviary(plan, pos);
        }

        return new ScenarioRunner.Scenario(station.id(), viewPos, plan.steps);
    }


// ---------------------------------------------------------------------
// Section: Scenarios
// ---------------------------------------------------------------------


    /**
     * Kill cows over a hopper: no error from empty loot stacks (MERGE_FIXES 5b), and all loot ends in hopper or
     * chest, none on the ground.
     */
    private void hopper(Plan plan, BlockPos pos)
    {
        BlockPos penPos = pos.above();

        plan.step(0, "reset: 16 cows, empty hopper and chest", () ->
        {
            this.refill(penPos, cows(16));
            if (this.level.getBlockEntity(pos) instanceof Clearable clearable)
            {
                clearable.clearContent();
            }

            if (this.level.getBlockEntity(pos.below()) instanceof Clearable clearable)
            {
                clearable.clearContent();
            }

            this.droppedItems(penPos).forEach(Entity::discard);
        });

        for (int i = 1; i <= HOPPER_KILLS; i++)
        {
            plan.step(5, "kill cow " + i, () -> this.attack(plan.player, penPos));
        }

        plan.step(40, "cows left " + (16 - HOPPER_KILLS) + ", loot in hopper or chest, none on the ground", () ->
        {
            assertEquals(16 - HOPPER_KILLS, this.pen(penPos).getAnimalCount(), "cows left");
            assertTrue(this.droppedItems(penPos).isEmpty(), this.droppedItems(penPos).size() + " stacks on the ground");
            assertTrue(this.itemCount(pos) + this.itemCount(pos.below()) > 0, "No loot in hopper or chest");
        });
    }


    /**
     * Dispenser feeds and milks through the button.
     */
    private void dispenser(Plan plan, BlockPos pos)
    {
        BlockPos dispenserPos = pos.east();

        plan.step(0, "reset: 4 cows, dispenser with wheat only", () ->
        {
            this.refill(pos, cows(4));
            this.setOnly(dispenserPos, new ItemStack(Items.WHEAT, 64));
        });

        plan.step(20, "press button: cows fed", () ->
        {
            this.pressButton(dispenserPos.above());
        });

        plan.step(10, "more cows and less wheat after feeding", () ->
        {
            assertTrue(this.pen(pos).getAnimalCount() > 4, "No cows added by dispenser");
            assertTrue(this.itemCount(dispenserPos) < 64, "Dispenser wheat was not used");
        });

        plan.step(30, "press button with a bucket", () ->
        {
            this.setOnly(dispenserPos, new ItemStack(Items.BUCKET));
            this.pressButton(dispenserPos.above());
        });

        plan.step(10, "dispenser holds a milk bucket", () ->
        {
            Container dispenser = this.container(dispenserPos);
            assertEquals(1, dispenser.countItem(Items.MILK_BUCKET), "milk buckets in dispenser");
        });
    }


    /**
     * Comparator output before and after feeding, shown by the two lamps under the redstone line.
     */
    private void comparator(Plan plan, BlockPos pos)
    {
        int[] signal = new int[2];

        plan.step(0, "reset: 4 hungry cows", () -> this.refill(pos, cows(4)));

        plan.step(10, "both lamps lit before feeding", () ->
        {
            signal[0] = this.pen(pos).getRedStoneSignal();
            signal[1] = signal[0] & ~DebugWorldBuilder.feedingBit(EntityTypes.COW);

            assertTrue(signal[0] != signal[1], "Cow feeding has no redstone bit, signal " + signal[0]);
            assertTrue(this.lampLit(pos, signal[0]), "Lamp at signal " + signal[0] + " is not lit");
            assertTrue(this.lampLit(pos, signal[1]), "Lamp at signal " + signal[1] + " is not lit");
        });

        plan.step(20, "feed 16 wheat", () ->
        {
            assertTrue(this.use(plan.player, pos, new ItemStack(Items.WHEAT, 16)), "Cows could not be fed");
            assertTrue(PenFixture.cooldowns(this.pen(pos)).contains("feeding"), "Feeding has no cooldown");
        });

        plan.step(10, "far lamp off, near lamp lit during feeding cooldown", () ->
        {
            assertEquals(signal[1], this.pen(pos).getRedStoneSignal(), "pen signal after feeding");
            assertFalse(this.lampLit(pos, signal[0]), "Lamp at signal " + signal[0] + " is still lit");
            assertTrue(this.lampLit(pos, signal[1]), "Lamp at signal " + signal[1] + " went off");
        });

        plan.look(0, "far lamp comes back when the feeding cooldown ends (about a minute)");
    }


    /**
     * Pen locked to someone else refuses the test player.
     */
    private void locked(Plan plan, BlockPos pos)
    {
        plan.step(0, "reset: 4 cows locked to someone else", () ->
        {
            this.refill(pos, cows(4));
            this.pen(pos).setOwner(UUID.nameUUIDFromBytes("animal_pen_debug:stranger".getBytes()));
        });

        plan.step(20, "milking refused", () ->
        {
            this.use(plan.player, pos, new ItemStack(Items.BUCKET));
            assertTrue(this.hand(plan.player).is(Items.BUCKET), "Bucket became " + this.hand(plan.player));
        });

        plan.step(20, "killing refused", () ->
        {
            this.attack(plan.player, pos);
            assertEquals(4, this.pen(pos).getAnimalCount(), "cows after attack");
        });
    }


    /**
     * Protected amount stops killing at 3 of 4.
     */
    private void protectedAmount(Plan plan, BlockPos pos)
    {
        plan.step(0, "reset: 4 cows, 3 protected", () ->
        {
            this.refill(pos, cows(4));
            this.pen(pos).setProtectedAmount(3);
        });

        for (int i = 1; i <= 3; i++)
        {
            plan.step(15, "attack " + i, () -> this.attack(plan.player, pos));
        }

        plan.step(10, "3 cows left", () -> assertEquals(3, this.pen(pos).getAnimalCount(), "cows"));
    }


    /**
     * Feeding at maximum minus one stops at maximum.
     */
    private void maximum(Plan plan, BlockPos pos)
    {
        long maximum = AnimalPen.config().getMaximalAnimalCount();

        if (maximum <= 0)
        {
            plan.look(0, "no maximum animal count configured, nothing to check");
        }
        else
        {
            plan.step(0, "reset: " + (maximum - 1) + " cows", () -> this.refill(pos, cows(maximum - 1)));

            plan.step(20, "feed 16 wheat: stops at " + maximum, () ->
            {
                this.use(plan.player, pos, new ItemStack(Items.WHEAT, 16));
                assertEquals(maximum, this.pen(pos).getAnimalCount(), "cows after feeding");
            });

            plan.step(20, "full pen takes no wheat", () ->
            {
                this.refill(pos, cows(maximum));
                this.use(plan.player, pos, new ItemStack(Items.WHEAT, 16));
                assertEquals(16, plan.player.getInventory().countItem(Items.WHEAT), "wheat left");
            });
        }
    }


    /**
     * White sheep dies first, then black: the second death animation must show a black sheep.
     */
    private void dyingSheep(Plan plan, BlockPos pos)
    {
        BlockPos blackPos = pos.east();

        plan.step(0, "reset: white and black sheep", () ->
        {
            this.refill(pos, this.sheep(DyeColor.WHITE));
            this.refill(blackPos, this.sheep(DyeColor.BLACK));
        });

        plan.step(20, "kill white sheep", () -> this.attack(plan.player, pos));
        plan.look(0, "white sheep death animation");
        plan.step(40, "kill black sheep", () -> this.attack(plan.player, blackPos));
        plan.look(0, "death animation shows a BLACK sheep");
    }


    /**
     * Deposit, merge, refuse other animal, split and take out.
     */
    private void deposit(Plan plan, BlockPos pos)
    {
        plan.step(0, "reset: empty pen", () ->
        {
            this.pen(pos).getInventory().clearContent();
            this.pen(pos).triggerUpdate();
            PenFixture.setCrouching(plan.player, false);
        });

        plan.step(20, "deposit cage with 2 cows", () ->
        {
            assertTrue(this.use(plan.player, pos, cows(2)), "Cage was not deposited");
            assertEquals(2, this.pen(pos).getAnimalCount(), "cows");
        });

        plan.step(20, "merge cage with 3 cows", () ->
        {
            assertTrue(this.use(plan.player, pos, cows(3)), "Cage was not merged");
            assertEquals(5, this.pen(pos).getAnimalCount(), "cows");
        });

        plan.step(20, "cage of pigs refused", () ->
        {
            ItemStack pigs = PenFixture.createStorage(this.level, PenKind.PEN, EntityTypes.PIG, 1);
            assertFalse(this.use(plan.player, pos, pigs), "Pigs merged into cows");
            assertEquals(5, this.pen(pos).getAnimalCount(), "cows");
        });

        plan.step(20, "crouch with empty cage: split off 2", () ->
        {
            PenFixture.setCrouching(plan.player, true);
            this.use(plan.player, pos, new ItemStack(AnimalPensItemRegistry.ANIMAL_CAGE.get()));
            assertEquals(3, this.pen(pos).getAnimalCount(), "cows left in pen");
            assertEquals(2, PenFixture.storedAmount(this.hand(plan.player)), "cows in cage");
        });

        plan.step(20, "crouch with empty hand: take cage out", () ->
        {
            this.use(plan.player, pos, ItemStack.EMPTY);
            PenFixture.setCrouching(plan.player, false);
            assertTrue(this.pen(pos).getInventory().isEmpty(), "Cage still in pen");
            assertEquals(3, PenFixture.storedAmount(this.hand(plan.player)), "cows in taken out cage");
        });
    }


    /**
     * Catch a live cow with an empty cage, then release it.
     */
    private void catchAndRelease(Plan plan, BlockPos pos)
    {
        BlockPos cowPos = pos.east();
        Cow[] cow = new Cow[1];

        plan.step(0, "reset: spawn a cow", () ->
        {
            this.cowsAround(cowPos).forEach(Entity::discard);
            cow[0] = EntityTypes.COW.create(this.level, EntitySpawnReason.TRIGGERED);
            assertTrue(cow[0] != null, "Could not create a cow");
            cow[0].snapTo(cowPos.getX() + 0.5, cowPos.getY(), cowPos.getZ() + 0.5, 0, 0);
            this.level.addFreshEntity(cow[0]);
            PenFixture.setCrouching(plan.player, false);
        });

        plan.step(20, "catch it with an empty cage", () ->
        {
            plan.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AnimalPensItemRegistry.ANIMAL_CAGE.get()));
            plan.player.interactOn(cow[0], InteractionHand.MAIN_HAND, Vec3.ZERO);

            assertTrue(cow[0].isRemoved(), "Cow is still in the world");
            assertEquals(1, PenFixture.storedAmount(this.hand(plan.player)), "cows in cage");
        });

        plan.step(20, "crouch and release it", () ->
        {
            PenFixture.setCrouching(plan.player, true);

            BlockPos ground = cowPos.below();
            PenFixture.clickBlock(this.level, ground, plan.player);
            PenFixture.setCrouching(plan.player, false);

            assertEquals(1, this.cowsAround(cowPos).size(), "released cows");
            assertEquals(0, PenFixture.storedAmount(this.hand(plan.player)), "cows left in cage");
        });

        plan.step(40, "remove released cow", () -> this.cowsAround(cowPos).forEach(Entity::discard));
    }


    /**
     * Copper aviaries in all four rotations: scraped from oxidized down to unaffected, waxed, and the wax removed
     * again, with real right-clicks. After every click each aviary must have the expected block, keep its facing
     * and decoration, and keep its 3 parrots; no bird catcher and no parrot may come out.
     */
    private void copperAviary(Plan plan, BlockPos pos)
    {
        plan.step(0, "reset: 4 oxidized copper aviaries, one per facing, 3 parrots each",
            () -> this.builder.placeCopperAviaries(pos));

        plan.step(COPPER_STEP_DELAY, "axe scrapes oxidized to weathered",
            () -> this.useOnAviaries(plan.player, pos, Items.IRON_AXE, copper(WeatheringCopper.WeatherState.WEATHERED)));
        plan.step(COPPER_STEP_DELAY, "axe scrapes weathered to exposed",
            () -> this.useOnAviaries(plan.player, pos, Items.IRON_AXE, copper(WeatheringCopper.WeatherState.EXPOSED)));
        plan.step(COPPER_STEP_DELAY, "axe scrapes exposed to unaffected",
            () -> this.useOnAviaries(plan.player, pos, Items.IRON_AXE, copper(WeatheringCopper.WeatherState.UNAFFECTED)));
        plan.step(COPPER_STEP_DELAY, "axe on unaffected changes nothing",
            () -> this.useOnAviaries(plan.player, pos, Items.IRON_AXE, copper(WeatheringCopper.WeatherState.UNAFFECTED)));
        plan.step(COPPER_STEP_DELAY, "honeycomb waxes",
            () -> this.useOnAviaries(plan.player, pos, Items.HONEYCOMB, waxedCopper()));
        plan.step(COPPER_STEP_DELAY, "axe removes the wax",
            () -> this.useOnAviaries(plan.player, pos, Items.IRON_AXE, copper(WeatheringCopper.WeatherState.UNAFFECTED)));

        plan.look(COPPER_STEP_DELAY, "each aviary still faces its own way, with farmland decoration and parrots");
    }


    /**
     * Right-clicks every aviary of the copper station with the item and checks the result.
     */
    private void useOnAviaries(ServerPlayer player, BlockPos pos, Item item, Block expected)
    {
        DebugWorldBuilder.copperAviaries(pos).forEach((aviaryPos, facing) ->
        {
            BlockState before = this.level.getBlockState(aviaryPos);
            this.use(player, aviaryPos, new ItemStack(item));
            BlockState after = this.level.getBlockState(aviaryPos);
            String where = "aviary facing " + facing.getName();

            assertTrue(after.is(expected), where + " is " + BuiltInRegistries.BLOCK.getKey(after.getBlock()) +
                " instead of " + BuiltInRegistries.BLOCK.getKey(expected));
            assertTrue(after.getValue(HorizontalDirectionalBlock.FACING) == facing,
                where + " turned to " + after.getValue(HorizontalDirectionalBlock.FACING));
            assertTrue(after.getValue(AviaryBlock.DECORATION) == before.getValue(AviaryBlock.DECORATION),
                where + " decoration changed from " + before.getValue(AviaryBlock.DECORATION) + " to " +
                    after.getValue(AviaryBlock.DECORATION));
            assertEquals(3, this.pen(aviaryPos).getAnimalCount(), "parrots in " + where);
        });

        AABB area = new AABB(pos).inflate(3);
        assertEquals(0, this.level.getEntitiesOfClass(Parrot.class, area).size(), "parrots out of the aviaries");
        assertEquals(0, this.level.getEntitiesOfClass(ItemEntity.class, area,
                entity -> entity.getItem().is(AnimalPensItemRegistry.BIRD_CATCHER.get())).size(),
            "bird catchers dropped");
    }


    private static Block copper(WeatheringCopper.WeatherState stage)
    {
        return AnimalPenBlockRegistry.COPPER_AVIARIES.get(stage).get();
    }


    private static Block waxedCopper()
    {
        return AnimalPenBlockRegistry.WAXED_COPPER_AVIARIES.get(WeatheringCopper.WeatherState.UNAFFECTED).get();
    }


    /**
     * Red mooshroom: milk and mushroom stew, but flowers are refused (only brown ones take them).
     */
    private void redMooshroom(Plan plan, BlockPos pos)
    {
        plan.step(0, "reset: 4 red mooshrooms",
            () -> this.refill(pos, DebugWorldBuilder.mooshroomStorage(this.level, "red", 4)));

        plan.step(20, "bucket gives milk", () ->
            this.useAndExpect(plan.player, pos, Items.BUCKET, Items.MILK_BUCKET));

        plan.step(20, "bowl gives mushroom stew", () ->
            this.useAndExpect(plan.player, pos, Items.BOWL, Items.MUSHROOM_STEW));

        plan.step(20, "flower refused", () ->
        {
            assertFalse(this.use(plan.player, pos, new ItemStack(Items.DANDELION)), "Red mooshroom took a flower");
            assertTrue(this.hand(plan.player).is(Items.DANDELION), "Flower was used up");
            assertFalse(this.hasEffect(pos), "Red mooshroom got a stew effect");
        });
    }


    /**
     * Brown mooshroom: plain stew, flower sets an effect, second flower fails, bowl gives suspicious stew and
     * clears the effect, then plain stew again.
     */
    private void brownMooshroom(Plan plan, BlockPos pos)
    {
        plan.step(0, "reset: 4 brown mooshrooms",
            () -> this.refill(pos, DebugWorldBuilder.mooshroomStorage(this.level, "brown", 4)));

        plan.step(20, "bucket gives milk", () ->
            this.useAndExpect(plan.player, pos, Items.BUCKET, Items.MILK_BUCKET));

        plan.step(20, "bowl without effect gives mushroom stew", () ->
            this.useAndExpect(plan.player, pos, Items.BOWL, Items.MUSHROOM_STEW));

        plan.step(20, "flower sets stew effect", () ->
        {
            this.use(plan.player, pos, new ItemStack(Items.DANDELION));
            assertTrue(this.hasEffect(pos), "Brown mooshroom has no stew effect after a flower");
        });

        plan.step(20, "second flower fails and is kept", () ->
        {
            this.use(plan.player, pos, new ItemStack(Items.POPPY));
            assertTrue(this.hand(plan.player).is(Items.POPPY), "Second flower was used up");
            assertTrue(this.hasEffect(pos), "Stew effect was lost");
        });
        plan.look(0, "smoke particles for the failed flower");

        plan.step(20, "bowl gives suspicious stew and clears the effect", () ->
        {
            this.useAndExpect(plan.player, pos, Items.BOWL, Items.SUSPICIOUS_STEW);
            assertFalse(this.hasEffect(pos), "Stew effect was not cleared");
        });

        plan.step(20, "next bowl gives mushroom stew again", () ->
            this.useAndExpect(plan.player, pos, Items.BOWL, Items.MUSHROOM_STEW));

        // Every flower the mooshroom accepts must give the stew effect vanilla gives for that flower.
        for (ItemStack flower : this.mooshroomFlowers())
        {
            plan.check(20, BuiltInRegistries.ITEM.getKey(flower.getItem()) + " gives its stew effect",
                () -> this.checkFlowerEffect(plan.player, pos, flower));
        }
    }


    /**
     * Fresh brown mooshrooms are fed the flower, then milked with a bowl: both the stored effect and the stew's
     * effect must be the flower's vanilla suspicious stew effect.
     */
    private void checkFlowerEffect(ServerPlayer player, BlockPos pos, ItemStack flower)
    {
        if (!(Block.byItem(flower.getItem()) instanceof FlowerBlock flowerBlock))
        {
            throw new ScenarioRunner.Skip("not a flower block, no vanilla stew effect to compare");
        }

        Tag expected = PenFixture.stewEffects(flowerBlock);

        this.refill(pos, DebugWorldBuilder.mooshroomStorage(this.level, "brown", 4));

        this.use(player, pos, flower.copy());
        Tag stored = PenFixture.animalTag(this.pen(pos)).get(PenFixture.MOOSHROOM_STEW_EFFECTS);
        assertTrue(expected.equals(stored), "mooshroom stew effects: expected " + expected + ", found " + stored);

        this.useAndExpect(player, pos, Items.BOWL, Items.SUSPICIOUS_STEW);

        ItemStack stew = ItemStack.EMPTY;

        for (int i = 0; i < player.getInventory().getContainerSize(); i++)
        {
            if (player.getInventory().getItem(i).is(Items.SUSPICIOUS_STEW))
            {
                stew = player.getInventory().getItem(i);
            }
        }

        SuspiciousStewEffects effects = stew.get(DataComponents.SUSPICIOUS_STEW_EFFECTS);
        assertTrue(flowerBlock.getSuspiciousEffects().equals(effects),
            "suspicious stew effects: expected " + flowerBlock.getSuspiciousEffects() + ", found " + effects);
    }


    /**
     * Items of the mooshroom's flower interaction, as loaded from data.
     */
    private List<ItemStack> mooshroomFlowers()
    {
        List<AnimalInteraction> interactions = PenFixture.interactions(EntityTypes.MOOSHROOM);
        List<ItemStack> flowers = new ArrayList<>();

        if (interactions != null)
        {
            interactions.stream().
                filter(interaction -> interaction.id().equals("flower")).
                findFirst().
                ifPresent(interaction -> flowers.addAll(distinctItems(interaction)));
        }

        return flowers;
    }


    /**
     * Kills with a Fire Aspect sword drop only cooked beef; kills with a plain sword drop only raw beef.
     */
    private void fireAspect(Plan plan, BlockPos pos)
    {
        plan.step(0, "reset: 16 cows, no drops around", () ->
        {
            this.refill(pos, cows(16));
            this.droppedItems(pos).forEach(Entity::discard);
        });

        for (int i = 1; i <= FIRE_ASPECT_KILLS; i++)
        {
            plan.step(10, "kill cow " + i + " with Fire Aspect",
                () -> this.attackWith(plan.player, pos, DebugWorldBuilder.fireAspectSword(this.level)));
        }

        plan.step(10, "only cooked beef dropped", () ->
        {
            assertTrue(this.droppedCount(pos, Items.COOKED_BEEF) > 0, "No cooked beef dropped");
            assertEquals(0, this.droppedCount(pos, Items.BEEF), "raw beef dropped with Fire Aspect");
        });
        plan.step(20, "clear drops", () -> this.droppedItems(pos).forEach(Entity::discard));

        for (int i = 1; i <= FIRE_ASPECT_KILLS; i++)
        {
            plan.step(10, "kill cow " + i + " with a plain sword",
                () -> this.attackWith(plan.player, pos, new ItemStack(Items.IRON_SWORD)));
        }

        plan.step(10, "only raw beef dropped", () ->
        {
            assertTrue(this.droppedCount(pos, Items.BEEF) > 0, "No raw beef dropped");
            assertEquals(0, this.droppedCount(pos, Items.COOKED_BEEF), "cooked beef dropped without Fire Aspect");
        });

        plan.cleanup(20, "remove drops", () -> this.droppedItems(pos).forEach(Entity::discard));
    }


// ---------------------------------------------------------------------
// Section: Animals
// ---------------------------------------------------------------------


    /**
     * Tries every item interaction of the animal on its pen, as a player. Before each interaction the original
     * cage is put back with the animal count that interaction needs; after the last one the pen is left as it is.
     */
    private ScenarioRunner.Scenario animal(PenKind kind, EntityType<?> type, BlockPos pos)
    {
        String name = kind.id() + " " + BuiltInRegistries.ENTITY_TYPE.getKey(type);
        BlockPos viewPos = pos.south(3);
        Plan plan = new Plan(this.level, viewPos);
        ItemStack[] original = new ItemStack[1];

        plan.step(0, "remember pen contents", () ->
        {
            original[0] = this.pen(pos).getInventory().getItem(0).copy();
            assertFalse(original[0].isEmpty(), "Pen is empty, rebuild the debug world");
        });

        this.catchAndReleaseAnimal(plan, kind, type, pos.south(2));

        List<AnimalInteraction> interactions = PenFixture.interactions(type);

        if (interactions == null || interactions.isEmpty())
        {
            plan.step(0, "has interactions", () ->
            {
                throw new IllegalStateException("no interactions are loaded for this animal");
            });
        }
        else
        {
            for (int i = 0; i < interactions.size(); i++)
            {
                AnimalInteraction interaction = interactions.get(i);
                List<ItemStack> items = distinctItems(interaction);

                if (!interaction.ingredient().isEmpty() && items.isEmpty())
                {
                    plan.check(ANIMAL_STEP_DELAY, "'" + interaction.id() + "' #" + i, () ->
                    {
                        throw new IllegalStateException("ingredient resolves to no items");
                    });
                }

                // Every accepted item, so each food (and each dye, tool, bucket) is tried, not only the first.
                for (ItemStack item : items)
                {
                    plan.check(ANIMAL_STEP_DELAY,
                        "'" + interaction.id() + "' #" + i + " with " + BuiltInRegistries.ITEM.getKey(item.getItem()),
                        () -> this.tryInteraction(plan.player, pos, original[0], interaction, item));
                }
            }
        }

        // The pen stays as the last interaction left it (clear and build reset the world); only loot on the ground
        // is removed, so it does not pile up along the animal rows.
        plan.cleanup(ANIMAL_STEP_DELAY, "remove dropped loot", () -> this.droppedItems(pos).forEach(Entity::discard));

        return new ScenarioRunner.Scenario(name, viewPos, plan.steps);
    }


    /**
     * Spawns the animal in front of its pen, catches it with an empty storage item of the pen's kind, then crouches
     * and releases it back on the ground. These earn the catch advancements and the release advancement.
     */
    private void catchAndReleaseAnimal(Plan plan, PenKind kind, EntityType<?> type, BlockPos spawnPos)
    {
        Mob[] animal = new Mob[1];
        String typeName = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();

        plan.check(ANIMAL_STEP_DELAY, "catch a " + typeName + " with " + BuiltInRegistries.ITEM.getKey(kind.storageItem()), () ->
        {
            this.animalsAround(type, spawnPos, 8).forEach(Entity::discard);

            if (!(type.create(this.level, EntitySpawnReason.TRIGGERED) instanceof Mob mob))
            {
                throw new IllegalStateException("could not create the animal");
            }

            mob.snapTo(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, 0, 0);
            this.level.addFreshEntity(mob);
            animal[0] = mob;

            PenFixture.setCrouching(plan.player, false);
            plan.player.getInventory().clearContent();
            plan.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(kind.storageItem()));
            plan.player.interactOn(mob, InteractionHand.MAIN_HAND, Vec3.ZERO);

            assertTrue(mob.isRemoved(), "animal is still in the world");
            assertEquals(1, PenFixture.storedAmount(this.hand(plan.player)), "animals in the storage item");
        });

        plan.check(ANIMAL_STEP_DELAY, "release the " + typeName, () ->
        {
            if (animal[0] == null || !animal[0].isRemoved() || PenFixture.storedAmount(this.hand(plan.player)) != 1)
            {
                throw new ScenarioRunner.Skip("nothing was caught");
            }

            PenFixture.setCrouching(plan.player, true);
            BlockPos ground = spawnPos.below();
            PenFixture.clickBlock(this.level, ground, plan.player);
            PenFixture.setCrouching(plan.player, false);

            assertEquals(1, this.animalsAround(type, spawnPos, 2).size(), "released animals");
            assertEquals(0, PenFixture.storedAmount(this.hand(plan.player)), "animals left in the storage item");
        });

        plan.cleanup(ANIMAL_STEP_DELAY, "remove the released " + typeName,
            () -> this.animalsAround(type, spawnPos, 8).forEach(Entity::discard));
    }


    private List<Mob> animalsAround(EntityType<?> type, BlockPos pos, int radius)
    {
        return this.level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(radius), mob -> mob.getType() == type);
    }


    /**
     * Items the interaction accepts, without repeating the same item (tags can list one item twice).
     */
    private static List<ItemStack> distinctItems(AnimalInteraction interaction)
    {
        List<ItemStack> items = new ArrayList<>();

        for (ItemStackTemplate template : interaction.ingredient().getItems())
        {
            ItemStack candidate = template.create();

            if (items.stream().noneMatch(item -> ItemStack.isSameItemSameComponents(item, candidate)))
            {
                items.add(candidate.copy());
            }
        }

        return items;
    }


    /**
     * Finds an animal count where this interaction is the one matched for the item, then uses the item on the pen
     * and checks that it succeeded and started its cooldown.
     */
    private void tryInteraction(ServerPlayer player,
        BlockPos pos,
        ItemStack original,
        AnimalInteraction interaction,
        ItemStack candidate)
    {
        ItemStack item = candidate.copy();
        boolean consume = interaction.consumer() instanceof ConsumerEntry.Consume;
        item.setCount(consume ? Math.min(16, item.getMaxStackSize()) : 1);

        long count = this.prepareMatching(pos, original, interaction, item);

        if (count < 0)
        {
            throw new ScenarioRunner.Skip("no tested animal count matches it, or another interaction is first");
        }

        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, item.copy());

        // Consumers not limited to the stack count the whole inventory: give unstackable food (buckets) in
        // several stacks after the hotbar, as a player would carry it.
        if (interaction.consumer() instanceof ConsumerEntry.Consume consumer && !consumer.limitToStack())
        {
            int stacks = Math.min(9, (16 + item.getCount() - 1) / item.getCount());

            for (int i = 1; i < stacks; i++)
            {
                player.getInventory().setItem(Inventory.getSelectionSize() + i, item.copy());
            }
        }

        AbstractAnimalPenBlockEntity pen = this.pen(pos);
        int before = player.getInventory().countItem(item.getItem());
        boolean success = PenFixture.clickBlock(this.level, pos, player).consumesAction();
        pen.triggerUpdate();

        assertTrue(success, "using " + item + " with " + count + " animals was not successful");

        // A click that succeeds but takes nothing would give endless loot or animals.
        ItemStack hand = player.getItemInHand(InteractionHand.MAIN_HAND);

        if (interaction.consumer() instanceof ConsumerEntry.Consume)
        {
            assertTrue(player.getInventory().countItem(item.getItem()) < before,
                "using " + item + " with " + count + " animals used up none of it");
        }
        else if (interaction.consumer() instanceof ConsumerEntry.Replace)
        {
            assertTrue(!ItemStack.matches(hand, item), item + " was not replaced");
        }
        else if (interaction.consumer() instanceof ConsumerEntry.Damage)
        {
            assertTrue(hand.isEmpty() || hand.getDamageValue() > item.getDamageValue(), item + " was not damaged");
        }

        if (interaction.cooldown() != null && !pen.getInventory().isEmpty())
        {
            assertTrue(PenFixture.cooldowns(pen).contains(interaction.id()), "cooldown was not applied");
        }
    }


    /**
     * Puts a copy of the original cage with each tested animal count into the pen until the interaction is the
     * one matched for the item.
     *
     * @return the matching count, or -1 if none matched
     */
    private long prepareMatching(BlockPos pos, ItemStack original, AnimalInteraction interaction, ItemStack item)
    {
        long found = -1;
        int index = 0;

        while (found < 0 && index < ANIMAL_COUNTS.length)
        {
            long count = ANIMAL_COUNTS[index++];

            ItemStack storage = original.copy();
            PenFixture.editStorage(storage, tag ->
            {
                CompoundTag animalData = tag.getCompoundOrEmpty(AnimalPenCompoundTags.TAG_ANIMAL_DATA);
                animalData.putLong(AnimalPenCompoundTags.TAG_AMOUNT, count);
                animalData.remove(AnimalPenCompoundTags.TAG_COOLDOWN);
            });
            // Tag conditions, such as bee pollen for honey or sheep colour for shearing, are met by preparing tags.
            PenFixture.editStorage(storage, tag -> InteractionSetup.applyConditions(tag, interaction));

            this.restore(pos, storage);
            AbstractAnimalPenBlockEntity pen = this.pen(pos);

            Optional<AnimalInteraction> matched = pen.getStoredAnimal().flatMap(animal ->
                AnimalPenInteractionRegistry.matchInteraction(animal, PenFixture.storage(pen), item, pen));

            if (matched.isPresent() && matched.get() == interaction)
            {
                found = count;
            }
        }

        return found;
    }


    /**
     * Puts given cage into the pen without changing owner or protected amount.
     */
    private void restore(BlockPos pos, ItemStack storage)
    {
        AbstractAnimalPenBlockEntity pen = this.pen(pos);
        PenFixture.fill(pen, storage.copy());
        pen.triggerUpdate();
    }


// ---------------------------------------------------------------------
// Section: Helpers
// ---------------------------------------------------------------------


    private AbstractAnimalPenBlockEntity pen(BlockPos pos)
    {
        if (!(this.level.getBlockEntity(pos) instanceof AbstractAnimalPenBlockEntity pen))
        {
            throw new IllegalStateException("No pen at " + pos.toShortString() + ", run /animalpen_debug build");
        }

        return pen;
    }


    private Container container(BlockPos pos)
    {
        if (!(this.level.getBlockEntity(pos) instanceof Container container))
        {
            throw new IllegalStateException("No container at " + pos.toShortString() + ", run /animalpen_debug build");
        }

        return container;
    }


    /**
     * Replaces pen contents and resets its owner and protected amount.
     */
    private void refill(BlockPos pos, ItemStack storage)
    {
        AbstractAnimalPenBlockEntity pen = this.pen(pos);
        pen.setOwner(null);
        pen.setProtectedAmount(0);
        PenFixture.fill(pen, storage);
        pen.triggerUpdate();
    }


    /**
     * Uses item on the block with an otherwise empty inventory, so results are easy to find.
     */
    private boolean use(ServerPlayer player, BlockPos pos, ItemStack item)
    {
        player.getInventory().clearContent();
        boolean result = PenFixture.useOnBlock(this.level, pos, player, item);
        this.pen(pos).triggerUpdate();
        return result;
    }


    private void useAndExpect(ServerPlayer player, BlockPos pos, Item used, Item expected)
    {
        this.use(player, pos, new ItemStack(used));

        assertEquals(1, player.getInventory().countItem(expected),
            "count of " + expected + " after using " + used + " (hand: " + this.hand(player) + ")");
    }


    private void attack(ServerPlayer player, BlockPos pos)
    {
        this.attackWith(player, pos, new ItemStack(Items.IRON_SWORD));
    }


    private void attackWith(ServerPlayer player, BlockPos pos, ItemStack weapon)
    {
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        PenFixture.attackPen(player, this.pen(pos));
    }


    private int droppedCount(BlockPos pos, Item item)
    {
        return this.droppedItems(pos).stream().
            map(ItemEntity::getItem).
            filter(stack -> stack.is(item)).
            mapToInt(ItemStack::getCount).
            sum();
    }


    private void pressButton(BlockPos pos)
    {
        BlockState state = this.level.getBlockState(pos);

        if (!(state.getBlock() instanceof ButtonBlock button))
        {
            throw new IllegalStateException("No button at " + pos.toShortString());
        }

        button.press(state, this.level, pos, null);
    }


    private void setOnly(BlockPos pos, ItemStack item)
    {
        Container container = this.container(pos);
        container.clearContent();
        container.setItem(0, item);
    }


    private int itemCount(BlockPos pos)
    {
        int count = 0;

        if (this.level.getBlockEntity(pos) instanceof Container container)
        {
            for (int i = 0; i < container.getContainerSize(); i++)
            {
                count += container.getItem(i).getCount();
            }
        }

        return count;
    }


    /**
     * Same position rule as the builder: lamp under the dust at index (signal - 1).
     */
    private boolean lampLit(BlockPos stationPos, int signal)
    {
        BlockState lamp = this.level.getBlockState(stationPos.east(2 + signal - 1).below());

        if (!lamp.hasProperty(RedstoneLampBlock.LIT))
        {
            throw new IllegalStateException("No lamp for signal " + signal + ", rebuild the debug world");
        }

        return lamp.getValue(RedstoneLampBlock.LIT);
    }


    private boolean hasEffect(BlockPos pos)
    {
        return PenFixture.animalTag(this.pen(pos)).contains(PenFixture.MOOSHROOM_STEW_EFFECTS);
    }


    private List<ItemEntity> droppedItems(BlockPos pos)
    {
        return this.level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3));
    }


    private List<Cow> cowsAround(BlockPos pos)
    {
        return this.level.getEntitiesOfClass(Cow.class, new AABB(pos).inflate(2));
    }


    private ItemStack hand(ServerPlayer player)
    {
        return player.getItemInHand(InteractionHand.MAIN_HAND);
    }


    private ItemStack cows(long amount)
    {
        return PenFixture.createStorage(this.level, PenKind.PEN, EntityTypes.COW, amount);
    }


    private ItemStack sheep(DyeColor color)
    {
        ItemStack storage = PenFixture.createStorage(this.level, PenKind.PEN, EntityTypes.SHEEP, 4);
        PenFixture.editStorage(storage,
            tag -> tag.getCompoundOrEmpty(AnimalPenCompoundTags.TAG_ANIMAL).putByte("Color", (byte) color.getId()));
        return storage;
    }


// ---------------------------------------------------------------------
// Section: Plan
// ---------------------------------------------------------------------


    /**
     * Collects steps of one scenario, with its own test player standing next to the station.
     */
    private static final class Plan
    {
        private Plan(ServerLevel level, BlockPos standPos)
        {
            this.player = TestPlayers.create(level, standPos, "ScenarioTester");
            AdvancementTracker.remember(this.player);
        }


        /**
         * Step that later steps depend on: when it fails, the rest of the scenario is skipped.
         */
        private void step(int delay, String name, Runnable action)
        {
            this.steps.add(new ScenarioRunner.Step(delay, name, action, ScenarioRunner.StepKind.CHECK));
        }


        /**
         * Step that later steps do not depend on.
         */
        private void check(int delay, String name, Runnable action)
        {
            this.steps.add(new ScenarioRunner.Step(delay, name, action, ScenarioRunner.StepKind.INDEPENDENT));
        }


        private void look(int delay, String what)
        {
            this.steps.add(new ScenarioRunner.Step(delay, what, () -> {}, ScenarioRunner.StepKind.LOOK));
        }


        /**
         * Step that always runs, also after a failed step.
         */
        private void cleanup(int delay, String name, Runnable action)
        {
            this.steps.add(new ScenarioRunner.Step(delay, name, action, ScenarioRunner.StepKind.CLEANUP));
        }


        private final ServerPlayer player;

        private final List<ScenarioRunner.Step> steps = new ArrayList<>();
    }


    private static final int HOPPER_KILLS = 8;

    /**
     * Cows killed with each sword. A cow always drops at least one beef, so each run has drops to check.
     */
    private static final int FIRE_ASPECT_KILLS = 3;

    /**
     * Ticks between interactions of one animal: long enough to see each one.
     */
    private static final int ANIMAL_STEP_DELAY = 10;

    /**
     * Ticks between copper aviary clicks, long enough to see each stage.
     */
    private static final int COPPER_STEP_DELAY = 30;

    /**
     * Ticks between dye changes: 3 seconds, long enough to see each colour.
     */
    private static final int DYE_DELAY = 60;

    /**
     * Animal counts tried until the interaction's conditions match, same as the interaction game tests.
     */
    private static final long[] ANIMAL_COUNTS = {4, 2, 1, 8, 16};

    private final ServerLevel level;

    private final DebugWorldBuilder builder;
}
