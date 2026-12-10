//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest;


import java.util.*;

import lv.id.bonne.animalpen.data.helper.SimpleTagAppender;
import lv.id.bonne.animalpen.data.provider.ModEntityTypeTagsProvider;
import lv.id.bonne.animalpen.gametest.util.PenKind;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;


/**
 * Generates one game test for every animal, container and interaction driver combination.
 * <p>
 * Tests are generated when mods initialize, before tags and interaction data are loaded. Because of that, the list
 * of animals comes from the same data provider that generates mod entity tags.
 */
public class InteractionGameTests
{
    @GameTestGenerator
    public Collection<TestFunction> generateInteractionTests()
    {
        List<TestFunction> tests = new ArrayList<>();

        collectPickableAnimals().forEach((kind, entityTypes) ->
            entityTypes.forEach(entityType ->
            {
                for (InteractionScenario.Driver driver : InteractionScenario.Driver.values())
                {
                    tests.add(new TestFunction(BATCH,
                        testName(kind, entityType, driver),
                        FabricGameTest.EMPTY_STRUCTURE,
                        TIMEOUT_TICKS,
                        0L,
                        true,
                        helper -> new InteractionScenario(helper, kind, entityType, driver).run()));
                }
            }));

        return tests;
    }


    /**
     * Collects animals that each container can store, using mod entity tag provider.
     */
    private static Map<PenKind, List<EntityType<?>>> collectPickableAnimals()
    {
        Map<PenKind, List<EntityType<?>>> result = new EnumMap<>(PenKind.class);

        ModEntityTypeTagsProvider provider = tag -> new CollectingAppender(result, tag);
        provider.addModTags();

        return result;
    }


    private static String testName(PenKind kind, EntityType<?> entityType, InteractionScenario.Driver driver)
    {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entityType);
        String entityName = "minecraft".equals(id.getNamespace()) ? id.getPath() : id.getNamespace() + "_" + id.getPath();

        return "interactions." + kind.id() + "." + entityName + "." + driver.name().toLowerCase(Locale.ROOT);
    }


    /**
     * Tag appender that stores added values into map instead of a tag file.
     */
    private record CollectingAppender(Map<PenKind, List<EntityType<?>>> target, TagKey<EntityType<?>> tag)
        implements SimpleTagAppender<EntityType<?>>
    {
        @Override
        public SimpleTagAppender<EntityType<?>> add(EntityType<?> value)
        {
            PenKind kind = PenKind.byTag(this.tag);

            if (kind != null)
            {
                this.target.computeIfAbsent(kind, key -> new ArrayList<>()).add(value);
            }

            return this;
        }
    }


    private static final String BATCH = "animal_pen_interactions";

    private static final int TIMEOUT_TICKS = 100;
}
