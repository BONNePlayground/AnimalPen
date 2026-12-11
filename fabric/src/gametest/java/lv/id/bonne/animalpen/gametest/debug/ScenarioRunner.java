//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.debug;


import java.util.Set;


import java.util.ArrayList;
import java.util.List;

import lv.id.bonne.animalpen.AnimalPen;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;


/**
 * Plays scenarios step by step on server ticks, so a player can watch them. Each step reports to the player
 * who started the run.
 */
public final class ScenarioRunner
{
    private ScenarioRunner()
    {
    }


    public enum StepKind
    {
        /**
         * When it fails, the rest of the scenario is skipped (except cleanup), as its state is unknown.
         */
        CHECK,
        /**
         * When it fails, the scenario goes on with the next step.
         */
        INDEPENDENT,
        /**
         * Something only a player can check, such as an animation.
         */
        LOOK,
        /**
         * Always runs, even after a failed check. Restores what the scenario changed.
         */
        CLEANUP
    }


    /**
     * One step: waits {@code delay} ticks after the previous step, then runs. Throwing fails the step, and
     * throwing {@link Skip} skips it.
     */
    public record Step(int delay, String name, Runnable action, StepKind kind)
    {
    }


    /**
     * Scenario of one station or animal. Before the first step the watching player is moved to {@code viewPos}.
     */
    public record Scenario(String name, BlockPos viewPos, List<Step> steps)
    {
    }


    /**
     * Thrown by a step that cannot be checked in the current setup.
     */
    public static class Skip extends RuntimeException
    {
        public Skip(String reason)
        {
            super(reason);
        }
    }


    /**
     * Starts given scenarios, replacing any running ones.
     */
    public static void start(CommandSourceStack source, List<Scenario> scenarios)
    {
        ScenarioRunner.source = source;
        ScenarioRunner.scenarios = new ArrayList<>(scenarios);
        ScenarioRunner.scenarioIndex = 0;
        ScenarioRunner.stepIndex = 0;
        ScenarioRunner.waitTicks = 0;
        ScenarioRunner.skipping = false;
        ScenarioRunner.passed = 0;
        ScenarioRunner.failed = 0;
        ScenarioRunner.skipped = 0;
        ScenarioRunner.toLook = 0;
        ScenarioRunner.running = true;
    }


    public static void stop()
    {
        if (running)
        {
            running = false;
            report(ChatFormatting.YELLOW, "Scenario run stopped");
        }
    }


    /**
     * Called at the end of every server tick.
     */
    public static void tick()
    {
        if (running)
        {
            if (waitTicks > 0)
            {
                waitTicks--;
            }
            else
            {
                runNextStep();
            }
        }
    }


    private static void runNextStep()
    {
        if (scenarioIndex >= scenarios.size())
        {
            running = false;
            report(failed == 0 ? ChatFormatting.GREEN : ChatFormatting.RED,
                "Scenarios done: " + passed + " passed, " + failed + " failed, " + skipped + " skipped, " +
                    toLook + " to look at");
        }
        else
        {
            Scenario scenario = scenarios.get(scenarioIndex);

            if (stepIndex == 0)
            {
                report(ChatFormatting.AQUA, "== " + scenario.name() + " ==");
                moveViewer(scenario.viewPos());
            }

            // After a failed check, pass over every step that is not cleanup without waiting.
            while (skipping &&
                stepIndex < scenario.steps().size() &&
                scenario.steps().get(stepIndex).kind() != StepKind.CLEANUP)
            {
                stepIndex++;
            }

            if (stepIndex >= scenario.steps().size())
            {
                nextScenario();
            }
            else
            {
                Step step = scenario.steps().get(stepIndex++);
                runStep(scenario, step);

                if (stepIndex < scenario.steps().size())
                {
                    waitTicks = scenario.steps().get(stepIndex).delay();
                }
            }
        }
    }


    private static void runStep(Scenario scenario, Step step)
    {
        try
        {
            step.action().run();

            if (step.kind() == StepKind.LOOK)
            {
                toLook++;
                report(ChatFormatting.LIGHT_PURPLE, "  ◉ look: " + step.name());
            }
            else
            {
                passed++;
                report(ChatFormatting.GREEN, "  ✔ " + step.name());
            }
        }
        catch (Skip skip)
        {
            skipped++;
            report(ChatFormatting.GRAY, "  – " + step.name() + ": " + skip.getMessage());
        }
        catch (RuntimeException exception)
        {
            failed++;
            AnimalPen.LOGGER.error("Debug scenario {} step '{}' failed", scenario.name(), step.name(), exception);
            report(ChatFormatting.RED, "  ✘ " + step.name() + ": " + exception.getMessage());

            if (step.kind() == StepKind.CHECK)
            {
                // Rest of this scenario depends on this step.
                skipping = true;
            }
        }

        // What the scenario players earned shows up for the viewer right away.
        if (source.getEntity() instanceof ServerPlayer viewer)
        {
            AdvancementTracker.mirrorTo(source.getServer(), viewer);
        }
    }


    private static void nextScenario()
    {
        scenarioIndex++;
        stepIndex = 0;
        skipping = false;
        waitTicks = SCENARIO_GAP;
    }


    private static void moveViewer(BlockPos viewPos)
    {
        if (source.getEntity() instanceof ServerPlayer player)
        {
            // Yaw 180 looks north, at the station.
            player.teleportTo(source.getLevel(), viewPos.getX() + 0.5, viewPos.getY(), viewPos.getZ() + 0.5, Set.of(), 180, 20, true);
        }
    }


    private static void report(ChatFormatting color, String message)
    {
        source.sendSuccess(() -> Component.literal(message).withStyle(color), false);
    }


    /**
     * Ticks between scenarios, so the player sees where the next one starts.
     */
    private static final int SCENARIO_GAP = 40;

    private static CommandSourceStack source;

    private static List<Scenario> scenarios = new ArrayList<>();

    private static int scenarioIndex;

    private static int stepIndex;

    private static int waitTicks;

    private static boolean skipping;

    private static int passed;

    private static int failed;

    private static int skipped;

    private static int toLook;

    private static boolean running;
}
