//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest;


import java.nio.charset.StandardCharsets;
import java.util.UUID;

import lv.id.bonne.animalpen.gametest.util.CaseReport;
import lv.id.bonne.animalpen.gametest.util.PenFixture;
import lv.id.bonne.animalpen.gametest.util.PenKind;
import lv.id.bonne.animalpen.gametest.util.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.item.ItemStack;


/**
 * Animals that belong to a player must never go into a storage item. Goes through every animal that a storage
 * item can pick up and that can have an owner (tamed wolves, cats, parrots, horses, llamas, ...), gives it an
 * owner and right-clicks it with an empty storage item of its kind, like a player does.
 */
public class OwnedAnimalGameTests
{
    @GameTest(maxTicks = 100)
    public void ownedAnimalsAreRefused(GameTestHelper helper)
    {
        CaseReport report = new CaseReport("owned_animals");
        ServerPlayer player = TestPlayers.create(helper, "OwnedCatcher");
        int tested = 0;

        for (PenKind kind : PenKind.values())
        {
            for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE)
            {
                if (type.builtInRegistryHolder().is(kind.pickableTag()) && canHaveOwner(helper, type))
                {
                    tested++;
                    report.guarded(kind.id() + "/" + BuiltInRegistries.ENTITY_TYPE.getKey(type),
                        () -> this.tryToCatchOwned(helper, report, player, kind, type));
                }
            }
        }

        report.check(tested > 0, () -> "No pickable animal can have an owner, nothing was tested");
        report.finish(helper);
    }


    private void tryToCatchOwned(GameTestHelper helper,
        CaseReport report,
        ServerPlayer player,
        PenKind kind,
        EntityType<?> type)
    {
        Entity entity = helper.spawn(type, ANIMAL_POS);

        try
        {
            giveOwner(entity);

            PenFixture.clickEntity(player, entity, new ItemStack(kind.storageItem()));

            String name = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
            report.check(!entity.isRemoved(), () -> "Owned " + name + " was caught");
            report.check(PenFixture.storedAmount(player.getItemInHand(InteractionHand.MAIN_HAND)) == 0,
                () -> "Storage item holds an owned " + name);
            report.passed();
        }
        finally
        {
            // Vanilla lets a player ride any tamed horse, so a refused click can end on its back.
            player.stopRiding();
            entity.discard();
        }
    }


    /**
     * True if an animal of this type can belong to a player.
     */
    private static boolean canHaveOwner(GameTestHelper helper, EntityType<?> type)
    {
        Entity entity = type.create(helper.getLevel(), EntitySpawnReason.TRIGGERED);
        boolean result = entity instanceof TamableAnimal || entity instanceof AbstractHorse;

        if (entity != null)
        {
            entity.discard();
        }

        return result;
    }


    /**
     * Tames the animal for another player, the way taming does.
     */
    private static void giveOwner(Entity entity)
    {
        if (entity instanceof TamableAnimal tamable)
        {
            tamable.setTame(true, false);
            tamable.setOwnerReference(EntityReference.of(OWNER));
        }
        else if (entity instanceof AbstractHorse horse)
        {
            horse.setTamed(true);
            PenFixture.setHorseOwner(horse, OWNER);
        }
        else if (entity instanceof Mob)
        {
            throw new IllegalStateException(entity.getType() + " cannot have an owner");
        }
    }


    private static final BlockPos ANIMAL_POS = new BlockPos(4, 2, 4);

    private static final UUID OWNER =
        UUID.nameUUIDFromBytes("animal_pen_gametest:AnimalOwner".getBytes(StandardCharsets.UTF_8));
}
