//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.debug;


import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v1.CommandRegistrationCallback;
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
 */
public class DebugWorldCommand implements ModInitializer
{
    @Override
    public void onInitialize()
    {
        CommandRegistrationCallback.EVENT.register((dispatcher, dedicated) -> register(dispatcher));
    }


    private static void register(CommandDispatcher<CommandSourceStack> dispatcher)
    {
        dispatcher.register(Commands.literal("animalpen_debug").
            requires(source -> source.hasPermission(2)).
            then(Commands.literal("build").executes(DebugWorldCommand::build)).
            then(Commands.literal("clear").executes(DebugWorldCommand::clear)));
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
