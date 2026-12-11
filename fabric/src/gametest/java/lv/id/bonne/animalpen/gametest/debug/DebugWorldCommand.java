//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.debug;


import java.util.Set;


import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.util.ArrayList;
import java.util.List;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;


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
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
        ServerTickEvents.END_SERVER_TICK.register(server ->
        {
            if (server.getTickCount() % SAFETY_INTERVAL == 0)
            {
                keepPlayersSafe(server);
            }

            tickAutorun();
            ScenarioRunner.tick();
        });

        String autorun = System.getProperty(AUTORUN_PROPERTY, "").trim();

        if (!autorun.isEmpty())
        {
            // The first player who joins gets the world built and the run started, once per server start.
            ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
            {
                if (!autorunDone && autorunPlayer == null)
                {
                    autorunPlayer = handler.getPlayer();
                    autorunWait = AUTORUN_DELAY;
                }
            });
        }
    }


    /**
     * Players in a debug world cannot be hurt and do not get hungry: the invulnerable ability blocks damage (except
     * the void) and food exhaustion. Checked every second, so it comes back after respawning or a game mode change,
     * which reset abilities. Scenario players are not in the player list, so they stay normal survival players.
     */
    private static void keepPlayersSafe(MinecraftServer server)
    {
        for (ServerPlayer player : server.getPlayerList().getPlayers())
        {
            if (!player.getAbilities().invulnerable)
            {
                player.getAbilities().invulnerable = true;
                player.onUpdateAbilities();
            }

            if (player.getFoodData().needsFood())
            {
                player.getFoodData().eat(20, 1.0F);
            }
        }
    }


    /**
     * Counts down after the join, so the client has loaded the world, then builds the debug world and starts what
     * the {@value #AUTORUN_PROPERTY} property names: {@code all}, {@code animals}, a station id, or {@code build}
     * to only build.
     */
    private static void tickAutorun()
    {
        if (autorunPlayer != null && !autorunDone)
        {
            if (autorunPlayer.isRemoved() || autorunPlayer.hasDisconnected())
            {
                // Left before it started: wait for the next player.
                autorunPlayer = null;
            }
            else if (--autorunWait <= 0)
            {
                autorunDone = true;
                startAutorun(autorunPlayer.createCommandSourceStack().withPermission(LevelBasedPermissionSet.OWNER),
                    System.getProperty(AUTORUN_PROPERTY).trim());
                autorunPlayer = null;
            }
        }
    }


    private static void startAutorun(CommandSourceStack source, String what)
    {
        source.sendSuccess(() -> Component.literal("Animal Pen autorun: build, then run " + what), false);
        build(source);

        if (what.equals("all"))
        {
            run(source, null);
        }
        else if (what.equals("animals"))
        {
            ScenarioRunner.start(source, new DebugScenarios(source.getLevel()).animals());
        }
        else if (!what.equals("build"))
        {
            Station station = null;

            for (Station candidate : Station.values())
            {
                if (candidate.id().equals(what))
                {
                    station = candidate;
                }
            }

            if (station == null)
            {
                source.sendFailure(Component.literal("Unknown autorun '" + what +
                    "': use all, animals, build or a station id"));
            }
            else
            {
                run(source, station);
            }
        }
    }


    private static void register(CommandDispatcher<CommandSourceStack> dispatcher)
    {
        LiteralArgumentBuilder<CommandSourceStack> run = Commands.literal("run").
            then(Commands.literal("all").executes(context -> run(context.getSource(), null))).
            then(Commands.literal("animals").executes(context ->
            {
                ScenarioRunner.start(context.getSource(),
                    new DebugScenarios(context.getSource().getLevel()).animals());
                return 1;
            }));

        for (Station station : Station.values())
        {
            run.then(Commands.literal(station.id()).executes(context -> run(context.getSource(), station)));
        }

        dispatcher.register(Commands.literal("animalpen_debug").
            requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER))).
            then(Commands.literal("build").executes(context -> build(context.getSource()))).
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
    private static int run(CommandSourceStack source, Station station)
    {
        DebugScenarios scenarios = new DebugScenarios(source.getLevel());
        List<ScenarioRunner.Scenario> toRun = new ArrayList<>();

        if (station == null)
        {
            toRun.addAll(scenarios.all());
            toRun.addAll(scenarios.animals());
            toRun.add(scenarios.advancements());

            // Start from nothing, so the last scenario shows what this run earned. Scenarios are built first,
            // as building them creates the scenario players.
            ServerPlayer viewer = source.getEntity() instanceof ServerPlayer player ? player : null;
            AdvancementTracker.revokeAll(source.getServer(), viewer);
            source.sendSuccess(() -> Component.literal("All advancements revoked"), false);
        }
        else
        {
            toRun.add(scenarios.of(station));
        }

        ScenarioRunner.start(source, toRun);

        return 1;
    }


    private static int build(CommandSourceStack source)
    {
        DebugWorldBuilder builder = new DebugWorldBuilder(source.getLevel());

        builder.clear();
        BlockPos start = builder.build();

        if (source.getEntity() instanceof ServerPlayer player)
        {
            player.teleportTo(source.getLevel(), start.getX() + 0.5, start.getY(), start.getZ() + 0.5, Set.of(), 0, 20, true);
        }

        source.sendSuccess(() -> Component.literal("Animal Pen debug world built: " + builder.summary()), true);
        builder.problems().forEach(problem -> source.sendFailure(Component.literal(problem)));

        return 1;
    }


    private static int clear(CommandContext<CommandSourceStack> context)
    {
        CommandSourceStack source = context.getSource();
        new DebugWorldBuilder(source.getLevel()).clear();
        source.sendSuccess(() -> Component.literal("Animal Pen debug world cleared"), true);

        return 1;
    }


    /**
     * System property that turns autorun on, e.g. {@code -Danimalpen.debug.autorun=all}.
     */
    private static final String AUTORUN_PROPERTY = "animalpen.debug.autorun";

    /**
     * Ticks between the join and the start: 5 seconds for the client to load the world.
     */
    private static final int AUTORUN_DELAY = 100;

    /**
     * Ticks between checks that players are still protected.
     */
    private static final int SAFETY_INTERVAL = 20;

    private static ServerPlayer autorunPlayer;

    private static int autorunWait;

    private static boolean autorunDone;
}
