//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest;


import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.gametest.util.Checks;
import lv.id.bonne.animalpen.gametest.util.PenFixture;
import lv.id.bonne.animalpen.gametest.util.PenKind;
import lv.id.bonne.animalpen.gametest.util.TestPlayers;
import lv.id.bonne.animalpen.util.AnimalPenCompoundTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

import static lv.id.bonne.animalpen.gametest.util.Checks.assertTrue;


/**
 * Shears a pen of sheep of each colour: only wool of that colour may drop. All colours share one loot table
 * ({@code animal_pen:animal_interactions/shear/wool}) that picks the wool by the sheep's {@code Color} NBT, so
 * a wrong colour id or a missing entry shows up here.
 */
public class SheepWoolGameTests
{
    public static List<GeneratedGameTests.Test> generateWoolTests()
    {
        List<GeneratedGameTests.Test> tests = new ArrayList<>();

        for (DyeColor color : DyeColor.values())
        {
            tests.add(new GeneratedGameTests.Test("sheepwool." + color.getName().toLowerCase(Locale.ROOT),
                helper -> shearColor(helper, color),
                TIMEOUT_TICKS));
        }

        return tests;
    }


    private static void shearColor(GameTestHelper helper, DyeColor color)
    {
        Item expectedWool = woolOf(color);

        ItemStack storage = PenFixture.createStorage(helper.getLevel(), PenKind.PEN, EntityTypes.SHEEP, SHEEP);
        PenFixture.editStorage(storage, tag -> tag.getCompoundOrEmpty(AnimalPenCompoundTags.TAG_ANIMAL).putByte("Color", (byte) color.getId()));

        AbstractAnimalPenBlockEntity pen = PenFixture.placePen(helper, PenKind.PEN);
        PenFixture.fill(pen, storage);
        PenFixture.clearDroppedItems(helper);

        ServerPlayer player = TestPlayers.create(helper, "WoolTester");
        assertTrue(PenFixture.useOnPen(helper, player, new ItemStack(Items.SHEARS)),
            color.getName() + " sheep could not be sheared");

        assertTrue(PenFixture.animalTag(pen).getBooleanOr("Sheared", false), color.getName() + " sheep is not marked as sheared");
        assertTrue(PenFixture.cooldowns(pen).contains("shearing"), "Shearing " + color.getName() + " has no cooldown");

        List<ItemStack> wool = droppedWool(helper);
        int expectedCount = wool.stream().filter(stack -> stack.is(expectedWool)).mapToInt(ItemStack::getCount).sum();
        List<String> wrong = wool.stream().
            filter(stack -> !stack.is(expectedWool)).
            map(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()).
            distinct().
            toList();

        assertTrue(expectedCount > 0, color.getName() + " sheep dropped no " + BuiltInRegistries.ITEM.getKey(expectedWool));
        assertTrue(wrong.isEmpty(), color.getName() + " sheep dropped wrong wool: " + wrong);

        PenFixture.clearDroppedItems(helper);
        helper.succeed();
    }


    /**
     * Wool item of a dye colour, found by its vanilla id, for example {@code minecraft:light_blue_wool}.
     */
    private static Item woolOf(DyeColor color)
    {
        Identifier id = Identifier.withDefaultNamespace(color.getName() + "_wool");

        if (!BuiltInRegistries.ITEM.containsKey(id))
        {
            throw Checks.failure("No wool item " + id);
        }

        return BuiltInRegistries.ITEM.getValue(id);
    }


    /**
     * Every dropped wool stack around the pen, of any colour.
     */
    private static List<ItemStack> droppedWool(GameTestHelper helper)
    {
        AABB area = new AABB(helper.absolutePos(PenFixture.PEN_POS)).inflate(DROP_RADIUS);

        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, area).stream().
            filter(Entity::isAlive).
            map(ItemEntity::getItem).
            filter(stack -> stack.is(ItemTags.WOOL)).
            toList();
    }


    private static final int TIMEOUT_TICKS = 100;

    /**
     * Shearing loot is rolled per sheep, so several sheep make an empty drop unlikely.
     */
    private static final long SHEEP = 4;

    private static final int DROP_RADIUS = 2;
}
