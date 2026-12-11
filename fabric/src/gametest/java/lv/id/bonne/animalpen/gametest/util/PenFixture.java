//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.util;


import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import lv.id.bonne.animalpen.registries.AnimalPenInteractionRegistry;
import lv.id.bonne.animalpen.data.saveddata.IndividualPenStorage;
import lv.id.bonne.animalpen.util.AnimalPenCompoundTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.SuspiciousEffectHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;


/**
 * Helpers that set up a pen with animals inside a game test structure and interact with it.
 */
public final class PenFixture
{
    private PenFixture()
    {
    }


    /**
     * Places the container block for given kind and returns its block entity.
     */
    public static AbstractAnimalPenBlockEntity placePen(GameTestHelper helper, PenKind kind)
    {
        helper.setBlock(PEN_POS, kind.block());
        BlockEntity blockEntity = helper.getBlockEntity(PEN_POS);

        if (!(blockEntity instanceof AbstractAnimalPenBlockEntity pen))
        {
            throw new GameTestAssertException("Block " + kind.block() + " did not create an animal pen block entity");
        }

        return pen;
    }


    /**
     * Places dispenser that faces the pen and returns its block entity.
     */
    public static DispenserBlockEntity placeDispenser(GameTestHelper helper)
    {
        helper.setBlock(DISPENSER_POS, Blocks.DISPENSER.defaultBlockState().
            setValue(DispenserBlock.FACING, Direction.NORTH));
        BlockEntity blockEntity = helper.getBlockEntity(DISPENSER_POS);

        if (!(blockEntity instanceof DispenserBlockEntity dispenser))
        {
            throw new GameTestAssertException("Dispenser block entity was not created");
        }

        return dispenser;
    }


    /**
     * Creates storage item (cage, container, catcher) that holds given amount of given animals.
     *
     * @return storage item, or empty stack if entity type does not create a mob
     */
    public static ItemStack createStorage(ServerLevel level, PenKind kind, EntityType<?> entityType, long amount)
    {
        Entity entity = entityType.create(level);

        if (!(entity instanceof Mob mob))
        {
            return ItemStack.EMPTY;
        }

        CompoundTag animalTag = new CompoundTag();
        mob.save(animalTag);
        animalTag.remove("UUID");
        animalTag.remove("Pos");
        mob.discard();

        CompoundTag animalData = new CompoundTag();
        animalData.putLong(AnimalPenCompoundTags.TAG_AMOUNT, amount);

        ItemStack storage = new ItemStack(kind.storageItem());
        CompoundTag tag = storage.getOrCreateTag();
        tag.put(AnimalPenCompoundTags.TAG_ANIMAL, animalTag);
        tag.put(AnimalPenCompoundTags.TAG_ANIMAL_DATA, animalData);

        return storage;
    }


    /**
     * Places the container block for given kind and fills it with given amount of animals.
     */
    public static AbstractAnimalPenBlockEntity penWith(GameTestHelper helper,
        PenKind kind,
        EntityType<?> entityType,
        long amount)
    {
        AbstractAnimalPenBlockEntity pen = placePen(helper, kind);
        fill(pen, createStorage(helper.getLevel(), kind, entityType, amount));
        return pen;
    }


    /**
     * Returns amount of animals stored in storage item, or 0 if it is empty.
     */
    public static long storedAmount(ItemStack storage)
    {
        CompoundTag tag = storage.getTag();

        return tag == null ? 0 :
            tag.getCompound(AnimalPenCompoundTags.TAG_ANIMAL_DATA).getLong(AnimalPenCompoundTags.TAG_AMOUNT);
    }


    /**
     * Returns entity id stored in storage item, or empty string if it is empty.
     */
    public static String storedEntityId(ItemStack storage)
    {
        CompoundTag tag = storage.getTag();

        return tag == null ? "" :
            tag.getCompound(AnimalPenCompoundTags.TAG_ANIMAL).getString(AnimalPenCompoundTags.TAG_ENTITY_ID);
    }


    /**
     * Makes player crouch or stand. Test players are never ticked, so the pose stays as set.
     */
    public static void setCrouching(Player player, boolean crouching)
    {
        player.setShiftKeyDown(crouching);
        player.setPose(crouching ? Pose.CROUCHING : Pose.STANDING);
    }


    /**
     * Right-clicks the top face of a block with the item already in main hand.
     */
    public static InteractionResult useItemOnTop(GameTestHelper helper, Player player, BlockPos relativePos)
    {
        return clickBlock(helper.getLevel(), helper.absolutePos(relativePos), player);
    }


    /**
     * Right-clicks the top face of the block at the absolute position with the item in main hand, through the same
     * server code a real click packet reaches: the block's own use first (skipped when crouching with an item),
     * then the item's useOn when the block passes.
     *
     * @return result of the whole click
     */
    public static InteractionResult clickBlock(ServerLevel level, BlockPos pos, Player player)
    {
        if (!(player instanceof ServerPlayer serverPlayer))
        {
            throw new IllegalArgumentException("Only server players can click");
        }

        BlockHitResult hitResult = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);

        return serverPlayer.gameMode.useItemOn(serverPlayer,
            level,
            serverPlayer.getItemInHand(InteractionHand.MAIN_HAND),
            InteractionHand.MAIN_HAND,
            hitResult);
    }


    /**
     * Left-clicks the block at the absolute position, through the same server code a real "start breaking" packet
     * reaches (reach and spawn protection checks, then the block's attack), and lets go again like a short click.
     */
    public static void attackBlock(ServerPlayer player, BlockPos pos)
    {
        int maxHeight = player.level().getMaxBuildHeight();

        player.gameMode.handleBlockBreakAction(pos,
            ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
            Direction.UP,
            maxHeight,
            0);
        player.gameMode.handleBlockBreakAction(pos,
            ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK,
            Direction.UP,
            maxHeight,
            0);
    }


    /**
     * Left-clicks the pen with the item in main hand, as a player who waited out the attack cooldown since the
     * previous attack. Test players are never ticked, so the cooldown would otherwise never end.
     */
    public static void attackPen(ServerPlayer player, AbstractAnimalPenBlockEntity pen)
    {
        player.getCooldowns().removeCooldown(player.getItemInHand(InteractionHand.MAIN_HAND).getItem());
        attackBlock(player, pen.getBlockPos());
    }


    /**
     * Right-clicks the entity with the item, through the same server code a real click packet reaches: the
     * entity's own interaction first (horses, cats, ...), then the item's interaction with the entity.
     *
     * @return result of the whole click
     */
    public static InteractionResult clickEntity(Player player, Entity entity, ItemStack item)
    {
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        return player.interactOn(entity, InteractionHand.MAIN_HAND);
    }


    /**
     * Returns all dropped stacks of given item type around the test pen.
     */
    public static List<ItemStack> droppedStacks(GameTestHelper helper, Item item)
    {
        AABB area = new AABB(helper.absolutePos(PEN_POS)).inflate(DROP_RADIUS);

        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, area).stream().
            map(ItemEntity::getItem).
            filter(stack -> stack.is(item)).
            toList();
    }


    /**
     * Puts storage item into pen. The pen is emptied first, so the cached animal is recreated from new data.
     */
    public static void fill(AbstractAnimalPenBlockEntity pen, ItemStack storage)
    {
        pen.getInventory().setItem(0, ItemStack.EMPTY);
        // Drops cached animal of previous storage item.
        pen.getStoredAnimal();
        pen.getInventory().setItem(0, storage);
    }


    /**
     * Returns the live tag of storage item in pen, or new tag if pen is empty.
     */
    public static CompoundTag storageTag(AbstractAnimalPenBlockEntity pen)
    {
        ItemStack storage = pen.getInventory().getItem(0);
        CompoundTag tag = storage.isEmpty() ? null : storage.getTag();

        return tag == null ? new CompoundTag() : tag;
    }


    /**
     * Returns the live cooldown tag of animals in pen.
     */
    public static CompoundTag cooldowns(AbstractAnimalPenBlockEntity pen)
    {
        return storageTag(pen).
            getCompound(AnimalPenCompoundTags.TAG_ANIMAL_DATA).
            getCompound(AnimalPenCompoundTags.TAG_COOLDOWN);
    }


    /**
     * Returns the loaded interactions of the entity type, or null if it has none.
     */
    public static List<AnimalInteraction> interactions(EntityType<?> type)
    {
        return AnimalPenInteractionRegistry.get(BuiltInRegistries.ENTITY_TYPE.getResourceKey(type).orElseThrow());
    }


    /**
     * The flower's suspicious stew effects, saved as a mooshroom ({@link #MOOSHROOM_STEW_EFFECTS}) and suspicious stew
     * ({@link #STEW_ITEM_EFFECTS}) save them.
     */
    public static Tag stewEffects(FlowerBlock flower)
    {
        return SuspiciousEffectHolder.EffectEntry.LIST_CODEC.
            encodeStart(NbtOps.INSTANCE, flower.getSuspiciousEffects()).
            result().
            orElseThrow();
    }


    /**
     * Mooshroom NBT key of its stored stew effects.
     */
    public static final String MOOSHROOM_STEW_EFFECTS = "stew_effects";

    /**
     * Suspicious stew item NBT key of its effects.
     */
    public static final String STEW_ITEM_EFFECTS = "effects";


    /**
     * Returns the live NBT of animal stored in pen.
     */
    public static CompoundTag animalTag(AbstractAnimalPenBlockEntity pen)
    {
        return storageTag(pen).getCompound(AnimalPenCompoundTags.TAG_ANIMAL);
    }


    /**
     * Uses item in main hand on the pen block, the same way as player right-click does.
     *
     * @return {@code true} if block reported that action was consumed.
     */
    public static boolean useOnPen(GameTestHelper helper, Player player, ItemStack item)
    {
        return useOnBlock(helper.getLevel(), helper.absolutePos(PEN_POS), player, item);
    }


    /**
     * Puts the item in main hand and right-clicks the block at given absolute position, like a player does
     * (see {@link #clickBlock}).
     *
     * @return {@code true} if the click did something (block or item consumed it).
     */
    public static boolean useOnBlock(ServerLevel level, BlockPos pos, Player player, ItemStack item)
    {
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        return clickBlock(level, pos, player).consumesAction();
    }


    /**
     * Removes all dropped items around the test pen, so following cases start from clean state.
     */
    public static void clearDroppedItems(GameTestHelper helper)
    {
        AABB area = new AABB(helper.absolutePos(PEN_POS)).inflate(DROP_RADIUS);
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, area).forEach(Entity::discard);
    }


    /**
     * Counts dropped items of given item type around the test pen.
     */
    public static int countDropped(GameTestHelper helper, Item item)
    {
        AABB area = new AABB(helper.absolutePos(PEN_POS)).inflate(DROP_RADIUS);

        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, area).stream().
            filter(entity -> entity.getItem().is(item)).
            mapToInt(entity -> entity.getItem().getCount()).
            sum();
    }


    /**
     * Returns the file where variant storage with given id is saved.
     */
    public static Path variantStorageFile(ServerLevel level, UUID storageId)
    {
        return level.getServer().getWorldPath(LevelResource.ROOT).
            resolve("data").
            resolve(IndividualPenStorage.storageKey(storageId) + ".dat");
    }


    /**
     * Relative position of tested pen in the empty test structure.
     */
    public static final BlockPos PEN_POS = new BlockPos(2, 2, 2);

    /**
     * Relative position of dispenser. It is south from pen and faces north into it.
     */
    public static final BlockPos DISPENSER_POS = PEN_POS.south();

    /**
     * Relative position where test players stand.
     */
    public static final BlockPos PLAYER_POS = PEN_POS.east();

    /**
     * Relative position of a second pen, used when a test needs two pens.
     */
    public static final BlockPos SECOND_PEN_POS = PEN_POS.west(2);

    /**
     * How far from pen dropped items are searched. Small enough to stay inside one test structure.
     */
    private static final int DROP_RADIUS = 2;
}
