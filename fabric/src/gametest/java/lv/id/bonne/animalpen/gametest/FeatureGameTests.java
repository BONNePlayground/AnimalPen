//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest;


import java.util.ArrayList;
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
import lv.id.bonne.animalpen.util.AnimalPenVariantHelper;
import lv.id.bonne.animalpen.util.AnimalPenCompoundTags;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.TropicalFish;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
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
        PenFixture.editStorage(storage, tag -> tag.getCompound(AnimalPenCompoundTags.TAG_ANIMAL).
            putByte("Color", (byte) DyeColor.WHITE.getId()));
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
        Tag expectedEffects = PenFixture.stewEffects(flower);

        assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(Items.DANDELION)),
            "Brown mooshroom did not take a dandelion");
        assertTrue(PenFixture.animalTag(pen).contains(PenFixture.MOOSHROOM_STEW_EFFECTS),
            "Brown mooshroom got no stew effect from a dandelion");
        assertTrue(expectedEffects.equals(PenFixture.animalTag(pen).get(PenFixture.MOOSHROOM_STEW_EFFECTS)),
            "stew effects after a dandelion: expected " + expectedEffects + ", found " +
                PenFixture.animalTag(pen).get(PenFixture.MOOSHROOM_STEW_EFFECTS));

        player.getInventory().clearContent();
        PenFixture.clearDroppedItems(helper);

        assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(Items.BOWL)), "Brown mooshroom gave no stew");

        ItemStack stew = findItem(helper, player, Items.SUSPICIOUS_STEW);
        assertFalse(stew.isEmpty(), "Bowl on a brown mooshroom with an effect gave no suspicious stew");

        SuspiciousStewEffects effects = stew.get(DataComponents.SUSPICIOUS_STEW_EFFECTS);
        assertTrue(effects != null && !effects.effects().isEmpty(), "Suspicious stew has no effect");
        assertTrue(flower.getSuspiciousEffects().equals(effects),
            "effects of the suspicious stew: expected " + flower.getSuspiciousEffects() + ", found " + effects);
        assertFalse(PenFixture.animalTag(pen).contains(PenFixture.MOOSHROOM_STEW_EFFECTS),
            "Brown mooshroom kept its stew effect after giving suspicious stew");

        // The client reloads its cached mooshroom in place from every pen update (and the server does on a variant
        // change). Vanilla keeps an old stew effect when the loaded tag has none; MushroomStewEffectRemove clears it.
        Mob cached = pen.getStoredAnimal().orElseThrow();
        CompoundTag withEffect = PenFixture.animalTag(pen);
        withEffect.put(PenFixture.MOOSHROOM_STEW_EFFECTS, expectedEffects);
        cached.load(withEffect);
        assertTrue(cached.saveWithoutId(new CompoundTag()).contains(PenFixture.MOOSHROOM_STEW_EFFECTS),
            "Mooshroom did not load a stew effect");

        cached.load(PenFixture.animalTag(pen));
        assertFalse(cached.saveWithoutId(new CompoundTag()).contains(PenFixture.MOOSHROOM_STEW_EFFECTS),
            "Mooshroom reloaded from a tag without a stew effect kept the old effect");

        // Without an effect, the next bowl gives plain mushroom stew.
        player.getInventory().clearContent();
        PenFixture.clearDroppedItems(helper);

        assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(Items.BOWL)), "Second bowl gave nothing");
        assertFalse(findItem(helper, player, Items.MUSHROOM_STEW).isEmpty(),
            "Second bowl on the brown mooshroom gave no mushroom stew");
        assertTrue(findItem(helper, player, Items.SUSPICIOUS_STEW).isEmpty(),
            "Second bowl gave suspicious stew again, the effect was not cleared");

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

        assertFalse(PenFixture.animalTag(pen).contains(PenFixture.MOOSHROOM_STEW_EFFECTS), "Red mooshroom got a stew effect from a dandelion");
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
        PenFixture.editStorage(storage, tag -> tag.getCompound(AnimalPenCompoundTags.TAG_ANIMAL).
            putByte("Color", (byte) DyeColor.WHITE.getId()));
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
        int variant = TropicalFish.COMMON_VARIANTS.get(5).getPackedId();
        ItemStack storage = PenFixture.createStorage(helper.getLevel(), PenKind.AQUARIUM, EntityType.TROPICAL_FISH, 4);
        PenFixture.editStorage(storage, tag -> tag.getCompound(AnimalPenCompoundTags.TAG_ANIMAL).putInt("Variant", variant));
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
        handItems.add(new ItemStack(Items.DIAMOND_SWORD).save(helper.getLevel().registryAccess()));
        handItems.add(new CompoundTag());
        PenFixture.editStorage(cage,
            tag -> tag.getCompound(AnimalPenCompoundTags.TAG_ANIMAL).put("HandItems", handItems));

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


    /**
     * A stranger cannot kill animals in a pen that belongs to someone else.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void strangerCannotAttackOwnedPen(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 4);
        ServerPlayer owner = TestPlayers.create(helper, "PenOwner");
        ServerPlayer stranger = TestPlayers.create(helper, "PenStranger");
        pen.setOwner(owner.getUUID());

        stranger.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        PenFixture.attackPen(stranger, pen);

        assertEquals(4, pen.getAnimalCount(), "cows after a stranger attacked the owned pen");

        PenFixture.clearDroppedItems(helper);
        helper.succeed();
    }


    /**
     * A stranger cannot split, merge into, or take out the cage of a pen that belongs to someone else.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void strangerCannotUseCagesOnOwnedPen(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 4);
        ServerPlayer owner = TestPlayers.create(helper, "PenOwner");
        ServerPlayer stranger = TestPlayers.create(helper, "PenStranger");
        pen.setOwner(owner.getUUID());

        PenFixture.useOnPen(helper, stranger,
            PenFixture.createStorage(helper.getLevel(), PenKind.PEN, EntityType.COW, 3));
        assertEquals(4, pen.getAnimalCount(), "cows after a stranger merged a cage into the owned pen");

        PenFixture.setCrouching(stranger, true);

        try
        {
            PenFixture.useOnPen(helper, stranger, new ItemStack(AnimalPensItemRegistry.ANIMAL_CAGE.get()));
            assertEquals(4, pen.getAnimalCount(), "cows after a stranger split the owned pen");

            PenFixture.useOnPen(helper, stranger, ItemStack.EMPTY);
            assertFalse(pen.getInventory().isEmpty(), "Stranger took the cage out of the owned pen");
        }
        finally
        {
            PenFixture.setCrouching(stranger, false);
        }

        helper.succeed();
    }


    /**
     * A comparator reads the pen's redstone signal.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void comparatorReadsPenSignal(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 4);
        BlockPos pos = helper.absolutePos(PenFixture.PEN_POS);
        BlockState state = helper.getLevel().getBlockState(pos);

        assertTrue(state.hasAnalogOutputSignal(), "Pen gives no comparator signal");
        assertTrue(pen.getRedStoneSignal() > 0, "Pen with cows has no redstone signal");
        assertEquals(pen.getRedStoneSignal(), state.getAnalogOutputSignal(helper.getLevel(), pos),
            "comparator signal of a pen with cows");

        helper.succeed();
    }


    /**
     * Killing an animal in the pen drops experience when the config allows it.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void killDropsExperience(GameTestHelper helper)
    {
        Configuration config = AnimalPen.config();
        boolean previous = config.isDropExperience();
        config.setDropExperience(true);

        try
        {
            AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 4);
            ServerPlayer player = TestPlayers.create(helper, "Killer");
            AABB area = new AABB(helper.absolutePos(PenFixture.PEN_POS)).inflate(3);
            helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, area).forEach(ExperienceOrb::discard);

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            PenFixture.attackPen(player, pen);

            List<ExperienceOrb> orbs = helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, area);
            assertTrue(orbs.stream().mapToInt(ExperienceOrb::getValue).sum() > 0, "Killing a cow dropped no experience");
            orbs.forEach(ExperienceOrb::discard);
        }
        finally
        {
            config.setDropExperience(previous);
        }

        PenFixture.clearDroppedItems(helper);
        helper.succeed();
    }


    /**
     * Killing an animal counts as a mob kill and as a kill of that animal in the statistics.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void killAwardsStatistics(GameTestHelper helper)
    {
        Configuration config = AnimalPen.config();
        boolean previous = config.isIncreaseStatistics();
        config.setIncreaseStatistics(true);

        try
        {
            AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 4);
            ServerPlayer player = TestPlayers.create(helper, "StatKiller");
            Stat<?> mobKills = Stats.CUSTOM.get(Stats.MOB_KILLS);
            Stat<?> cowKills = Stats.ENTITY_KILLED.get(EntityType.COW);
            int mobKillsBefore = player.getStats().getValue(mobKills);
            int cowKillsBefore = player.getStats().getValue(cowKills);

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            PenFixture.attackPen(player, pen);

            assertEquals(mobKillsBefore + 1, player.getStats().getValue(mobKills), "mob kills statistic");
            assertEquals(cowKillsBefore + 1, player.getStats().getValue(cowKills), "cows killed statistic");
        }
        finally
        {
            config.setIncreaseStatistics(previous);
        }

        PenFixture.clearDroppedItems(helper);
        helper.succeed();
    }


    /**
     * Each kill damages the weapon by one.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void killDamagesWeapon(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 4);
        ServerPlayer player = TestPlayers.create(helper, "WeaponTester");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        PenFixture.attackPen(player, pen);

        assertEquals(3, pen.getAnimalCount(), "cows after one kill");
        assertEquals(1, player.getItemInHand(InteractionHand.MAIN_HAND).getDamageValue(), "sword damage after one kill");

        PenFixture.clearDroppedItems(helper);
        helper.succeed();
    }


    /**
     * Attack tools (swords, axes) never wear the pen block down, so holding attack cannot break it by accident.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void attackToolsDoNotBreakPen(GameTestHelper helper)
    {
        PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 4);
        ServerPlayer player = TestPlayers.create(helper, "Breaker");
        BlockPos pos = helper.absolutePos(PenFixture.PEN_POS);
        BlockState state = helper.getLevel().getBlockState(pos);

        // Axes are attack tools for pens too; a pickaxe is not, so it must still break the pen.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        assertTrue(state.getDestroyProgress(player, helper.getLevel(), pos) > 0f,
            "Pickaxe cannot break the pen block at all");

        for (Item tool : List.of(Items.IRON_SWORD, Items.IRON_AXE))
        {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tool));
            assertTrue(state.getDestroyProgress(player, helper.getLevel(), pos) == 0f,
                tool + " wears the pen block down");
        }

        helper.succeed();
    }


    /**
     * Merging a cage into a pen keeps the variants of both.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void mergingCagesKeepsVariants(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.placePen(helper, PenKind.PEN);
        ServerPlayer player = TestPlayers.create(helper, "VariantMerger");

        assertTrue(PenFixture.useOnPen(helper, player, sheepCage(helper, DyeColor.WHITE)),
            "Cage with a white sheep was not put into the pen");
        assertEquals(1, pen.getEntityVariants().size(), "variants after the first cage");

        assertTrue(PenFixture.useOnPen(helper, player, sheepCage(helper, DyeColor.RED)),
            "Cage with a red sheep did not merge into the pen");
        assertEquals(4, pen.getAnimalCount(), "sheep after merging");
        assertEquals(2, pen.getEntityVariants().size(), "variants after merging a cage with another variant");

        helper.succeed();
    }


    /**
     * A storage item never stores more variants than the config allows.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void variantLimitIsRespected(GameTestHelper helper)
    {
        Configuration config = AnimalPen.config();
        int previous = config.getMaxStoredVariants();
        config.setMaxStoredAnimalVariants(2);

        try
        {
            ItemStack storage = PenFixture.createStorage(helper.getLevel(), PenKind.PEN, EntityType.SHEEP, 3);

            assertTrue(storeSheepVariant(helper, storage, DyeColor.WHITE), "First variant was not stored");
            assertTrue(storeSheepVariant(helper, storage, DyeColor.RED), "Second variant was not stored");
            assertFalse(storeSheepVariant(helper, storage, DyeColor.BLUE), "Third variant was stored over the limit of 2");
            assertEquals(2, AnimalPenVariantHelper.getAnimalVariants(storage, helper.getLevel()).
                map(variants -> variants.getVariants().size()).orElse(0), "stored variants");
        }
        finally
        {
            config.setMaxStoredAnimalVariants(previous);
        }

        helper.succeed();
    }


    /**
     * Interactions count the used items in the "item used" statistic.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void interactionAwardsItemUsedStatistic(GameTestHelper helper)
    {
        Configuration config = AnimalPen.config();
        boolean previous = config.isIncreaseStatistics();
        config.setIncreaseStatistics(true);

        try
        {
            PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 4);
            ServerPlayer player = TestPlayers.create(helper, "StatFeeder");
            Stat<?> wheatUsed = Stats.ITEM_USED.get(Items.WHEAT);
            int before = player.getStats().getValue(wheatUsed);

            assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(Items.WHEAT, 16)), "4 cows could not be fed");
            assertEquals(before + 4, player.getStats().getValue(wheatUsed), "wheat used statistic after feeding 4 cows");
        }
        finally
        {
            config.setIncreaseStatistics(previous);
        }

        helper.succeed();
    }


    /**
     * With "block dispenser interactions" on, a powered dispenser leaves the pen alone. Its own batch, as the config
     * stays changed for some ticks and other tests of a batch run at the same time.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "animal_pen_dispenser_config")
    public void dispenserInteractionsCanBeBlocked(GameTestHelper helper)
    {
        Configuration config = AnimalPen.config();
        boolean previous = config.isBlockDispenserInteractions();
        config.setBlockDispenserInteractions(true);

        try
        {
            AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 4);
            DispenserBlockEntity dispenser = PenFixture.placeDispenser(helper);
            dispenser.setItem(0, new ItemStack(Items.WHEAT, 16));

            helper.setBlock(PenFixture.DISPENSER_POS.south(), Blocks.REDSTONE_BLOCK);

            helper.runAfterDelay(20, () ->
            {
                try
                {
                    assertEquals(4, pen.getAnimalCount(), "cows after a blocked dispenser fired at the pen");
                    PenFixture.clearDroppedItems(helper);
                    helper.succeed();
                }
                finally
                {
                    config.setBlockDispenserInteractions(previous);
                }
            });
        }
        catch (RuntimeException exception)
        {
            config.setBlockDispenserInteractions(previous);
            throw exception;
        }
    }


    /**
     * Looting adds drops to kills. A cow without looting drops at most 3 beef, so 100 kills with Looting III must
     * give more than 300 (on average they give 350; below 300 by chance is about 1 in 25 000).
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void lootingIncreasesKillDrops(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 101);
        ServerPlayer player = TestPlayers.create(helper, "Looter");
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        PenFixture.enchant(helper.getLevel(), sword, Enchantments.LOOTING, 3);
        PenFixture.clearDroppedItems(helper);

        for (int kill = 0; kill < 100; kill++)
        {
            player.setItemInHand(InteractionHand.MAIN_HAND, sword.copy());
            PenFixture.attackPen(player, pen);
        }

        assertEquals(1, pen.getAnimalCount(), "cows left after 100 kills");

        int beef = PenFixture.countDropped(helper, Items.BEEF);
        PenFixture.clearDroppedItems(helper);

        assertTrue(beef > 300, "100 kills with Looting III gave " + beef + " beef, no more than without looting");
        helper.succeed();
    }


    /**
     * Feeding counts in the "animals bred" statistic.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void feedingAwardsBredStatistic(GameTestHelper helper)
    {
        Configuration config = AnimalPen.config();
        boolean previous = config.isIncreaseStatistics();
        config.setIncreaseStatistics(true);

        try
        {
            PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 4);
            ServerPlayer player = TestPlayers.create(helper, "BredStatFeeder");
            Stat<?> bred = Stats.CUSTOM.get(Stats.ANIMALS_BRED);
            int before = player.getStats().getValue(bred);

            assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(Items.WHEAT, 16)), "4 cows could not be fed");
            assertTrue(player.getStats().getValue(bred) > before, "Feeding did not count in the animals bred statistic");
        }
        finally
        {
            config.setIncreaseStatistics(previous);
        }

        helper.succeed();
    }


    /**
     * Feeding fires the vanilla breeding trigger, so it earns "The Parrots and the Bats".
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void feedingEarnsBreedingAdvancement(GameTestHelper helper)
    {
        Configuration config = AnimalPen.config();
        boolean previous = config.isTriggerAdvancements();
        config.setTriggerAdvancements(true);

        try
        {
            PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 4);
            ServerPlayer player = TestPlayers.create(helper, "BreedAdvancer");
            AdvancementHolder advancement = advancement(helper, ResourceLocation.withDefaultNamespace("husbandry/breed_an_animal"));
            revokeAll(player, advancement);

            assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(Items.WHEAT, 16)), "4 cows could not be fed");
            assertTrue(player.getAdvancements().getOrStartProgress(advancement).isDone(),
                "Feeding did not earn minecraft:husbandry/breed_an_animal");
        }
        finally
        {
            config.setTriggerAdvancements(previous);
        }

        helper.succeed();
    }


    /**
     * Catching an animal earns its Animal Pen catch advancement.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void catchingEarnsCatchAdvancement(GameTestHelper helper)
    {
        ServerPlayer player = TestPlayers.create(helper, "CatchAdvancer");
        AdvancementHolder advancement =
            advancement(helper, AnimalPen.resourceOf("animal_pen/animal_cage/entity.minecraft.cow_catch"));
        revokeAll(player, advancement);

        Cow cow = helper.spawn(EntityType.COW, CATCH_POS);

        try
        {
            PenFixture.clickEntity(player, cow, new ItemStack(AnimalPensItemRegistry.ANIMAL_CAGE.get()));
            assertTrue(cow.isRemoved(), "Cow was not caught");
            assertTrue(player.getAdvancements().getOrStartProgress(advancement).isDone(),
                "Catching a cow did not earn " + advancement.id());
        }
        finally
        {
            cow.discard();
        }

        helper.succeed();
    }


    /**
     * Breaking an aviary drops its bird catcher with all birds inside. Aviaries have their own removal code.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void breakingAviaryDropsFilledCatcher(GameTestHelper helper)
    {
        PenFixture.penWith(helper, PenKind.AVIARY, EntityType.PARROT, 3);
        PenFixture.clearDroppedItems(helper);
        helper.setBlock(PenFixture.PEN_POS, Blocks.AIR);

        List<ItemStack> catchers = PenFixture.droppedStacks(helper, AnimalPensItemRegistry.BIRD_CATCHER.get());
        assertEquals(1, catchers.size(), "dropped bird catchers");
        assertEquals(3, PenFixture.storedAmount(catchers.get(0)), "parrots in the dropped bird catcher");

        PenFixture.clearDroppedItems(helper);
        helper.succeed();
    }


    /**
     * Crouch-splitting a pen never takes it below its protected amount.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void splitRespectsProtectedAmount(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 6);
        pen.setProtectedAmount(5);
        ServerPlayer player = TestPlayers.create(helper, "Splitter");
        PenFixture.setCrouching(player, true);

        try
        {
            PenFixture.useOnPen(helper, player, new ItemStack(AnimalPensItemRegistry.ANIMAL_CAGE.get()));

            assertEquals(5, pen.getAnimalCount(), "cows left after splitting a pen that protects 5");
            assertEquals(1, PenFixture.storedAmount(player.getItemInHand(InteractionHand.MAIN_HAND)), "cows in the cage");
        }
        finally
        {
            PenFixture.setCrouching(player, false);
        }

        helper.succeed();
    }


    /**
     * An interaction that takes an animal out (a fish bucket) is refused when only protected animals are left.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void bucketRespectsProtectedAmount(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity aquarium = PenFixture.penWith(helper, PenKind.AQUARIUM, EntityType.TROPICAL_FISH, 3);
        aquarium.setProtectedAmount(3);
        ServerPlayer player = TestPlayers.create(helper, "ProtectedFisher");

        PenFixture.useOnPen(helper, player, new ItemStack(Items.WATER_BUCKET));

        assertEquals(3, aquarium.getAnimalCount(), "fish left after bucketing from an aquarium that protects 3");
        assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.WATER_BUCKET),
            "Player got " + player.getItemInHand(InteractionHand.MAIN_HAND) + " from a fully protected aquarium");

        helper.succeed();
    }


    /**
     * Catching an animal tied to a fence drops its lead, so the lead is not lost. (An animal on the player's own lead
     * cannot be caught: vanilla unties it on the click, before the cage gets it.)
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void catchingLeashedAnimalDropsLead(GameTestHelper helper)
    {
        ServerPlayer player = TestPlayers.create(helper, "LeashCatcher");
        Cow cow = helper.spawn(EntityType.COW, CATCH_POS);
        AABB area = new AABB(helper.absolutePos(CATCH_POS)).inflate(3);
        BlockPos fence = CATCH_POS.east();

        helper.setBlock(fence, Blocks.OAK_FENCE);
        LeashFenceKnotEntity knot = LeashFenceKnotEntity.getOrCreateKnot(helper.getLevel(), helper.absolutePos(fence));

        try
        {
            cow.setLeashedTo(knot, true);
            assertTrue(cow.isLeashed(), "Cow could not be leashed");

            PenFixture.clickEntity(player, cow, new ItemStack(AnimalPensItemRegistry.ANIMAL_CAGE.get()));
            assertTrue(cow.isRemoved(), "Leashed cow was not caught");

            int leads = helper.getLevel().getEntitiesOfClass(ItemEntity.class, area,
                item -> item.getItem().is(Items.LEAD)).stream().mapToInt(item -> item.getItem().getCount()).sum();
            assertEquals(1, leads, "leads dropped after catching a leashed cow");
        }
        finally
        {
            cow.discard();
            knot.discard();
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, area).forEach(ItemEntity::discard);
        }

        helper.succeed();
    }


    /**
     * Vanilla puts armor only on tamed wolves, and those cannot be caught, but a mod or a command can put it on an
     * untamed one. Catching it drops the armor once, and the released wolf wears none, so the armor is neither lost
     * nor duplicated.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void catchingWolfDropsBodyArmor(GameTestHelper helper)
    {
        ServerPlayer player = TestPlayers.create(helper, "WolfCatcher");
        Wolf wolf = helper.spawn(EntityType.WOLF, CATCH_POS);
        AABB area = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(12);
        helper.setBlock(RELEASE_FLOOR, Blocks.STONE);

        List<Wolf> released = List.of();

        try
        {
            wolf.setBodyArmorItem(new ItemStack(Items.WOLF_ARMOR));
            wolf.setGuaranteedDrop(EquipmentSlot.BODY);
            assertTrue(!wolf.isTame() && wolf.isWearingBodyArmor(), "Wolf is tamed or wears no armor");

            PenFixture.clickEntity(player, wolf, new ItemStack(AnimalPensItemRegistry.ANIMAL_CAGE.get()));
            assertTrue(wolf.isRemoved(), "Untamed wolf with body armor was not caught");
            assertEquals(1, wolfArmorDropped(helper, area), "wolf armor dropped after catching the wolf");

            ItemStack cage = player.getMainHandItem();
            assertEquals(1L, PenFixture.storedAmount(cage), "wolves in the cage");

            PenFixture.setCrouching(player, true);
            PenFixture.useItemOnTop(helper, player, RELEASE_FLOOR);
            released = helper.getLevel().getEntitiesOfClass(Wolf.class, area);

            assertEquals(1, released.size(), "released wolves");
            assertFalse(released.get(0).isWearingBodyArmor(),
                "Released wolf wears " + released.get(0).getBodyArmorItem() + " that already dropped when caught");
            assertEquals(1, wolfArmorDropped(helper, area), "wolf armor dropped after releasing the wolf");
        }
        finally
        {
            wolf.discard();
            released.forEach(Wolf::discard);
            PenFixture.setCrouching(player, false);
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, area).forEach(ItemEntity::discard);
        }

        helper.succeed();
    }


    private static int wolfArmorDropped(GameTestHelper helper, AABB area)
    {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, area,
            item -> item.getItem().is(Items.WOLF_ARMOR)).stream().mapToInt(item -> item.getItem().getCount()).sum();
    }


    /**
     * Since 1.20.5 items carry data components. Ingredients match the item and ignore durability, so used,
     * enchanted or renamed shears still shear, and the pen damages them further.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void usedEnchantedRenamedShearsShearSheep(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.SHEEP, 2);
        ServerPlayer player = TestPlayers.create(helper, "Shearer");

        ItemStack shears = new ItemStack(Items.SHEARS);
        shears.setDamageValue(100);
        PenFixture.enchant(helper.getLevel(), shears, Enchantments.UNBREAKING, 1);
        shears.set(DataComponents.CUSTOM_NAME, Component.literal("Old Shears"));

        PenFixture.useOnPen(helper, player, shears);
        assertTrue(PenFixture.animalTag(pen).getBoolean("Sheared"),
            "Used, enchanted and renamed shears did not shear the sheep");

        ItemStack held = player.getMainHandItem();
        assertTrue(held.is(Items.SHEARS), "Shears are gone after shearing: " + held);
        assertTrue(held.getDamageValue() >= 100, "Shears lost damage after shearing: " + held.getDamageValue());
        assertTrue("Old Shears".equals(held.getHoverName().getString()),
            "Shears lost their name after shearing: " + held.getHoverName().getString());

        PenFixture.clearDroppedItems(helper);
        helper.succeed();
    }


    /**
     * Renamed food still feeds animals: the name is a data component that ingredients ignore.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void renamedFoodFeedsAnimals(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 4);
        ServerPlayer player = TestPlayers.create(helper, "Feeder");

        ItemStack wheat = new ItemStack(Items.WHEAT, 4);
        wheat.set(DataComponents.CUSTOM_NAME, Component.literal("Tasty Wheat"));

        PenFixture.useOnPen(helper, player, wheat);
        assertTrue(pen.getAnimalCount() > 4, "Renamed wheat did not feed the cows: " + pen.getAnimalCount());
        assertTrue(player.getMainHandItem().getCount() < 4, "Renamed wheat was not used up");

        helper.succeed();
    }


    /**
     * A used brush still brushes an armadillo, and the pen damages it further.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void usedBrushBrushesArmadillo(GameTestHelper helper)
    {
        PenFixture.penWith(helper, PenKind.PEN, EntityType.ARMADILLO, 2);
        ServerPlayer player = TestPlayers.create(helper, "Brusher");
        PenFixture.clearDroppedItems(helper);

        ItemStack brush = new ItemStack(Items.BRUSH);
        brush.setDamageValue(10);

        PenFixture.useOnPen(helper, player, brush);
        assertFalse(findItem(helper, player, Items.ARMADILLO_SCUTE).isEmpty(),
            "Used brush gave no armadillo scute");
        assertTrue(player.getMainHandItem().getDamageValue() > 10,
            "Brush was not damaged: " + player.getMainHandItem().getDamageValue());

        PenFixture.clearDroppedItems(helper);
        helper.succeed();
    }


    private static AdvancementHolder advancement(GameTestHelper helper, ResourceLocation id)
    {
        AdvancementHolder advancement = helper.getLevel().getServer().getAdvancements().get(id);
        assertTrue(advancement != null, "No advancement " + id);
        return advancement;
    }


    private static void revokeAll(ServerPlayer player, AdvancementHolder advancement)
    {
        List<String> done = new ArrayList<>();
        player.getAdvancements().getOrStartProgress(advancement).getCompletedCriteria().forEach(done::add);
        done.forEach(criterion -> player.getAdvancements().revoke(advancement, criterion));
    }


    /**
     * A sheep of every colour matches exactly one attack interaction, so the pen shows one attack line, not a
     * generic "exp" line next to the colour's loot line.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void sheepShowOneAttackLine(GameTestHelper helper)
    {
        AbstractAnimalPenBlockEntity pen = PenFixture.placePen(helper, PenKind.PEN);
        Sheep sheep = EntityType.SHEEP.create(helper.getLevel(), EntitySpawnReason.TRIGGERED);
        assertTrue(sheep != null, "Could not create a sheep");
        List<String> wrong = new ArrayList<>();

        try
        {
            for (DyeColor color : DyeColor.values())
            {
                ItemStack storage = PenFixture.createStorage(helper.getLevel(), PenKind.PEN, EntityType.SHEEP, 2);
                PenFixture.editStorage(storage,
                    tag -> tag.getCompound(AnimalPenCompoundTags.TAG_ANIMAL).putByte("Color", (byte) color.getId()));

                long matching = AnimalPenInteractionRegistry.getInteractions(sheep).stream().
                    filter(interaction -> interaction.id().equals("attack")).
                    filter(interaction -> interaction.matchRequirements(storage, pen)).
                    count();

                if (matching != 1)
                {
                    wrong.add(color.getName() + ": " + matching);
                }
            }
        }
        finally
        {
            sheep.discard();
        }

        assertTrue(wrong.isEmpty(), "Sheep colours without exactly one attack line: " + wrong);
        helper.succeed();
    }


    /**
     * Cage with 2 sheep of the given colour, with that sheep stored as its variant.
     */
    private static ItemStack sheepCage(GameTestHelper helper, DyeColor color)
    {
        ItemStack cage = PenFixture.createStorage(helper.getLevel(), PenKind.PEN, EntityType.SHEEP, 2);
        PenFixture.editStorage(cage, tag -> tag.getCompound(AnimalPenCompoundTags.TAG_ANIMAL).putByte("Color", (byte) color.getId()));
        assertTrue(storeSheepVariant(helper, cage, color), "Could not store a " + color.getName() + " sheep variant");
        return cage;
    }


    private static boolean storeSheepVariant(GameTestHelper helper, ItemStack storage, DyeColor color)
    {
        Sheep sheep = EntityType.SHEEP.create(helper.getLevel(), EntitySpawnReason.TRIGGERED);
        assertTrue(sheep != null, "Could not create a sheep");

        try
        {
            sheep.setColor(color);
            return AnimalPenVariantHelper.storeAnimalVariant(storage, sheep, null, error -> {});
        }
        finally
        {
            sheep.discard();
        }
    }


    private static void checkFishBucket(ItemStack bucket, int variant, String who)
    {
        assertTrue(bucket.is(Items.TROPICAL_FISH_BUCKET), who + " got " + bucket + " instead of a tropical fish bucket");
        CompoundTag bucketData = bucket.getOrDefault(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY).copyTag();
        assertTrue(bucketData.contains(TropicalFish.BUCKET_VARIANT_TAG),
            "Tropical fish bucket from " + who + " has no fish variant");
        assertEquals(variant, bucketData.getInt(TropicalFish.BUCKET_VARIANT_TAG),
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
        PenFixture.editStorage(storage, tag -> tag.getCompound(AnimalPenCompoundTags.TAG_ANIMAL).putString("Type", type));
        return storage;
    }


    private static AnimalInteraction interaction(EntityType<?> type, String id)
    {
        Optional<AnimalInteraction> found = Optional.ofNullable(PenFixture.interactions(type)).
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
