//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.client;


import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.Window;

import lv.id.bonne.animalpen.blocks.AnimalPenBlock;
import lv.id.bonne.animalpen.blocks.AnimalPenBlock.Decoration;
import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.client.screens.VariantScreenSelection;
import lv.id.bonne.animalpen.client.screens.VariantsConfigScreen;
import lv.id.bonne.animalpen.client.screens.widget.DecorationButton;
import lv.id.bonne.animalpen.client.screens.widget.EntityButton;
import lv.id.bonne.animalpen.gametest.util.PenFixture;
import lv.id.bonne.animalpen.gametest.util.PenKind;
import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import lv.id.bonne.animalpen.items.component.StoredMob;
import lv.id.bonne.animalpen.items.component.StoredMobData;
import lv.id.bonne.animalpen.registries.AnimalPenDataComponentRegistry;
import lv.id.bonne.animalpen.registries.AnimalPenInteractionRegistry;
import lv.id.bonne.animalpen.util.AnimalPenCompoundTags;
import lv.id.bonne.animalpen.util.AnimalPenVariantHelper;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import static lv.id.bonne.animalpen.gametest.util.Checks.assertEquals;
import static lv.id.bonne.animalpen.gametest.util.Checks.assertTrue;


/**
 * Client game tests: a real client joins a real dedicated server, so everything the server tests cannot reach goes
 * through the network and the client: data synced on join, items in the player's inventory, and the pen screens,
 * used with real mouse and keyboard input.
 * <p>
 * The dedicated server runs in the same JVM as the client, so static registries are shared. The join check works
 * around that: the client clears the interaction registry and refills it only from the sync packets.
 * <p>
 * Run with {@code gradle :fabric:runClientGametest}; it opens a game window.
 */
public class AnimalPenClientGameTests implements FabricClientGameTest
{
    @Override
    public void runTest(ClientGameTestContext context)
    {
        Properties properties = new Properties();
        properties.setProperty("level-type", "minecraft:flat");
        properties.setProperty("generate-structures", "false");
        properties.setProperty("spawn-monsters", "false");

        try (TestDedicatedServerContext server = context.worldBuilder().createServer(properties))
        {
            BlockPos penPos = server.computeOnServer(AnimalPenClientGameTests::buildPen);

            Map<ResourceKey<EntityType<?>>, List<String>> serverInteractions =
                server.computeOnServer(server1 -> interactionIds());

            // The start packet of the sync sets the real count; until then the registry can never look complete.
            server.runOnServer(server1 -> AnimalPenInteractionRegistry.setEntityCount(-1));

            try (TestServerConnection connection = server.connect())
            {
                connection.getClientWorld().waitForChunksRender();

                server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f facing %.2f %.2f %.2f",
                    penPos.getX() - 1.5, penPos.getY(), penPos.getZ() + 0.5,
                    penPos.getX() + 0.5, penPos.getY() + 0.5, penPos.getZ() + 0.5));
                server.runOnServer(server1 -> firstPlayer(server1).getInventory().setItem(CAGE_SLOT,
                    sheepStorage(server1.overworld(), DyeColor.RED, CAGE_ANIMALS)));
                context.waitTicks(10);

                joinSyncsInteractionsPenAndItems(context, serverInteractions, penPos);
                variantScreenAppliesVariant(context, server, penPos);
                variantScreenPanelsWork(context, server, penPos);
                variantScreenSurvivesFastClicks(context, server, penPos);
                configScreenSavesSettings(context, server, penPos);

                context.setScreen(() -> null);

                reloadResendsInteractions(context, server, serverInteractions);
                variantScreenOpensOnlyWhenItShould(context, server, penPos);
            }

            // Leave and join again: everything is sent again to the new session.
            server.runOnServer(server1 -> AnimalPenInteractionRegistry.setEntityCount(-1));

            try (TestServerConnection connection = server.connect())
            {
                connection.getClientWorld().waitForChunksRender();
                rejoinSyncsAgain(context, server, serverInteractions, penPos);
            }
        }
    }


// ---------------------------------------------------------------------
// Section: Tests
// ---------------------------------------------------------------------


    /**
     * On join the client gets every interaction from the server (sync packets), the pen in the chunk data, and the
     * storage item in the player's inventory (item stream codec of the data components).
     */
    private static void joinSyncsInteractionsPenAndItems(ClientGameTestContext context,
        Map<ResourceKey<EntityType<?>>, List<String>> serverInteractions,
        BlockPos penPos)
    {
        waitForClient(context,
            client -> AnimalPenInteractionRegistry.containsAllEntities(),
            "Client did not get all interactions from the server on join");

        Map<ResourceKey<EntityType<?>>, List<String>> clientInteractions =
            context.computeOnClient(client -> interactionIds());
        assertTrue(serverInteractions.equals(clientInteractions),
            "Interactions on the client differ from the server: " + serverInteractions.size() + " animals on the " +
                "server, " + clientInteractions.size() + " on the client");

        waitForClient(context,
            client -> clientPen(client, penPos) != null && clientPen(client, penPos).getStoredAnimal().isPresent(),
            "Client pen has no animal after join");

        context.runOnClient(client ->
        {
            AbstractAnimalPenBlockEntity pen = clientPen(client, penPos);
            assertEquals((long) PEN_ANIMALS, pen.getAnimalCount(), "animals in the pen on the client");
            assertTrue(pen.getStoredAnimal().orElse(null) instanceof Sheep sheep && sheep.getColor() == DyeColor.WHITE,
                "Client pen does not show a white sheep: " + pen.getStoredAnimal().orElse(null));

            ItemStack cage = client.player.getInventory().getItem(CAGE_SLOT);
            StoredMob storedMob = cage.get(AnimalPenDataComponentRegistry.MOB_COMPONENT.get());
            StoredMobData storedData = cage.get(AnimalPenDataComponentRegistry.MOB_DATA_COMPONENT.get());

            assertTrue(storedMob != null && storedMob.entityType() == EntityType.SHEEP,
                "Cage in the client inventory has no sheep: " + cage);
            assertEquals((int) DyeColor.RED.getId(), (int) storedMob.tag().getByte("Color"),
                "sheep colour in the cage on the client (mob tag sent over the network)");
            assertTrue(storedData != null && storedData.animalCount() == CAGE_ANIMALS,
                "Cage in the client inventory lost its animal count: " + storedData);
        });
    }


    /**
     * Right-clicking the pen with an empty hand opens the variant screen with the stored variants; selecting one and
     * pressing apply changes the animal in the pen on the server and on the client.
     */
    private static void variantScreenAppliesVariant(ClientGameTestContext context,
        TestDedicatedServerContext server,
        BlockPos penPos)
    {
        openVariantScreen(context, penPos);

        waitForClient(context,
            client -> entityButtons(client.screen).size() == VARIANTS.size(),
            "Variant screen does not show " + VARIANTS.size() + " variants");

        click(context, client -> entityButtons(client.screen).get(1), "second variant");
        click(context, client -> screenField(client.screen, "applyButton"), "apply button");

        waitForServer(context, server,
            server1 -> serverPen(server1, penPos).getStoredAnimal().orElse(null) instanceof Sheep sheep &&
                sheep.getColor() == VARIANTS.get(1),
            "Applying the second variant did not change the pen on the server");
        waitForClient(context,
            client -> clientPen(client, penPos).getStoredAnimal().orElse(null) instanceof Sheep sheep &&
                sheep.getColor() == VARIANTS.get(1),
            "Applying the second variant did not change the pen on the client");
    }


    /**
     * The decoration panel lists the pen's decorations, and clicking one applies exactly that decoration to the pen,
     * on the server and on the client. The cooldown panel opens and closes (it renders the pen's shearing cooldown)
     * without closing the screen.
     */
    private static void variantScreenPanelsWork(ClientGameTestContext context,
        TestDedicatedServerContext server,
        BlockPos penPos)
    {
        click(context, client -> screenField(client.screen, "decorationButton"), "decoration panel button");

        waitForClient(context,
            client -> decorationButtons(client.screen).size() >= 2,
            "Decoration panel shows less than 2 decorations");

        Decoration current = server.computeOnServer(server1 -> decoration(server1.overworld().getBlockState(penPos)));

        // A decoration the pen does not have yet, as listed on the panel.
        Decoration chosen = context.computeOnClient(client -> decorationButtons(client.screen).stream().
            map(button -> decoration(buttonState(button))).
            filter(value -> value != current).
            findFirst().
            orElseThrow(() -> new AssertionError("Decoration panel shows only the current decoration " + current)));

        click(context,
            client -> decorationButtons(client.screen).stream().
                filter(button -> decoration(buttonState(button)) == chosen).
                findFirst().
                orElse(null),
            "decoration " + chosen);

        waitForServer(context, server,
            server1 -> decoration(server1.overworld().getBlockState(penPos)) == chosen,
            "Clicking decoration " + chosen + " did not apply it to the pen on the server (it has " + current + ")");
        waitForClient(context,
            client -> decoration(client.level.getBlockState(penPos)) == chosen,
            client -> "Pen on the client shows decoration " + decoration(client.level.getBlockState(penPos)) +
                ", not the clicked " + chosen);

        click(context, client -> screenField(client.screen, "cooldownButton"), "cooldown panel button");
        context.waitTicks(5);
        click(context, client -> screenField(client.screen, "cooldownButton"), "cooldown panel button");
        context.waitTicks(5);

        assertTrue(context.computeOnClient(client -> client.screen instanceof VariantScreenSelection),
            "Variant screen closed while using the panels");
    }


    /**
     * Selecting, deleting and applying in quick succession, without waiting for the server, does not crash the
     * screen, and it ends up showing the variants the server has (crash fixed in e348ffda).
     */
    private static void variantScreenSurvivesFastClicks(ClientGameTestContext context,
        TestDedicatedServerContext server,
        BlockPos penPos)
    {
        for (int round = 0; round < 2; round++)
        {
            clickIfPresent(context, client -> entityButtons(client.screen).isEmpty() ? null :
                entityButtons(client.screen).getLast());
            clickIfPresent(context, client -> screenField(client.screen, "deleteButton"));
            clickIfPresent(context, client -> screenField(client.screen, "applyButton"));
        }

        context.waitTicks(20);

        int serverVariants = server.computeOnServer(server1 -> serverPen(server1, penPos).getEntityVariants().size());
        assertTrue(serverVariants < VARIANTS.size(), "Fast clicks did not delete any variant on the server");

        waitForClient(context,
            client -> client.screen instanceof VariantScreenSelection &&
                entityButtons(client.screen).size() == serverVariants,
            "Variant screen does not show the " + serverVariants + " variants left on the server");
    }


    /**
     * The configure button opens the config screen; typing a minimal animal count, ticking protection and pressing
     * save sets both on the server pen, and returns to the variant screen.
     */
    private static void configScreenSavesSettings(ClientGameTestContext context,
        TestDedicatedServerContext server,
        BlockPos penPos)
    {
        click(context, client -> screenField(client.screen, "configureButton"), "configure button");
        context.waitForScreen(VariantsConfigScreen.class);

        click(context, client -> child(client.screen, EditBox.class), "minimal animal count field");

        for (int i = 0; i < 3; i++)
        {
            context.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
        }

        context.getInput().typeChars("2");

        click(context,
            client -> widgetWithKey(client.screen, "gui.animal_pen.variant_selection_screen.configure.enable_protection"),
            "protection checkbox");
        click(context,
            client -> widgetWithKey(client.screen, "gui.animal_pen.variant_selection_screen.configure.save"),
            "save button");

        context.waitForScreen(VariantScreenSelection.class);

        UUID playerId = context.computeOnClient(client -> client.player.getUUID());

        waitForServer(context, server,
            server1 -> serverPen(server1, penPos).getProtectedAmount() == 2,
            "Config screen did not set the minimal animal count on the server");
        waitForServer(context, server,
            server1 -> serverPen(server1, penPos).getOwner().map(playerId::equals).orElse(false),
            "Config screen did not protect the pen for the player");
    }


    /**
     * {@code /reload} reloads the interactions on the server and sends them again to every player
     * (PlayerListReloadMixin); the client clears its copy and gets the full set again.
     */
    private static void reloadResendsInteractions(ClientGameTestContext context,
        TestDedicatedServerContext server,
        Map<ResourceKey<EntityType<?>>, List<String>> serverInteractions)
    {
        server.runOnServer(server1 -> AnimalPenInteractionRegistry.setEntityCount(-1));
        server.runCommand("reload");

        waitForClient(context,
            client -> AnimalPenInteractionRegistry.containsAllEntities(),
            "Client did not get all interactions again after /reload");

        Map<ResourceKey<EntityType<?>>, List<String>> clientInteractions =
            context.computeOnClient(client -> interactionIds());
        assertTrue(serverInteractions.equals(clientInteractions),
            "Interactions on the client after /reload differ from the server: " + serverInteractions.size() +
                " animals on the server, " + clientInteractions.size() + " on the client");
    }


    /**
     * The variant screen opens only for a click with an empty hand, not crouching, on a pen with animals
     * (AnimalPenClient). Holding an item, crouching or clicking an empty pen opens nothing; crouching takes the cage
     * out of the pen instead, and clicking the pen with it puts the animals back. The same click with an empty hand
     * still opens the screen, so the refused clicks did reach the pen.
     */
    private static void variantScreenOpensOnlyWhenItShould(ClientGameTestContext context,
        TestDedicatedServerContext server,
        BlockPos penPos)
    {
        long animals = server.computeOnServer(server1 -> serverPen(server1, penPos).getAnimalCount());

        // Holding an item (a stick has no sheep interaction).
        server.runOnServer(server1 -> firstPlayer(server1).getInventory().setItem(0, new ItemStack(Items.STICK)));
        waitForClient(context,
            client -> client.player.getMainHandItem().is(Items.STICK),
            "Client did not get the stick in hand");
        assertNoScreenAfterUse(context, penPos, "when clicking the pen with a stick");

        server.runOnServer(server1 -> firstPlayer(server1).getInventory().setItem(0, ItemStack.EMPTY));
        waitForClient(context,
            client -> client.player.getMainHandItem().isEmpty(),
            "Client still holds the stick");

        // Crouching with an empty hand takes the cage out of the pen instead.
        context.getInput().holdKey(options -> options.keyShift);

        try
        {
            waitForClient(context, client -> client.player.isCrouching(), "Player does not crouch");
            assertNoScreenAfterUse(context, penPos, "when clicking the pen while crouching");
        }
        finally
        {
            context.getInput().releaseKey(options -> options.keyShift);
        }

        waitForClient(context, client -> !client.player.isCrouching(), "Player still crouches");
        waitForClient(context,
            client -> PenFixture.storedAmount(client.player.getMainHandItem()) == animals,
            client -> "Crouching with an empty hand did not take the cage with " + animals + " animals out of " +
                "the pen; hand holds " + client.player.getMainHandItem());

        // A pen without animals (holding the cage would put it in, so the hand is emptied first).
        server.runOnServer(server1 -> firstPlayer(server1).getInventory().setItem(SPARE_SLOT,
            firstPlayer(server1).getInventory().removeItemNoUpdate(0)));
        waitForClient(context,
            client -> client.player.getMainHandItem().isEmpty(),
            "Client still holds the cage");
        assertNoScreenAfterUse(context, emptyPenPos(penPos), "when clicking an empty pen");

        // Put the cage back: clicking the pen with it deposits the animals again.
        server.runOnServer(server1 -> firstPlayer(server1).getInventory().setItem(0,
            firstPlayer(server1).getInventory().removeItemNoUpdate(SPARE_SLOT)));
        waitForClient(context,
            client -> PenFixture.storedAmount(client.player.getMainHandItem()) == animals,
            "Client did not get the cage back in hand");
        useOnBlock(context, penPos);

        waitForServer(context, server,
            server1 -> serverPen(server1, penPos).getAnimalCount() == animals,
            "Clicking the pen with its cage did not put the " + animals + " animals back");
        waitForClient(context,
            client -> client.player.getMainHandItem().isEmpty(),
            "Hand is not empty after putting the cage back");
        context.waitTicks(5);

        // The same click with an empty hand opens it.
        openVariantScreen(context, penPos);
        context.setScreen(() -> null);
    }


    /**
     * After leaving and joining again, the new session gets the interactions, the pen and the inventory again.
     */
    private static void rejoinSyncsAgain(ClientGameTestContext context,
        TestDedicatedServerContext server,
        Map<ResourceKey<EntityType<?>>, List<String>> serverInteractions,
        BlockPos penPos)
    {
        waitForClient(context,
            client -> AnimalPenInteractionRegistry.containsAllEntities(),
            "Client did not get all interactions after joining again");

        Map<ResourceKey<EntityType<?>>, List<String>> clientInteractions =
            context.computeOnClient(client -> interactionIds());
        assertTrue(serverInteractions.equals(clientInteractions),
            "Interactions on the client after joining again differ from the server");

        long serverAnimals = server.computeOnServer(server1 -> serverPen(server1, penPos).getAnimalCount());

        waitForClient(context,
            client -> clientPen(client, penPos) != null && clientPen(client, penPos).getStoredAnimal().isPresent(),
            "Client pen has no animal after joining again");

        context.runOnClient(client ->
        {
            assertEquals(serverAnimals, clientPen(client, penPos).getAnimalCount(),
                "animals in the pen on the client after joining again");

            StoredMob storedMob = client.player.getInventory().getItem(CAGE_SLOT).
                get(AnimalPenDataComponentRegistry.MOB_COMPONENT.get());
            assertTrue(storedMob != null && storedMob.tag().getByte("Color") == DyeColor.RED.getId(),
                "Cage in the client inventory lost its red sheep after joining again");
        });

        // The screens work in the new session too.
        openVariantScreen(context, penPos);
        context.setScreen(() -> null);
    }


// ---------------------------------------------------------------------
// Section: Server setup
// ---------------------------------------------------------------------


    /**
     * Places a pen next to the world spawn (and an empty one next to it) with white sheep, three sheep variants and a running shearing cooldown.
     */
    private static BlockPos buildPen(MinecraftServer server)
    {
        ServerLevel level = server.overworld();
        BlockPos penPos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, level.getSharedSpawnPos().east(2));

        level.setBlock(penPos, PenKind.PEN.block().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(emptyPenPos(penPos), PenKind.PEN.block().defaultBlockState(), Block.UPDATE_ALL);

        if (!(level.getBlockEntity(penPos) instanceof AbstractAnimalPenBlockEntity pen))
        {
            throw new IllegalStateException("Animal pen has no block entity at " + penPos);
        }

        ItemStack storage = sheepStorage(level, DyeColor.WHITE, PEN_ANIMALS);

        for (DyeColor color : VARIANTS)
        {
            Sheep sheep = EntityType.SHEEP.create(level, EntitySpawnReason.TRIGGERED);
            sheep.setColor(color);
            AnimalPenVariantHelper.storeAnimalVariant(storage, sheep, null, error -> {});
            sheep.discard();
        }

        PenFixture.editStorage(storage, tag -> tag.getCompound(AnimalPenCompoundTags.TAG_ANIMAL_DATA).
            getCompound(AnimalPenCompoundTags.TAG_COOLDOWN).putLong("shearing", 2000L));

        PenFixture.fill(pen, storage);
        pen.setChanged();
        level.sendBlockUpdated(penPos, pen.getBlockState(), pen.getBlockState(), Block.UPDATE_ALL);

        return penPos;
    }


    /**
     * A second pen, left empty, that the player standing next to the first pen can reach.
     */
    private static BlockPos emptyPenPos(BlockPos penPos)
    {
        return penPos.north(2);
    }


    private static ItemStack sheepStorage(ServerLevel level, DyeColor color, int amount)
    {
        ItemStack storage = PenFixture.createStorage(level, PenKind.PEN, EntityType.SHEEP, amount);
        PenFixture.editStorage(storage, tag -> tag.getCompound(AnimalPenCompoundTags.TAG_ANIMAL).
            putByte("Color", (byte) color.getId()));
        return storage;
    }


    private static ServerPlayer firstPlayer(MinecraftServer server)
    {
        return server.getPlayerList().getPlayers().getFirst();
    }


    private static AbstractAnimalPenBlockEntity serverPen(MinecraftServer server, BlockPos penPos)
    {
        return (AbstractAnimalPenBlockEntity) server.overworld().getBlockEntity(penPos);
    }


    /**
     * Interaction ids per animal, from the interaction registry (shared by the server and the client in this JVM).
     */
    private static Map<ResourceKey<EntityType<?>>, List<String>> interactionIds()
    {
        Map<ResourceKey<EntityType<?>>, List<String>> ids = new HashMap<>();

        AnimalPenInteractionRegistry.getAll().forEach((type, interactions) ->
            ids.put(type, interactions.stream().map(AnimalInteraction::id).toList()));

        return ids;
    }


// ---------------------------------------------------------------------
// Section: Client helpers
// ---------------------------------------------------------------------


    /**
     * Looks at the pen and presses the use key with an empty hand.
     */
    private static void openVariantScreen(ClientGameTestContext context, BlockPos penPos)
    {
        useOnBlock(context, penPos);
        context.waitForScreen(VariantScreenSelection.class);
    }


    /**
     * Turns the camera to the block, like moving the mouse (the client does not take the pitch from tp ... facing),
     * and presses the use key once the crosshair is on it.
     */
    private static void useOnBlock(ClientGameTestContext context, BlockPos pos)
    {
        context.runOnClient(client -> client.player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(pos)));

        waitForClient(context,
            client -> client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK &&
                hit.getBlockPos().equals(pos),
            client -> "Player at " + client.player.position() + " does not look at the block at " +
                pos.toShortString() + " but at " + (client.hitResult instanceof BlockHitResult hit ?
                hit.getType() + " " + hit.getBlockPos().toShortString() : client.hitResult));

        context.getInput().pressKey(options -> options.keyUse);
    }


    /**
     * Uses the block and checks on every following tick that no screen opened. Checking only at the end would miss
     * a screen that opens and closes itself again (the variant screen closes when its pen becomes empty).
     */
    private static void assertNoScreenAfterUse(ClientGameTestContext context, BlockPos pos, String when)
    {
        useOnBlock(context, pos);

        for (int tick = 0; tick < 10; tick++)
        {
            context.waitTick();

            String screen = context.computeOnClient(client -> client.screen == null ? null : client.screen.toString());
            assertTrue(screen == null, "A screen opened " + when + ": " + screen);
        }
    }


    private static AbstractAnimalPenBlockEntity clientPen(Minecraft client, BlockPos penPos)
    {
        return client.level != null && client.level.getBlockEntity(penPos) instanceof AbstractAnimalPenBlockEntity pen ?
            pen : null;
    }


    /**
     * Moves the mouse onto the middle of the widget and clicks it, like a player does. Fails if the widget is not
     * there or cannot be clicked.
     */
    private static void click(ClientGameTestContext context, Function<Minecraft, AbstractWidget> widget, String what)
    {
        double[] position = context.computeOnClient(client ->
        {
            AbstractWidget target = widget.apply(client);
            assertTrue(target != null && target.visible && target.active, what + " cannot be clicked: " + target);
            return center(client, target);
        });

        clickAt(context, position);
    }


    /**
     * Clicks the widget if it is there, without checking that it is active: for fast clicking, where the screen may
     * just be rebuilding.
     */
    private static void clickIfPresent(ClientGameTestContext context, Function<Minecraft, AbstractWidget> widget)
    {
        double[] position = context.computeOnClient(client ->
        {
            AbstractWidget target = widget.apply(client);
            return target == null ? null : center(client, target);
        });

        if (position != null)
        {
            clickAt(context, position);
        }
    }


    private static void clickAt(ClientGameTestContext context, double[] position)
    {
        context.getInput().setCursorPos(position[0], position[1]);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
    }


    /**
     * Middle of the widget in window coordinates (the screen works in scaled GUI coordinates).
     */
    private static double[] center(Minecraft client, AbstractWidget widget)
    {
        Window window = client.getWindow();
        double scaleX = (double) window.getScreenWidth() / window.getGuiScaledWidth();
        double scaleY = (double) window.getScreenHeight() / window.getGuiScaledHeight();

        return new double[] {
            (widget.getX() + widget.getWidth() / 2.0) * scaleX,
            (widget.getY() + widget.getHeight() / 2.0) * scaleY
        };
    }


    /**
     * Decoration of an animal pen block state; null for other blocks.
     */
    private static Decoration decoration(BlockState state)
    {
        return state.hasProperty(AnimalPenBlock.DECORATION) ? state.getValue(AnimalPenBlock.DECORATION) : null;
    }


    /**
     * Block state a decoration button applies. The button keeps it private, so it is read by field name.
     */
    private static BlockState buttonState(DecorationButton button)
    {
        try
        {
            Field field = DecorationButton.class.getDeclaredField("blockState");
            field.setAccessible(true);
            return (BlockState) field.get(button);
        }
        catch (ReflectiveOperationException exception)
        {
            throw new IllegalStateException("DecorationButton has no blockState field", exception);
        }
    }


    private static List<EntityButton> entityButtons(Screen screen)
    {
        return children(screen, EntityButton.class);
    }


    private static List<DecorationButton> decorationButtons(Screen screen)
    {
        return children(screen, DecorationButton.class);
    }


    private static <T> List<T> children(Screen screen, Class<T> type)
    {
        if (screen == null)
        {
            return List.of();
        }

        return screen.children().stream().filter(type::isInstance).map(type::cast).toList();
    }


    private static <T extends AbstractWidget> T child(Screen screen, Class<T> type)
    {
        return children(screen, type).stream().findFirst().orElse(null);
    }


    /**
     * The widget whose label is the given translation key.
     */
    private static AbstractWidget widgetWithKey(Screen screen, String key)
    {
        return children(screen, AbstractWidget.class).stream().
            filter(widget -> widget.getMessage().getContents() instanceof TranslatableContents contents &&
                key.equals(contents.getKey())).
            findFirst().
            orElse(null);
    }


    /**
     * A button of the variant screen. Its buttons have no label, so they are found by field name.
     */
    private static AbstractWidget screenField(Screen screen, String name)
    {
        if (!(screen instanceof VariantScreenSelection))
        {
            return null;
        }

        try
        {
            Field field = VariantScreenSelection.class.getDeclaredField(name);
            field.setAccessible(true);
            return (AbstractWidget) field.get(screen);
        }
        catch (ReflectiveOperationException exception)
        {
            throw new IllegalStateException("VariantScreenSelection has no widget field " + name, exception);
        }
    }


    private static void waitForClient(ClientGameTestContext context, Predicate<Minecraft> condition, String failure)
    {
        waitForClient(context, condition, client -> failure);
    }


    /**
     * Waits until the condition holds on the client; the failure message describes the client state at the timeout.
     */
    private static void waitForClient(ClientGameTestContext context,
        Predicate<Minecraft> condition,
        Function<Minecraft, String> failure)
    {
        for (int tick = 0; tick < TIMEOUT_TICKS; tick++)
        {
            if (context.computeOnClient(condition::test))
            {
                return;
            }

            context.waitTick();
        }

        throw new AssertionError(context.computeOnClient(failure::apply) + " (waited " + TIMEOUT_TICKS + " ticks)");
    }


    private static void waitForServer(ClientGameTestContext context,
        TestDedicatedServerContext server,
        Predicate<MinecraftServer> condition,
        String failure)
    {
        for (int tick = 0; tick < TIMEOUT_TICKS; tick++)
        {
            if (server.computeOnServer(condition::test))
            {
                return;
            }

            context.waitTick();
        }

        throw new AssertionError(failure + " (waited " + TIMEOUT_TICKS + " ticks)");
    }


// ---------------------------------------------------------------------
// Section: Variables
// ---------------------------------------------------------------------


    /**
     * Sheep variants stored in the pen, in the order the variant screen lists them.
     */
    private static final List<DyeColor> VARIANTS = List.of(DyeColor.WHITE, DyeColor.RED, DyeColor.BLUE);

    private static final int PEN_ANIMALS = 5;

    private static final int CAGE_ANIMALS = 3;

    /**
     * Hotbar slot of the cage given to the player; the selected slot 0 stays empty to open the variant screen.
     */
    private static final int CAGE_SLOT = 1;

    /**
     * Hotbar slot where the pen's own cage waits while the hand must be empty.
     */
    private static final int SPARE_SLOT = 2;

    private static final int TIMEOUT_TICKS = 200;
}
