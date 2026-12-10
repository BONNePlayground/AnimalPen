//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.util;


import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.util.AnimalPenCompoundTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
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
        player.setItemInHand(InteractionHand.MAIN_HAND, item);

        BlockPos penPos = helper.absolutePos(PEN_POS);
        BlockState state = helper.getLevel().getBlockState(penPos);
        BlockHitResult hitResult = new BlockHitResult(Vec3.atCenterOf(penPos), Direction.UP, penPos, false);

        InteractionResult result = state.use(helper.getLevel(), player, InteractionHand.MAIN_HAND, hitResult);
        return result.consumesAction();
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
     * How far from pen dropped items are searched. Small enough to stay inside one test structure.
     */
    private static final int DROP_RADIUS = 2;
}
