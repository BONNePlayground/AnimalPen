//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.debug;


import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import lv.id.bonne.animalpen.AnimalPen;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.PlayerAdvancements;


/**
 * Advancements during a scenario run. The scenario players all share one name, so they share one
 * {@link PlayerAdvancements}: everything they earn adds up. After each step, what they earned is also given to the
 * player who started the run, so toasts show up and the advancement screen fills while the run goes.
 */
public final class AdvancementTracker
{
    private AdvancementTracker()
    {
    }


    /**
     * Remembers a scenario player; any of them gives the shared advancements.
     */
    static void remember(ServerPlayer player)
    {
        tester = player;
    }


    /**
     * Revokes every advancement of the scenario players and of the viewer (like
     * {@code /advancement revoke @s everything}).
     */
    static void revokeAll(MinecraftServer server, ServerPlayer viewer)
    {
        if (tester != null)
        {
            revokeAll(server, tester.getAdvancements());
        }

        if (viewer != null)
        {
            revokeAll(server, viewer.getAdvancements());
        }
    }


    /**
     * Gives the viewer every criterion the scenario players completed and the viewer has not.
     */
    static void mirrorTo(MinecraftServer server, ServerPlayer viewer)
    {
        if (tester != null && viewer != null && tester != viewer)
        {
            PlayerAdvancements from = tester.getAdvancements();
            PlayerAdvancements to = viewer.getAdvancements();

            for (AdvancementHolder advancement : server.getAdvancements().getAllAdvancements())
            {
                AdvancementProgress fromProgress = from.getOrStartProgress(advancement);

                if (fromProgress.hasProgress())
                {
                    AdvancementProgress toProgress = to.getOrStartProgress(advancement);

                    for (String criterion : copy(fromProgress.getCompletedCriteria()))
                    {
                        if (!toProgress.getCriterion(criterion).isDone())
                        {
                            to.award(advancement, criterion);
                        }
                    }
                }
            }
        }
    }


    /**
     * Advancements the run should earn: all of Animal Pen except recipe unlocks and the guide book grant, and the
     * vanilla wax on and wax off ones that the mod extends with copper aviaries. Sorted by id.
     */
    static List<AdvancementHolder> expected(MinecraftServer server)
    {
        List<AdvancementHolder> result = new ArrayList<>();

        for (AdvancementHolder advancement : server.getAdvancements().getAllAdvancements())
        {
            ResourceLocation id = advancement.id();
            boolean modded = id.getNamespace().equals(AnimalPen.MOD_ID) &&
                !id.getPath().startsWith("recipes/") &&
                !id.getPath().equals("grant_book_on_first_join");

            if (modded || id.equals(WAX_ON) || id.equals(WAX_OFF))
            {
                result.add(advancement);
            }
        }

        result.sort(Comparator.comparing(advancement -> advancement.id().toString()));

        return result;
    }


    /**
     * Criteria of the advancement that the scenario players have not completed; empty when it is done.
     */
    static List<String> missingCriteria(AdvancementHolder advancement)
    {
        List<String> missing = new ArrayList<>();

        if (tester == null)
        {
            missing.add("(no scenario player)");
        }
        else
        {
            AdvancementProgress progress = tester.getAdvancements().getOrStartProgress(advancement);

            if (!progress.isDone())
            {
                missing.addAll(copy(progress.getRemainingCriteria()));
            }
        }

        return missing;
    }


    private static void revokeAll(MinecraftServer server, PlayerAdvancements advancements)
    {
        for (AdvancementHolder advancement : server.getAdvancements().getAllAdvancements())
        {
            AdvancementProgress progress = advancements.getOrStartProgress(advancement);

            if (progress.hasProgress())
            {
                for (String criterion : copy(progress.getCompletedCriteria()))
                {
                    advancements.revoke(advancement, criterion);
                }
            }
        }
    }


    private static List<String> copy(Iterable<String> criteria)
    {
        List<String> list = new ArrayList<>();
        criteria.forEach(list::add);
        return list;
    }


    static final ResourceLocation WAX_ON = ResourceLocation.withDefaultNamespace("husbandry/wax_on");

    static final ResourceLocation WAX_OFF = ResourceLocation.withDefaultNamespace("husbandry/wax_off");

    private static ServerPlayer tester;
}
