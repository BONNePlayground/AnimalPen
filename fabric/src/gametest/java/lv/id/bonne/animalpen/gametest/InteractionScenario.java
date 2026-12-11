//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest;


import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.gametest.util.CaseReport;
import lv.id.bonne.animalpen.gametest.util.InteractionSetup;
import lv.id.bonne.animalpen.gametest.util.PenFixture;
import lv.id.bonne.animalpen.gametest.util.PenKind;
import lv.id.bonne.animalpen.gametest.util.TestPlayers;
import lv.id.bonne.animalpen.interaction.ingredient.ConsumerEntry;
import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import lv.id.bonne.animalpen.registries.AnimalPenFunctionRegistry;
import lv.id.bonne.animalpen.registries.AnimalPenInteractionRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;


/**
 * Runs every loaded interaction of one animal in one container type, either by player or by dispenser, and
 * checks the generic contract of interactions: consumption, cooldown, animal count changes.
 */
public final class InteractionScenario
{
    /**
     * Who performs the interaction.
     */
    public enum Driver
    {
        PLAYER,
        DISPENSER
    }


    public InteractionScenario(GameTestHelper helper, PenKind kind, EntityType<?> entityType, Driver driver)
    {
        this.helper = helper;
        this.level = helper.getLevel();
        this.kind = kind;
        this.entityType = entityType;
        this.driver = driver;
        this.report = new CaseReport(kind.id() + "/" + BuiltInRegistries.ENTITY_TYPE.getKey(entityType) + "/" +
            driver.name().toLowerCase());
    }


    public void run()
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.placePen(this.helper, this.kind);

        if (this.driver == Driver.PLAYER)
        {
            this.player = TestPlayers.create(this.helper, "PenTester");
        }
        else
        {
            this.dispenser = PenFixture.placeDispenser(this.helper);
        }

        List<AnimalInteraction> interactions = PenFixture.interactions(this.entityType);

        if (PenFixture.createStorage(this.level, this.kind, this.entityType, 1).isEmpty())
        {
            this.report.fail("entity type does not create a mob, so it cannot be stored");
        }
        else if (interactions == null || interactions.isEmpty())
        {
            this.report.fail("no interactions are loaded for this animal");
        }
        else
        {
            // Passive interactions do not depend on who interacts, but both drivers test them: for animals that
            // only have passive interactions (bat, parrot, polar bear) the dispenser test would check nothing.
            this.report.guarded("passive interactions", () -> this.testPassiveInteractions(pen, interactions));

            for (int i = 0; i < interactions.size(); i++)
            {
                AnimalInteraction interaction = interactions.get(i);

                if (!interaction.ingredient().isEmpty())
                {
                    String name = "'" + interaction.id() + "' #" + i;
                    this.report.guarded(name, () -> this.testActiveInteraction(pen, interaction, name));
                    PenFixture.clearDroppedItems(this.helper);
                }
            }
        }

        this.report.finish(this.helper);
    }


    /**
     * Ticks the pen once and checks that every passive interaction that matches its conditions got its cooldown.
     */
    private void testPassiveInteractions(AbstractAnimalPenBlockEntity pen, List<AnimalInteraction> interactions)
    {
        PenFixture.fill(pen, PenFixture.createStorage(this.level, this.kind, this.entityType, 4));
        ItemStack storage = PenFixture.storage(pen);

        List<AnimalInteraction> expectingCooldown = interactions.stream().
            filter(interaction -> interaction.ingredient().isEmpty()).
            filter(interaction -> interaction.cooldown() != null).
            filter(interaction -> interaction.matchRequirements(storage, pen)).
            filter(interaction -> interaction.matchAllConditions(storage, pen)).
            toList();

        pen.tick();

        CompoundTag cooldowns = PenFixture.cooldowns(pen);

        for (AnimalInteraction interaction : expectingCooldown)
        {
            this.report.check(cooldowns.contains(interaction.id()),
                () -> "passive '" + interaction.id() + "' did not start its cooldown after pen tick");
        }

        PenFixture.clearDroppedItems(this.helper);
    }


    /**
     * Performs one interaction that requires an item and verifies its results.
     */
    private void testActiveInteraction(AbstractAnimalPenBlockEntity pen, AnimalInteraction interaction, String name)
    {
        ItemStack[] candidates = Arrays.stream(interaction.ingredient().getItems()).
            map(ItemStackTemplate::create).
            toArray(ItemStack[]::new);

        if (candidates.length == 0)
        {
            this.report.skip(name + ": ingredient resolves to no items (see data validation test)");
            return;
        }

        ItemStack template = candidates[0].copy();
        template.setCount(interaction.consumer() instanceof ConsumerEntry.Consume ?
            Math.min(16, template.getMaxStackSize()) : 1);

        long animalCount = this.prepareMatchingPen(pen, interaction, template);

        if (animalCount >= 0)
        {
            this.runActiveInteraction(pen, interaction, name, template, animalCount);
        }
        else
        {
            // Interactions for a full pen (feeding_max_reached) need a maximum, and by default there is none.
            long previousMaximum = AnimalPen.config().getMaximalAnimalCount();
            AnimalPen.config().setMaximalAnimalCount(CAPPED_MAXIMUM);

            try
            {
                animalCount = this.prepareMatchingPen(pen, interaction, template);

                if (animalCount >= 0)
                {
                    this.runActiveInteraction(pen, interaction, name, template, animalCount);
                }
                else
                {
                    this.report.skip(name + ": no tested animal count matches its requirements and conditions, " +
                        "or other interaction is matched first");
                }
            }
            finally
            {
                AnimalPen.config().setMaximalAnimalCount(previousMaximum);
            }
        }
    }


    /**
     * Performs the interaction on a pen already filled with animalCount animals, and verifies its results.
     */
    private void runActiveInteraction(AbstractAnimalPenBlockEntity pen,
        AnimalInteraction interaction,
        String name,
        ItemStack template,
        long animalCount)
    {
        int stacks = supplyStacks(interaction, template);
        int available = template.getCount() * stacks;
        int expectedConsumption = expectedConsumption(interaction, animalCount, available);
        String itemName = BuiltInRegistries.ITEM.getKey(template.getItem()).toString();

        Outcome outcome = this.interact(pen, template.copy(), stacks);

        if (!outcome.success())
        {
            this.report.fail(name + ": interaction with " + itemName + " and " + animalCount +
                " animals was not successful");
            return;
        }

        this.checkConsumption(name, interaction, template, available, outcome, expectedConsumption);
        this.checkCooldown(name, pen, interaction, template);
        this.checkAnimalCount(name, pen, interaction, animalCount, expectedConsumption);

        this.report.passed();
    }


    /**
     * Fills pen with the first animal count for which given interaction is the one that is matched.
     *
     * @return used animal count, or -1 if none matched.
     */
    private long prepareMatchingPen(AbstractAnimalPenBlockEntity pen, AnimalInteraction interaction, ItemStack item)
    {
        long found = -1;
        int index = 0;

        while (found < 0 && index < ANIMAL_COUNTS.length)
        {
            long count = ANIMAL_COUNTS[index++];

            ItemStack storage = PenFixture.createStorage(this.level, this.kind, this.entityType, count);

            // Tag conditions, such as bee pollen for honey or sheep colour for shearing, are met by preparing tags.
            if (!storage.isEmpty())
            {
                PenFixture.editStorage(storage, tag -> InteractionSetup.applyConditions(tag, interaction));
            }

            PenFixture.fill(pen, storage);
            Mob animal = pen.getStoredAnimal().orElse(null);

            if (animal != null)
            {
                Optional<AnimalInteraction> matched = AnimalPenInteractionRegistry.matchInteraction(animal,
                    PenFixture.storage(pen),
                    item,
                    pen);

                if (matched.isPresent() && matched.get() == interaction)
                {
                    found = count;
                }
            }
        }

        return found;
    }


    /**
     * Performs interaction through player block use or through dispenser. The used item is in the main hand
     * or the first dispenser slot; {@code stacks - 1} extra copies of it are put in other slots.
     */
    private Outcome interact(AbstractAnimalPenBlockEntity pen, ItemStack item, int stacks)
    {
        if (this.driver == Driver.PLAYER)
        {
            Inventory inventory = this.player.getInventory();
            inventory.clearContent();

            // Extra stacks go after the hotbar, so they never land in the main hand slot.
            for (int i = 1; i < stacks; i++)
            {
                inventory.setItem(Inventory.getSelectionSize() + i, item.copy());
            }

            boolean success = PenFixture.useOnPen(this.helper, this.player, item);

            return new Outcome(success,
                this.player.getItemInHand(InteractionHand.MAIN_HAND),
                inventory.countItem(item.getItem()));
        }
        else
        {
            for (int i = 0; i < this.dispenser.getContainerSize(); i++)
            {
                this.dispenser.setItem(i, i < stacks ? item.copy() : ItemStack.EMPTY);
            }

            // Same call as DispenserMixin does.
            AbstractAnimalPenBlockEntity.InteractionResult result =
                pen.interactWithPen(this.level, this.dispenser, 0, this.dispenser.getItem(0));
            pen.triggerUpdate();

            int total = 0;

            for (int i = 0; i < this.dispenser.getContainerSize(); i++)
            {
                if (this.dispenser.getItem(i).is(item.getItem()))
                {
                    total += this.dispenser.getItem(i).getCount();
                }
            }

            return new Outcome(result.success(), this.dispenser.getItem(0), total);
        }
    }


    private void checkConsumption(String name,
        AnimalInteraction interaction,
        ItemStack before,
        int available,
        Outcome outcome,
        int expectedConsumption)
    {
        ConsumerEntry consumer = interaction.consumer();
        ItemStack after = outcome.remaining();

        if (consumer instanceof ConsumerEntry.Consume)
        {
            int left = outcome.remainingTotal();
            int expectedLeft = available - expectedConsumption;

            this.report.check(left == expectedLeft,
                () -> name + ": expected " + expectedLeft + " items left after consuming, found " + left);
        }
        else if (consumer instanceof ConsumerEntry.Damage damage)
        {
            if (!before.isDamageableItem())
            {
                this.report.fail(name + ": uses 'damage' consumer, but " + before + " cannot be damaged");
            }
            else
            {
                int expectedDamage = before.getDamageValue() + damage.damage();

                this.report.check(after.isEmpty() || after.getDamageValue() == expectedDamage,
                    () -> name + ": expected item damage " + expectedDamage + ", found " + after.getDamageValue());
            }
        }
        else if (consumer instanceof ConsumerEntry.Replace)
        {
            this.report.check(!ItemStack.matches(before, after),
                () -> name + ": 'replace' consumer did not change used item " + before);
        }
        else if (consumer instanceof ConsumerEntry.Interact && interaction.runFunctions().isEmpty())
        {
            this.report.check(ItemStack.matches(before, after),
                () -> name + ": 'interact' consumer changed used item from " + before + " to " + after);
        }
    }


    private void checkCooldown(String name,
        AbstractAnimalPenBlockEntity pen,
        AnimalInteraction interaction,
        ItemStack item)
    {
        if (interaction.cooldown() == null || pen.getInventory().isEmpty())
        {
            return;
        }

        this.report.check(PenFixture.cooldowns(pen).contains(interaction.id()),
            () -> name + ": cooldown was not applied");

        pen.getStoredAnimal().ifPresent(animal ->
        {
            Optional<AnimalInteraction> repeated = AnimalPenInteractionRegistry.matchInteraction(animal,
                PenFixture.storage(pen),
                item.copy(),
                pen);

            this.report.check(repeated.isEmpty() || repeated.get() != interaction,
                () -> name + ": can be repeated while it is on cooldown");
        });
    }


    private void checkAnimalCount(String name,
        AbstractAnimalPenBlockEntity pen,
        AnimalInteraction interaction,
        long countBefore,
        int consumed)
    {
        long expected;

        boolean feeding = interaction.runFunctions().stream().
            anyMatch(function -> function.id() == AnimalPenFunctionRegistry.FEEDING.get());
        // Duplicating (allay with amethyst shard) adds an animal for every consumed item, feeding one for every two.
        boolean duplicating = interaction.runFunctions().stream().
            anyMatch(function -> function.id() == AnimalPenFunctionRegistry.DUPLICATE.get());

        if (feeding || duplicating)
        {
            long maximum = AnimalPen.config().getMaximalAnimalCountNormalized();
            int added = duplicating ? consumed : consumed / 2;
            expected = countBefore > maximum ? countBefore : Math.min(countBefore + added, maximum);
        }
        else
        {
            expected = Math.max(0, countBefore - interaction.removedAnimals());
        }

        long actual = pen.getAnimalCount();

        this.report.check(actual == expected,
            () -> name + ": expected " + expected + " animals after interaction, found " + actual);
    }


    /**
     * Returns how many stacks of the item are supplied. Consumers that are not limited to the used stack count
     * matching items in the whole inventory, so items that stack below 16 (buckets) are supplied in several
     * stacks, up to the dispenser size. Otherwise only the used stack is supplied.
     */
    private static int supplyStacks(AnimalInteraction interaction, ItemStack template)
    {
        int stacks = 1;

        if (interaction.consumer() instanceof ConsumerEntry.Consume consume && !consume.limitToStack())
        {
            int perStack = template.getCount();
            stacks = Math.min(MAX_STACKS, (SUPPLIED_ITEMS + perStack - 1) / perStack);
        }

        return stacks;
    }


    /**
     * Calculates how many items interaction should consume. Mirrors ConsumerEntry.Consume rules for an
     * executor that has given amount of matching items.
     */
    private static int expectedConsumption(AnimalInteraction interaction, long animalCount, int available)
    {
        if (!(interaction.consumer() instanceof ConsumerEntry.Consume))
        {
            return 1;
        }

        long consumed = Math.min(interaction.normalizeMobCount(animalCount), available);

        if (interaction.even() && (consumed & 1) == 1)
        {
            consumed--;
        }

        return (int) consumed;
    }


    /**
     * @param remaining the used stack after interaction
     * @param remainingTotal count of used item type left in the whole player inventory or dispenser
     */
    private record Outcome(boolean success, ItemStack remaining, int remainingTotal)
    {
    }


    /**
     * Items supplied for consumers that use the whole inventory.
     */
    private static final int SUPPLIED_ITEMS = 16;

    /**
     * Most stacks supplied; dispenser has 9 slots.
     */
    private static final int MAX_STACKS = 9;


    /**
     * Animal counts tried until interaction conditions are met.
     */
    private static final long[] ANIMAL_COUNTS = {4, 2, 1, 8, 16};

    /**
     * Maximal animal count set for interactions no animal count matches without one. One of ANIMAL_COUNTS, so a
     * full pen is tried.
     */
    private static final long CAPPED_MAXIMUM = 8;

    private final GameTestHelper helper;

    private final ServerLevel level;

    private final PenKind kind;

    private final EntityType<?> entityType;

    private final Driver driver;

    private final CaseReport report;

    private ServerPlayer player;

    private DispenserBlockEntity dispenser;
}
