//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest;


import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

import lv.id.bonne.animalpen.data.listener.AnimalInteractionEntry;
import lv.id.bonne.animalpen.gametest.util.CaseReport;
import lv.id.bonne.animalpen.gametest.util.PenKind;
import lv.id.bonne.animalpen.interaction.cooldown.CooldownEntry;
import lv.id.bonne.animalpen.interaction.ingredient.ConsumerEntry;
import lv.id.bonne.animalpen.interaction.ingredient.CustomIngredient;
import lv.id.bonne.animalpen.interaction.loot.LootEntry;
import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import lv.id.bonne.animalpen.registries.AnimalPenInteractionRegistry;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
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

        for (Map.Entry<ResourceLocation, Resource> entry :
            resourceManager.listResources(FOLDER, path -> path.getPath().endsWith(".json")).entrySet())
        {
            ResourceLocation file = entry.getKey();

            try (Reader reader = new InputStreamReader(entry.getValue().open(), StandardCharsets.UTF_8))
            {
                JsonElement json = JsonParser.parseReader(reader);

                AnimalInteractionEntry.CODEC.parse(JsonOps.INSTANCE, json).error().
                    ifPresent(error -> report.fail(file + ": " + error.message()));
                checkStrictly(report, file, json);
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
        Map<ResourceKey<EntityType<?>>, List<AnimalInteraction>> allInteractions =
            AnimalPenInteractionRegistry.getAll();

        for (PenKind kind : PenKind.values())
        {
            int tagSize = 0;

            for (Holder<EntityType<?>> holder : BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(kind.pickableTag()))
            {
                tagSize++;
                EntityType<?> entityType = holder.value();
                List<AnimalInteraction> interactions = allInteractions.get(holder.unwrapKey().orElseThrow());

                report.check(interactions != null && !interactions.isEmpty(),
                    () -> kind.pickableTag().location() + " contains " + BuiltInRegistries.ENTITY_TYPE.getKey(entityType) +
                        ", but it has no interactions");
            }

            int finalTagSize = tagSize;
            report.check(finalTagSize > 0,
                () -> "tag " + kind.pickableTag().location() + " is empty. Was data generation run?");
        }

        for (ResourceKey<EntityType<?>> entityKey : allInteractions.keySet())
        {
            EntityType<?> entityType = BuiltInRegistries.ENTITY_TYPE.getValueOrThrow(entityKey);
            boolean storable = false;

            for (PenKind kind : PenKind.values())
            {
                storable |= entityType.is(kind.pickableTag());
            }

            boolean finalStorable = storable;
            report.check(finalStorable,
                () -> BuiltInRegistries.ENTITY_TYPE.getKey(entityType) + " has interactions, but no container can store it");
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
        Collection<ResourceLocation> lootTables =
            helper.getLevel().getServer().reloadableRegistries().getKeys(Registries.LOOT_TABLE);

        AnimalPenInteractionRegistry.getAll().forEach((entityKey, interactions) ->
        {
            ResourceLocation entityId = entityKey.location();

            for (AnimalInteraction interaction : interactions)
            {
                String name = entityId + " '" + interaction.id() + "'";

                // Empty ingredient that has values means unknown tag. Such interaction also matches empty hand.
                report.check(interaction.ingredient().isEmpty() || interaction.ingredient().getItems().length > 0,
                    () -> name + ": ingredient resolves to no items (unknown or empty item tag?)");

                report.check(interaction.lootEntry() == null ||
                        lootTables.contains(interaction.lootEntry().lootTable().location()),
                    () -> name + ": loot table " + interaction.lootEntry().lootTable().location() + " does not exist");

                report.check(interaction.sound() == null || BuiltInRegistries.SOUND_EVENT.containsKey(interaction.sound()),
                    () -> name + ": sound " + interaction.sound() + " does not exist");

                report.passed();
            }
        });

        report.finish(helper);
    }


    /**
     * Checks what the codec lets through silently. An optional field with an invalid value is dropped as if it
     * were not there (a cooldown with an unknown type gives an interaction without cooldown; an unreadable
     * {@code items} gives one that needs no item), and an unknown key, such as a misspelled one, is ignored.
     */
    private static void checkStrictly(CaseReport report, ResourceLocation file, JsonElement json)
    {
        if (!json.isJsonObject())
        {
            report.fail(file + ": is not a JSON object");
        }
        else
        {
            JsonObject entry = json.getAsJsonObject();

            for (String key : entry.keySet())
            {
                report.check(ENTRY_KEYS.contains(key), () -> file + ": unknown key '" + key + "'");
            }

            JsonElement interactions = entry.get("interactions");

            if (interactions != null && interactions.isJsonArray())
            {
                JsonArray array = interactions.getAsJsonArray();

                for (int i = 0; i < array.size(); i++)
                {
                    checkInteraction(report, file + " interaction #" + i, array.get(i));
                }
            }
        }
    }


    private static void checkInteraction(CaseReport report, String name, JsonElement json)
    {
        if (!json.isJsonObject())
        {
            report.fail(name + ": is not a JSON object");
        }
        else
        {
            JsonObject interaction = json.getAsJsonObject();

            for (Map.Entry<String, JsonElement> field : interaction.entrySet())
            {
                String key = field.getKey();
                Codec<?> codec = LENIENT_FIELDS.get(key);

                report.check(INTERACTION_KEYS.contains(key) || LENIENT_FIELDS.containsKey(key),
                    () -> name + ": unknown key '" + key + "'");

                if (codec != null)
                {
                    codec.parse(JsonOps.INSTANCE, field.getValue()).error().
                        ifPresent(error -> report.fail(name + ": '" + key + "' is invalid and would be ignored: " +
                            error.message()));
                }
            }
        }
    }


    private static final String FOLDER = "animal_interactions";

    /**
     * Keys of an interaction file.
     */
    private static final Set<String> ENTRY_KEYS = Set.of("entity", "interactions", "required_mods");

    /**
     * Interaction keys whose values the codec checks strictly, so a bad value already fails parsing.
     */
    private static final Set<String> INTERACTION_KEYS = Set.of("id", "conditions", "requirements", "text_lines",
        "run_functions", "finish_functions");

    /**
     * Optional interaction keys that the codec reads leniently, with the codec of their value: a bad value is
     * dropped without an error, so each is parsed here on its own.
     */
    private static final Map<String, Codec<?>> LENIENT_FIELDS = Map.of(
        "items", CustomIngredient.CODEC,
        "even_entity_count", Codec.BOOL,
        "consumer", ConsumerEntry.CODEC,
        "loot", LootEntry.CODEC,
        "cooldown", CooldownEntry.CODEC,
        "sound", ResourceLocation.CODEC,
        "redstone_signal", Codec.INT,
        "ordering", Codec.INT);
}
