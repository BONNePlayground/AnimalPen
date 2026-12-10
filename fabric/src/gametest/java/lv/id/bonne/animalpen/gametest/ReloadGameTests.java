//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest;


import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.config.Configuration;
import lv.id.bonne.animalpen.gametest.util.PenFixture;
import lv.id.bonne.animalpen.gametest.util.PenKind;
import lv.id.bonne.animalpen.gametest.util.TestPlayers;
import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import lv.id.bonne.animalpen.registries.AnimalPenInteractionRegistry;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static lv.id.bonne.animalpen.gametest.util.Checks.assertEquals;
import static lv.id.bonne.animalpen.gametest.util.Checks.assertTrue;


/**
 * Reloading data packs ({@code /reload}) and the config ({@code /animal_pen reload}). Each test has its own batch,
 * so no other test runs while data is being replaced.
 * <p>
 * Not covered: sending the reloaded interactions to players (PlayerListReloadMixin), as test players are not in
 * the player list. {@code /animal_pen reset} is not run, as it overwrites the config file.
 */
public class ReloadGameTests
{
    /**
     * After a data pack reload every animal still has the same interactions, and a pen still works.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "animal_pen_reload_datapacks", timeoutTicks = 200)
    public void datapackReloadKeepsInteractions(GameTestHelper helper)
    {
        MinecraftServer server = helper.getLevel().getServer();
        int amountBefore = AnimalPenInteractionRegistry.getAmount();
        int cowBefore = size(PenFixture.interactions(EntityType.COW));
        int beeBefore = size(PenFixture.interactions(EntityType.BEE));

        assertTrue(cowBefore > 0, "Cows have no interactions before reload");

        CompletableFuture<Void> reload = server.reloadResources(server.getPackRepository().getSelectedIds());

        // Feeding happens only once, as feeding again would hit the cooldown. Its outcome is kept, so the checks
        // below see the same result on every tick: succeedWhen retries a failed check each tick, and a check that
        // ran only once would pass silently on the retry.
        boolean[] fed = new boolean[1];
        long[] cowsAfterFeeding = {-1};

        helper.succeedWhen(() ->
        {
            assertTrue(reload.isDone(), "Reload has not finished yet");
            assertTrue(!reload.isCompletedExceptionally(), "Reload failed");
            assertEquals(amountBefore, AnimalPenInteractionRegistry.getAmount(), "animals with interactions after reload");
            assertEquals(cowBefore, size(PenFixture.interactions(EntityType.COW)),
                "cow interactions after reload");
            assertEquals(beeBefore, size(PenFixture.interactions(EntityType.BEE)),
                "bee interactions after reload");

            if (cowsAfterFeeding[0] < 0)
            {
                AbstractAnimalPenBlockEntity pen = PenFixture.penWith(helper, PenKind.PEN, EntityType.COW, 4);
                ServerPlayer player = TestPlayers.create(helper, "Reloader");

                fed[0] = PenFixture.useOnPen(helper, player, new ItemStack(Items.WHEAT, 16));
                cowsAfterFeeding[0] = pen.getAnimalCount();
            }

            assertTrue(fed[0], "Cows could not be fed after reload");
            assertTrue(cowsAfterFeeding[0] > 4, "Feeding after reload did not add cows");
        });
    }


    /**
     * {@code /animal_pen reload} reads the config file again: a value changed only in memory goes back to the
     * file's value.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "animal_pen_reload_config")
    public void configReloadCommandReadsFile(GameTestHelper helper)
    {
        MinecraftServer server = helper.getLevel().getServer();
        Configuration before = AnimalPen.config();
        long fileValue = before.getMaximalAnimalCount();
        long changed = fileValue + 12345;

        before.setMaximalAnimalCount(changed);

        try
        {
            // performPrefixedCommand returns nothing since 1.20.3, so run it through the dispatcher for the result.
            int result = server.getCommands().getDispatcher().
                execute("animal_pen reload", server.createCommandSourceStack());

            assertEquals(1, result, "/animal_pen reload result (is the config file there and valid?)");
            assertEquals(fileValue, AnimalPen.config().getMaximalAnimalCount(),
                "maximal animal count after reload, changed only in memory to " + changed);
        }
        catch (CommandSyntaxException exception)
        {
            throw new GameTestAssertException("/animal_pen reload could not be run: " + exception.getMessage());
        }
        finally
        {
            // Restore, in case the reload failed and kept the changed configuration.
            before.setMaximalAnimalCount(fileValue);
        }

        helper.succeed();
    }


    private static int size(List<AnimalInteraction> interactions)
    {
        return interactions == null ? 0 : interactions.size();
    }
}
