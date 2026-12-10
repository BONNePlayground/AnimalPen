//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.debug;


import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.util.ArrayList;
import java.util.List;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v1.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.server.level.ServerPlayer;


/**
 * Development-only command that builds a showcase of everything worth checking by hand.
 * Lives in the gametest source set, so it is never published. Use the {@code debugClient} run.
 * <p>
 * {@code /animalpen_debug build} builds it at world position 0, 0 and teleports the player there.
 * {@code /animalpen_debug clear} removes it again.
 * {@code /animalpen_debug run all} revokes all advancements, plays every station scenario, then every animal (with
 * catch and release), then checks that every Animal Pen advancement was earned, reporting each step in chat;
 * {@code /animalpen_debug run <station>} plays one station;
 * {@code /animalpen_debug run animals} tries every item interaction of every animal in the animal rows;
 * {@code /animalpen_debug stop} stops them.
 */
public class DebugWorldCommand implements ModInitializer
{
    @Override
    public void onInitialize()
    {
        CommandRegistrationCallback.EVENT.register((dispatcher, dedicated) -> register(dispatcher));
        ServerTickEvents.END_SERVER_TICK.register(server -> ScenarioRunner.tick());
    }


    private static void register(CommandDispatcher<CommandSourceStack> dispatcher)
    {
        LiteralArgumentBuilder<CommandSourceStack> run = Commands.literal("run").
            then(Commands.literal("all").executes(context -> run(context, null))).
            then(Commands.literal("animals").executes(context ->
            {
                ScenarioRunner.start(context.getSource(),
                    new DebugScenarios(context.getSource().getLevel()).animals());
                return 1;
            }));

        for (Station station : Station.values())
        {
            run.then(Commands.literal(station.id()).executes(context -> run(context, station)));
        }

        dispatcher.register(Commands.literal("animalpen_debug").
            requires(source -> source.hasPermission(2)).
            then(Commands.literal("build").executes(DebugWorldCommand::build)).
            then(Commands.literal("clear").executes(DebugWorldCommand::clear)).
            then(run).
            then(Commands.literal("stop").executes(context ->
            {
                ScenarioRunner.stop();
                return 1;
            })));
    }


    /**
     * Runs the scenario of one station, or everything when {@code station} is null: all stations, then every
     * animal.
     */
    private static int run(CommandContext<CommandSourceStack> context, Station station)
    {
        DebugScenarios scenarios = new DebugScenarios(context.getSource().getLevel());
        List<ScenarioRunner.Scenario> toRun = new ArrayList<>();

        if (station == null)
        {
            toRun.addAll(scenarios.all());
            toRun.addAll(scenarios.animals());
            toRun.add(scenarios.advancements());

            // Start from nothing, so the last scenario shows what this run earned. Scenarios are built first,
            // as building them creates the scenario players.
            ServerPlayer viewer = context.getSource().getEntity() instanceof ServerPlayer player ? player : null;
            AdvancementTracker.revokeAll(context.getSource().getServer(), viewer);
            context.getSource().sendSuccess(new TextComponent("All advancements revoked"), false);
        }
        else
        {
            toRun.add(scenarios.of(station));
        }

        ScenarioRunner.start(context.getSource(), toRun);

        return 1;
    }


    private static int build(CommandContext<CommandSourceStack> context)
    {
        CommandSourceStack source = context.getSource();
        DebugWorldBuilder builder = new DebugWorldBuilder(source.getLevel());

        builder.clear();
        BlockPos start = builder.build();

        if (source.getEntity() instanceof ServerPlayer player)
        {
            player.teleportTo(source.getLevel(), start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0, 20);
        }

        source.sendSuccess(new TextComponent("Animal Pen debug world built: " + builder.summary()), true);
        builder.problems().forEach(problem -> source.sendFailure(new TextComponent(problem)));

        return 1;
    }


    private static int clear(CommandContext<CommandSourceStack> context)
    {
        CommandSourceStack source = context.getSource();
        new DebugWorldBuilder(source.getLevel()).clear();
        source.sendSuccess(new TextComponent("Animal Pen debug world cleared"), true);

        return 1;
    }
}
