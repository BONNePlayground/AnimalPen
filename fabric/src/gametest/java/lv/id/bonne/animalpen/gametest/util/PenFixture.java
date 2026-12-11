//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.util;


import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.data.saveddata.IndividualPenStorage;
import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import lv.id.bonne.animalpen.items.component.StoredMob;
import lv.id.bonne.animalpen.items.component.StoredMobData;
import lv.id.bonne.animalpen.registries.AnimalPenDataComponentRegistry;
import lv.id.bonne.animalpen.registries.AnimalPenInteractionRegistry;
import lv.id.bonne.animalpen.util.AnimalPenCompoundTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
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
        BlockEntity blockEntity = helper.getBlockEntity(PEN_POS, BlockEntity.class);

        if (!(blockEntity instanceof AbstractAnimalPenBlockEntity pen))
        {
            throw Checks.failure("Block " + kind.block() + " did not create an animal pen block entity");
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
        BlockEntity blockEntity = helper.getBlockEntity(DISPENSER_POS, BlockEntity.class);

        if (!(blockEntity instanceof DispenserBlockEntity dispenser))
        {
            throw Checks.failure("Dispenser block entity was not created");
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
        Entity entity = entityType.create(level, EntitySpawnReason.TRIGGERED);

        if (!(entity instanceof Mob mob))
        {
            return ItemStack.EMPTY;
        }

        // Same as catching an animal (AbstractAnimalStorageItem).
        CompoundTag animalTag = saveEntity(mob);
        animalTag.remove("UUID");
        animalTag.remove("Pos");
        mob.discard();

        ItemStack storage = new ItemStack(kind.storageItem());
        storage.set(AnimalPenDataComponentRegistry.MOB_COMPONENT.get(), StoredMob.of(entityType, animalTag));
        storage.set(AnimalPenDataComponentRegistry.MOB_DATA_COMPONENT.get(),
            StoredMobData.of(amount, new HashMap<>(), new HashMap<>()));

        return storage;
    }


    /**
     * Returns the stored animal data of storage item as one tag, in the layout tests use:
     * {@code {animal: <mob tag>, animal_data: {animal_count, cooldown: {<id>: <tick>}, <property>: <value>}}}.
     * The storage item keeps them in its MOB_COMPONENT and MOB_DATA_COMPONENT, so this is a copy: change the item
     * with {@link #editStorage}. Both compounds are always present, so {@code getCompound} returns the one in the
     * tag.
     */
    public static CompoundTag readStorage(ItemStack storage)
    {
        CompoundTag tag = new CompoundTag();
        StoredMob storedMob = storage.get(AnimalPenDataComponentRegistry.MOB_COMPONENT.get());
        StoredMobData storedData = storage.get(AnimalPenDataComponentRegistry.MOB_DATA_COMPONENT.get());

        tag.put(AnimalPenCompoundTags.TAG_ANIMAL, storedMob == null ? new CompoundTag() : storedMob.tag().copy());

        CompoundTag animalData = new CompoundTag();

        if (storedData != null)
        {
            animalData.putLong(AnimalPenCompoundTags.TAG_AMOUNT, storedData.animalCount());
            storedData.properties().forEach(animalData::putInt);

            CompoundTag cooldowns = new CompoundTag();
            storedData.cooldowns().forEach(cooldowns::putLong);
            animalData.put(AnimalPenCompoundTags.TAG_COOLDOWN, cooldowns);
        }

        tag.put(AnimalPenCompoundTags.TAG_ANIMAL_DATA, animalData);

        return tag;
    }


    /**
     * Changes stored animal data of storage item through the tag layout of {@link #readStorage}, and writes it back
     * into the item's components. The entity type does not change.
     */
    public static void editStorage(ItemStack storage, Consumer<CompoundTag> editor)
    {
        CompoundTag tag = readStorage(storage);
        editor.accept(tag);

        StoredMob storedMob = storage.get(AnimalPenDataComponentRegistry.MOB_COMPONENT.get());

        if (storedMob != null)
        {
            storage.set(AnimalPenDataComponentRegistry.MOB_COMPONENT.get(),
                StoredMob.of(storedMob.entityType(), tag.getCompoundOrEmpty(AnimalPenCompoundTags.TAG_ANIMAL)));
        }

        CompoundTag animalData = tag.getCompoundOrEmpty(AnimalPenCompoundTags.TAG_ANIMAL_DATA);
        Map<String, Integer> properties = new HashMap<>();
        Map<String, Long> cooldowns = new HashMap<>();

        for (String key : animalData.keySet())
        {
            if (key.equals(AnimalPenCompoundTags.TAG_COOLDOWN))
            {
                CompoundTag cooldownTag = animalData.getCompoundOrEmpty(key);
                cooldownTag.keySet().forEach(id -> cooldowns.put(id, cooldownTag.getLongOr(id, 0L)));
            }
            else if (!key.equals(AnimalPenCompoundTags.TAG_AMOUNT))
            {
                properties.put(key, animalData.getIntOr(key, 0));
            }
        }

        if (storedMob != null || storage.has(AnimalPenDataComponentRegistry.MOB_DATA_COMPONENT.get()))
        {
            storage.set(AnimalPenDataComponentRegistry.MOB_DATA_COMPONENT.get(),
                StoredMobData.of(animalData.getLongOr(AnimalPenCompoundTags.TAG_AMOUNT, 0L), properties, cooldowns));
        }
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
        StoredMobData storedData = storage.get(AnimalPenDataComponentRegistry.MOB_DATA_COMPONENT.get());

        return storedData == null ? 0 : storedData.animalCount();
    }


    /**
     * Returns entity id stored in storage item, or empty string if it is empty.
     */
    public static String storedEntityId(ItemStack storage)
    {
        StoredMob storedMob = storage.get(AnimalPenDataComponentRegistry.MOB_COMPONENT.get());

        return storedMob == null ? "" : BuiltInRegistries.ENTITY_TYPE.getKey(storedMob.entityType()).toString();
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
        int maxHeight = player.level().getMaxY() + 1;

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
        player.getCooldowns().removeCooldown(
            player.getCooldowns().getCooldownGroup(player.getItemInHand(InteractionHand.MAIN_HAND)));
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
        return player.interactOn(entity, InteractionHand.MAIN_HAND, Vec3.ZERO);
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
     * Returns the storage item in pen; empty stack if pen is empty. Interactions match their conditions on it.
     */
    public static ItemStack storage(AbstractAnimalPenBlockEntity pen)
    {
        return pen.getInventory().getItem(0);
    }


    /**
     * Returns a copy of stored animal data in pen, in the layout of {@link #readStorage}.
     */
    public static CompoundTag storageTag(AbstractAnimalPenBlockEntity pen)
    {
        return readStorage(storage(pen));
    }


    /**
     * The entity saved the way catching saves it (without id), as a tag. Since 1.21.6 entities save through
     * ValueOutput.
     */
    public static CompoundTag saveEntity(Entity entity)
    {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.registryAccess());
        entity.saveWithoutId(output);
        return output.buildResult();
    }


    /**
     * Loads the tag into the entity (since 1.21.6 through ValueInput).
     */
    public static void loadEntity(Entity entity, CompoundTag tag)
    {
        entity.load(TagValueInput.create(ProblemReporter.DISCARDING, entity.registryAccess(), tag));
    }


    /**
     * Gives a horse an owner who is not loaded, the way taming does. Horses have no setter for an owner id since
     * 1.21.5, so the owner goes in through the saved data.
     */
    public static void setHorseOwner(AbstractHorse horse, UUID owner)
    {
        CompoundTag tag = saveEntity(horse);
        tag.store("Owner", UUIDUtil.CODEC, owner);
        loadEntity(horse, tag);
    }


    /**
     * Returns a copy of the cooldowns of animals in pen.
     */
    public static CompoundTag cooldowns(AbstractAnimalPenBlockEntity pen)
    {
        return storageTag(pen).
            getCompoundOrEmpty(AnimalPenCompoundTags.TAG_ANIMAL_DATA).
            getCompoundOrEmpty(AnimalPenCompoundTags.TAG_COOLDOWN);
    }


    /**
     * Returns the loaded interactions of the entity type, or null if it has none.
     */
    public static List<AnimalInteraction> interactions(EntityType<?> type)
    {
        return AnimalPenInteractionRegistry.get(BuiltInRegistries.ENTITY_TYPE.getResourceKey(type).orElseThrow());
    }


    /**
     * The flower's suspicious stew effects, as a mooshroom saves them under {@link #MOOSHROOM_STEW_EFFECTS}.
     */
    public static Tag stewEffects(FlowerBlock flower)
    {
        return SuspiciousStewEffects.CODEC.
            encodeStart(NbtOps.INSTANCE, flower.getSuspiciousEffects()).
            result().
            orElseThrow();
    }


    /**
     * Mooshroom NBT key of its stored stew effects.
     */
    public static final String MOOSHROOM_STEW_EFFECTS = "stew_effects";


    /**
     * Returns a copy of the NBT of animal stored in pen.
     */
    public static CompoundTag animalTag(AbstractAnimalPenBlockEntity pen)
    {
        return storageTag(pen).getCompoundOrEmpty(AnimalPenCompoundTags.TAG_ANIMAL);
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
     * Enchants the stack. Since 1.21 enchantments are a datapack registry, so the key is looked up in the level.
     */
    public static ItemStack enchant(Level level, ItemStack stack, ResourceKey<Enchantment> enchantment, int enchantLevel)
    {
        stack.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment), enchantLevel);
        return stack;
    }


    /**
     * How far from pen dropped items are searched. Small enough to stay inside one test structure.
     */
    private static final int DROP_RADIUS = 2;
}
