//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest;


import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.registry.DynamicRegistrySetupCallback;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;


/**
 * Registers game tests that are made in code, one per case (every animal, container and driver; every sheep colour).
 * <p>
 * Since 1.21.5 game tests are registry entries: a function in {@code TEST_FUNCTION} (registered here at mod init) and
 * a test instance in the {@code TEST_INSTANCE} data pack registry. Fabric's {@code @GameTest} only creates instances
 * for annotated methods, so the instances of these tests are added while the data pack registries load, right after
 * the default test environment they use.
 */
public class GeneratedGameTests implements ModInitializer
{
    @Override
    public void onInitialize()
    {
        List<Test> tests = new ArrayList<>();
        tests.addAll(InteractionGameTests.generateInteractionTests());
        tests.addAll(SheepWoolGameTests.generateWoolTests());

        for (Test test : tests)
        {
            Registry.register(BuiltInRegistries.TEST_FUNCTION, test.id(), test.function());
        }

        DynamicRegistrySetupCallback.EVENT.register(view ->
            view.getOptional(Registries.TEST_INSTANCE).ifPresent(instances ->
                view.<TestEnvironmentDefinition>registerEntryAdded(Registries.TEST_ENVIRONMENT, (rawId, id, environment) ->
                {
                    if (DEFAULT_ENVIRONMENT.location().equals(id))
                    {
                        @SuppressWarnings("unchecked")
                        Registry<GameTestInstance> testInstances = (Registry<GameTestInstance>) (Registry<?>) instances;
                        Holder<TestEnvironmentDefinition> environmentHolder = view.
                            <TestEnvironmentDefinition>getOptional(Registries.TEST_ENVIRONMENT).
                            orElseThrow().
                            getOrThrow(DEFAULT_ENVIRONMENT);

                        for (Test test : tests)
                        {
                            Registry.register(testInstances, test.id(), new FunctionGameTestInstance(
                                ResourceKey.create(Registries.TEST_FUNCTION, test.id()),
                                new TestData<>(environmentHolder, EMPTY_STRUCTURE, test.maxTicks(), 0, true)));
                        }
                    }
                })));
    }


    /**
     * One generated test.
     *
     * @param name test name, a resource location path in the {@code animal_pen_gametest} namespace
     * @param function the test
     * @param maxTicks ticks before the test fails as timed out
     */
    public record Test(String name, Consumer<GameTestHelper> function, int maxTicks)
    {
        ResourceLocation id()
        {
            return ResourceLocation.fromNamespaceAndPath("animal_pen_gametest", this.name);
        }
    }


    private static final ResourceKey<TestEnvironmentDefinition> DEFAULT_ENVIRONMENT =
        ResourceKey.create(Registries.TEST_ENVIRONMENT, ResourceLocation.withDefaultNamespace("default"));

    /**
     * Fabric's empty test structure, the same one {@code @GameTest} uses.
     */
    private static final ResourceLocation EMPTY_STRUCTURE =
        ResourceLocation.fromNamespaceAndPath("fabric-gametest-api-v1", "empty");
}
