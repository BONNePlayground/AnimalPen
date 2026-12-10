//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest;


import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;

import lv.id.bonne.animalpen.data.listener.AnimalInteractionEntry;
import lv.id.bonne.animalpen.gametest.util.CaseReport;
import lv.id.bonne.animalpen.gametest.util.PenKind;
import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import lv.id.bonne.animalpen.registries.AnimalPenInteractionRegistry;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.EntityType;


/**
 * Checks that loaded data is consistent: files parse, tags and interactions cover each other, and every
 * referenced item, loot table and sound exists. These problems are only logged by the mod, so they are easy to miss.
 */
public class DataValidationGameTests
{
    /**
     * Every interaction file must parse. The reload listener only logs errors and skips broken files.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void interactionFilesParse(GameTestHelper helper)
    {
        CaseReport report = new CaseReport("data/interaction_files");
        ResourceManager resourceManager = helper.getLevel().getServer().getResourceManager();

        for (ResourceLocation file : resourceManager.listResources(FOLDER, path -> path.endsWith(".json")))
        {
            try (Resource resource = resourceManager.getResource(file);
                 Reader reader = new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))
            {
                JsonElement json = JsonParser.parseReader(reader);

                AnimalInteractionEntry.CODEC.parse(JsonOps.INSTANCE, json).error().
                    ifPresent(error -> report.fail(file + ": " + error.message()));
                report.passed();
            }
            catch (IOException | RuntimeException exception)
            {
                report.fail(file + ": cannot be read: " + exception);
            }
        }

        report.finish(helper);
    }


    /**
     * Every animal that can be stored must have interactions, and every animal with interactions must be storable.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void tagsAndInteractionsCoverEachOther(GameTestHelper helper)
    {
        CaseReport report = new CaseReport("data/tags_and_interactions");
        Map<EntityType<?>, List<AnimalInteraction>> allInteractions = AnimalPenInteractionRegistry.getAll();

        for (PenKind kind : PenKind.values())
        {
            int tagSize = 0;

            for (Holder<EntityType<?>> holder : Registry.ENTITY_TYPE.getTagOrEmpty(kind.pickableTag()))
            {
                tagSize++;
                EntityType<?> entityType = holder.value();
                List<AnimalInteraction> interactions = allInteractions.get(entityType);

                report.check(interactions != null && !interactions.isEmpty(),
                    () -> kind.pickableTag().location() + " contains " + Registry.ENTITY_TYPE.getKey(entityType) +
                        ", but it has no interactions");
            }

            int finalTagSize = tagSize;
            report.check(finalTagSize > 0,
                () -> "tag " + kind.pickableTag().location() + " is empty. Was data generation run?");
        }

        for (EntityType<?> entityType : allInteractions.keySet())
        {
            boolean storable = false;

            for (PenKind kind : PenKind.values())
            {
                storable |= entityType.is(kind.pickableTag());
            }

            boolean finalStorable = storable;
            report.check(finalStorable,
                () -> Registry.ENTITY_TYPE.getKey(entityType) + " has interactions, but no container can store it");
        }

        report.finish(helper);
    }


    /**
     * Every item, loot table and sound referenced by interactions must exist.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void interactionReferencesExist(GameTestHelper helper)
    {
        CaseReport report = new CaseReport("data/interaction_references");
        Set<ResourceLocation> lootTables = helper.getLevel().getServer().getLootTables().getIds();

        AnimalPenInteractionRegistry.getAll().forEach((entityType, interactions) ->
        {
            ResourceLocation entityId = Registry.ENTITY_TYPE.getKey(entityType);

            for (AnimalInteraction interaction : interactions)
            {
                String name = entityId + " '" + interaction.id() + "'";

                // Empty ingredient that has values means unknown tag. Such interaction also matches empty hand.
                report.check(interaction.ingredient().isEmpty() || interaction.ingredient().getItems().length > 0,
                    () -> name + ": ingredient resolves to no items (unknown or empty item tag?)");

                report.check(interaction.lootEntry() == null ||
                        lootTables.contains(interaction.lootEntry().lootTable()),
                    () -> name + ": loot table " + interaction.lootEntry().lootTable() + " does not exist");

                report.check(interaction.sound() == null || Registry.SOUND_EVENT.containsKey(interaction.sound()),
                    () -> name + ": sound " + interaction.sound() + " does not exist");

                report.passed();
            }
        });

        report.finish(helper);
    }


    private static final String FOLDER = "animal_interactions";
}
