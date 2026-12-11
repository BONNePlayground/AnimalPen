//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest;


import java.util.UUID;

import lv.id.bonne.animalpen.blocks.AnimalPenBlock;
import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.gametest.util.PenFixture;
import lv.id.bonne.animalpen.gametest.util.PenKind;
import lv.id.bonne.animalpen.gametest.util.ServerPacketContext;
import lv.id.bonne.animalpen.gametest.util.TestPlayers;
import lv.id.bonne.animalpen.network.packets.ChangeDecorationData;
import lv.id.bonne.animalpen.network.packets.RemoveDisplayAnimalData;
import lv.id.bonne.animalpen.network.packets.UpdateConfigurationData;
import lv.id.bonne.animalpen.network.packets.UpdateDisplayAnimalData;
import lv.id.bonne.animalpen.util.AnimalPenVariantHelper;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

import static lv.id.bonne.animalpen.gametest.util.Checks.assertEquals;
import static lv.id.bonne.animalpen.gametest.util.Checks.assertFalse;
import static lv.id.bonne.animalpen.gametest.util.Checks.assertTrue;


/**
 * Server side of the packets clients send from the pen screens. Each packet must be refused when the sender does
 * not own a locked pen, is too far away, or sends an index that does not exist, and accepted otherwise. A client
 * can send any packet, so these checks are the only thing keeping other players' pens safe.
 */
public class PacketGameTests
{
    /**
     * Changing the displayed variant (variant screen).
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void variantChangeNeedsOwnerAndReach(GameTestHelper helper)
    {
        Setup setup = new Setup(helper);
        AbstractAnimalPenBlockEntity pen = setup.pen;
        CompoundTag before = PenFixture.animalTag(pen).copy();
        int target = setup.variantDifferentFrom(before);

        sendVariantChange(setup.stranger, setup.pos, target);
        assertTrue(PenFixture.animalTag(pen).equals(before), "Stranger changed the variant of a locked pen");

        sendVariantChange(setup.farOwner, setup.pos, target);
        assertTrue(PenFixture.animalTag(pen).equals(before), "Owner changed the variant from too far away");

        sendVariantChange(setup.owner, setup.pos, -1);
        sendVariantChange(setup.owner, setup.pos, 99);
        assertTrue(PenFixture.animalTag(pen).equals(before), "Variant index out of range changed the variant");

        sendVariantChange(setup.owner, setup.pos, target);
        assertTrue(PenFixture.animalTag(pen).equals(pen.getEntityVariants().getCompound(target)),
            "Owner could not change the variant");

        helper.succeed();
    }


    /**
     * Removing a stored variant (variant screen).
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void variantRemovalNeedsOwnerAndReach(GameTestHelper helper)
    {
        Setup setup = new Setup(helper);
        AbstractAnimalPenBlockEntity pen = setup.pen;
        int size = pen.getEntityVariants().size();

        sendVariantRemoval(setup.stranger, setup.pos, 0);
        assertEquals(size, pen.getEntityVariants().size(), "variants after a stranger removed one");

        sendVariantRemoval(setup.farOwner, setup.pos, 0);
        assertEquals(size, pen.getEntityVariants().size(), "variants after the owner removed one from too far");

        sendVariantRemoval(setup.owner, setup.pos, -1);
        sendVariantRemoval(setup.owner, setup.pos, 99);
        assertEquals(size, pen.getEntityVariants().size(), "variants after removing out of range indexes");

        sendVariantRemoval(setup.owner, setup.pos, 0);
        assertEquals(size - 1, pen.getEntityVariants().size(), "variants after the owner removed one");

        helper.succeed();
    }


    /**
     * Changing the pen decoration (variant screen).
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void decorationChangeNeedsOwnerAndReach(GameTestHelper helper)
    {
        Setup setup = new Setup(helper);
        AnimalPenBlock.Decoration before = decoration(helper);

        sendDecoration(setup.stranger, setup.pos, 1);
        assertTrue(decoration(helper) == before, "Stranger changed the decoration of a locked pen");

        sendDecoration(setup.farOwner, setup.pos, 1);
        assertTrue(decoration(helper) == before, "Owner changed the decoration from too far away");

        sendDecoration(setup.owner, setup.pos, -1);
        sendDecoration(setup.owner, setup.pos, 99);
        assertTrue(decoration(helper) == before, "Decoration index out of range changed the decoration");

        sendDecoration(setup.owner, setup.pos, 1);
        assertTrue(decoration(helper) == AnimalPenBlock.Decoration.values()[1],
            "Owner could not change the decoration, it is " + decoration(helper));

        helper.succeed();
    }


    /**
     * Pen settings (display size, protected amount, lock).
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void configurationNeedsOwnerAndReach(GameTestHelper helper)
    {
        Setup setup = new Setup(helper);
        AbstractAnimalPenBlockEntity pen = setup.pen;
        long displaySize = pen.getAnimalDisplaySize();
        long protectedAmount = pen.getProtectedAmount();
        long newDisplaySize = displaySize == 3 ? 2 : 3;
        long newProtected = protectedAmount == 1 ? 2 : 1;

        sendConfiguration(setup.stranger, setup.pos, newDisplaySize, newProtected, true);
        assertEquals(displaySize, pen.getAnimalDisplaySize(), "display size after a stranger changed it");
        assertEquals(protectedAmount, pen.getProtectedAmount(), "protected amount after a stranger changed it");
        assertTrue(setup.ownedBy(setup.owner), "Stranger took over a locked pen");

        sendConfiguration(setup.farOwner, setup.pos, newDisplaySize, newProtected, true);
        assertEquals(displaySize, pen.getAnimalDisplaySize(), "display size after the owner changed it from far");

        sendConfiguration(setup.owner, setup.pos, newDisplaySize, newProtected, true);
        assertEquals(newDisplaySize, pen.getAnimalDisplaySize(), "display size after the owner changed it");
        assertEquals(newProtected, pen.getProtectedAmount(), "protected amount after the owner changed it");
        assertTrue(setup.ownedBy(setup.owner), "Pen is not locked to its owner any more");

        sendConfiguration(setup.owner, setup.pos, newDisplaySize, newProtected, false);
        assertFalse(pen.getOwner().isPresent(), "Owner could not unlock the pen");

        // An unlocked pen can be locked by anyone who reaches it, and only to themselves.
        sendConfiguration(setup.stranger, setup.pos, newDisplaySize, newProtected, true);
        assertTrue(setup.ownedBy(setup.stranger), "Pen was not locked to the player who locked it");

        helper.succeed();
    }


    private static void sendVariantChange(ServerPlayer sender, BlockPos pos, int index)
    {
        UpdateDisplayAnimalData.handle(new UpdateDisplayAnimalData(pos, index), new ServerPacketContext(sender));
    }


    private static void sendVariantRemoval(ServerPlayer sender, BlockPos pos, int index)
    {
        RemoveDisplayAnimalData.handle(new RemoveDisplayAnimalData(pos, index), new ServerPacketContext(sender));
    }


    private static void sendDecoration(ServerPlayer sender, BlockPos pos, int index)
    {
        ChangeDecorationData.handle(new ChangeDecorationData(pos, index), new ServerPacketContext(sender));
    }


    private static void sendConfiguration(ServerPlayer sender,
        BlockPos pos,
        long displaySize,
        long protectedAmount,
        boolean protect)
    {
        UpdateConfigurationData.handle(new UpdateConfigurationData(pos, displaySize, protectedAmount, protect),
            new ServerPacketContext(sender));
    }


    private static AnimalPenBlock.Decoration decoration(GameTestHelper helper)
    {
        return helper.getBlockState(PenFixture.PEN_POS).getValue(AnimalPenBlock.DECORATION);
    }


    /**
     * A pen of sheep with several stored variants, locked to its owner. The owner and a stranger stand next to
     * it; a second player with the owner's name and id stands too far away.
     */
    private static final class Setup
    {
        private Setup(GameTestHelper helper)
        {
            this.pos = helper.absolutePos(PenFixture.PEN_POS);
            this.pen = PenFixture.placePen(helper, PenKind.PEN);

            ItemStack storage = PenFixture.createStorage(helper.getLevel(), PenKind.PEN, EntityType.SHEEP, 4);

            for (DyeColor color : new DyeColor[] {DyeColor.WHITE, DyeColor.RED, DyeColor.BLUE})
            {
                Sheep sheep = EntityType.SHEEP.create(helper.getLevel(), EntitySpawnReason.TRIGGERED);
                assertTrue(sheep != null, "Could not create a sheep");
                sheep.setColor(color);
                AnimalPenVariantHelper.storeAnimalVariant(storage, sheep, null, error -> {});
                sheep.discard();
            }

            PenFixture.fill(this.pen, storage);
            assertTrue(this.pen.getEntityVariants().size() >= 2,
                "Pen has " + this.pen.getEntityVariants().size() + " variants, need at least 2");

            this.owner = TestPlayers.create(helper, "PenOwner");
            this.stranger = TestPlayers.create(helper, "PenStranger");
            // Same name, so the same id: the owner, standing 20 blocks away.
            this.farOwner = TestPlayers.create(helper.getLevel(), this.pos.east(20), "PenOwner");

            this.pen.setOwner(this.owner.getUUID());
        }


        private int variantDifferentFrom(CompoundTag animal)
        {
            int result = -1;

            for (int i = 0; i < this.pen.getEntityVariants().size() && result < 0; i++)
            {
                if (!this.pen.getEntityVariants().getCompound(i).equals(animal))
                {
                    result = i;
                }
            }

            assertTrue(result >= 0, "All stored variants are the same as the displayed animal");
            return result;
        }


        private boolean ownedBy(ServerPlayer player)
        {
            UUID id = player.getUUID();
            return this.pen.getOwner().map(id::equals).orElse(false);
        }


        private final BlockPos pos;

        private final AbstractAnimalPenBlockEntity pen;

        private final ServerPlayer owner;

        private final ServerPlayer stranger;

        private final ServerPlayer farOwner;
    }
}
