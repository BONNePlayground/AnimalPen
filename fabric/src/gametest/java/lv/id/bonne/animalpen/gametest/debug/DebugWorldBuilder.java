//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.debug;


import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.StreamSupport;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.blocks.entities.AbstractAnimalPenBlockEntity;
import lv.id.bonne.animalpen.data.saveddata.IndividualPenStorage;
import lv.id.bonne.animalpen.gametest.util.PenFixture;
import lv.id.bonne.animalpen.gametest.util.PenKind;
import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import lv.id.bonne.animalpen.items.component.StoredMobVariantKey;
import lv.id.bonne.animalpen.registries.AnimalPenBlockRegistry;
import lv.id.bonne.animalpen.registries.AnimalPenDataComponentRegistry;
import lv.id.bonne.animalpen.registries.AnimalPenInteractionRegistry;
import lv.id.bonne.animalpen.registries.AnimalPensItemRegistry;
import lv.id.bonne.animalpen.util.AnimalPenCompoundTags;
import lv.id.bonne.animalpen.util.AnimalPenVariantHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.panda.Panda;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.animal.equine.Variant;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;


/**
 * Builds the debug showcase. Everything is read from loaded registries, tags and interactions, so every
 * version shows all of its own animals without code changes.
 * <p>
 * Layout: rows go south (+Z), cells go east (+X). Each cell has the container, a supply chest east of it,
 * and a sign in front of the chest. The player stands at 0, 0 and walks along the south side of each row.
 */
public class DebugWorldBuilder
{
    public DebugWorldBuilder(ServerLevel level)
    {
        this.level = level;
        // Column 0, 0 is never built on, so the ground height stays the same between build and clear.
        this.groundY = level.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0);
    }


    /**
     * Builds everything and returns where the player should stand.
     */
    public BlockPos build()
    {
        int row = 0;

        for (PenKind kind : PenKind.values())
        {
            this.buildAnimalRow(row++, kind);
        }

        this.buildContainerRows(row);
        row += ROTATIONS.length;
        this.buildDecorationRows(row);
        this.buildStationRow(STATION_ROW);

        return new BlockPos(0, this.groundY, 0);
    }


    /**
     * Position of the container of the animal with given index in {@link #animalsOf(PenKind)}. Animal rows come
     * first, in PenKind order.
     */
    public BlockPos animalPos(PenKind kind, int index)
    {
        return this.cellPos(kind.ordinal(), index);
    }


    /**
     * Position of the station's main block, as the builder places it.
     */
    public BlockPos stationPos(Station station)
    {
        return this.cellPos(STATION_ROW, station.cell());
    }


    /**
     * Free cell after the last station. The advancement scenario places a temporary copper aviary there.
     */
    public BlockPos advancementPos()
    {
        int lastCell = 0;

        for (Station station : Station.values())
        {
            lastCell = Math.max(lastCell, station.cell());
        }

        return this.cellPos(STATION_ROW, lastCell + 1);
    }


    /**
     * Removes everything this builder can place. Pens are emptied first, so breaking them drops nothing, and
     * their variant storage is deleted.
     */
    public void clear()
    {
        for (int x = 0; x <= CLEAR_X; x++)
        {
            for (int z = 0; z <= CLEAR_Z; z++)
            {
                for (int y = this.groundY - 1; y <= this.groundY + CLEAR_HEIGHT; y++)
                {
                    this.clearBlock(new BlockPos(x, y, z), y < this.groundY);
                }
            }
        }

        AABB area = new AABB(0, this.groundY - 1, 0, CLEAR_X + 1, this.groundY + CLEAR_HEIGHT + 1, CLEAR_Z + 1);
        this.level.getEntitiesOfClass(ItemEntity.class, area).forEach(Entity::discard);
    }


    public String summary()
    {
        return this.containers + " containers, " + this.animals + " animal types, " +
            this.problems.size() + " problem(s)";
    }


    public List<String> problems()
    {
        return this.problems;
    }


// ---------------------------------------------------------------------
// Section: Rows
// ---------------------------------------------------------------------


    /**
     * One container per storable animal, with 4 animals, variants and a supply chest.
     */
    private void buildAnimalRow(int row, PenKind kind)
    {
        this.rowLabel(row, kind.id() + " animals");

        List<EntityType<?>> animals = animalsOf(kind);
        int cell = 0;

        for (EntityType<?> type : animals)
        {
            BlockPos pos = this.cellPos(row, cell++);

            this.guarded(BuiltInRegistries.ENTITY_TYPE.getKey(type) + " in " + kind.id(), () ->
            {
                AbstractAnimalPenBlockEntity pen = this.placeContainer(pos, kind.block().defaultBlockState());
                this.fillWithVariants(pen, kind, type, 4);
                this.supplyChest(pos.east(), type, kind);
                this.sign(pos.east().south(), type.getDescription(), Component.literal(kind.id()));
                this.animals++;
            });
        }
    }


    /**
     * Every container block: pens of every wood, aquarium, aviaries and every copper aviary stage. One row per
     * facing, so the same rotation can be compared across all blocks.
     */
    private void buildContainerRows(int firstRow)
    {
        List<Block> blocks = new ArrayList<>();

        AnimalPenBlockRegistry.ANIMAL_PENS.entrySet().stream().
            sorted(Map.Entry.comparingByKey(Comparator.comparing(WoodType::name))).
            forEach(entry -> blocks.add(entry.getValue().get()));
        blocks.add(AnimalPenBlockRegistry.AQUARIUM.get());
        blocks.add(AnimalPenBlockRegistry.AVIARY.get());
        blocks.add(AnimalPenBlockRegistry.GOLD_AVIARY.get());
        AnimalPenBlockRegistry.COPPER_AVIARIES.values().forEach(supplier -> blocks.add(supplier.get()));
        AnimalPenBlockRegistry.WAXED_COPPER_AVIARIES.values().forEach(supplier -> blocks.add(supplier.get()));

        for (int line = 0; line < ROTATIONS.length; line++)
        {
            int row = firstRow + line;
            Direction facing = ROTATIONS[line];

            this.rowLabel(row, "containers facing " + facing.getName());

            int cell = 0;

            for (Block block : blocks)
            {
                BlockPos pos = this.cellPos(row, cell++);

                this.guarded(BuiltInRegistries.BLOCK.getKey(block) + " facing " + facing.getName(), () ->
                {
                    AbstractAnimalPenBlockEntity pen = this.placeContainer(pos, block.defaultBlockState(), facing);
                    PenKind kind = kindOf(pen);
                    EntityType<?> type = representative(kind);

                    if (facing == Direction.SOUTH)
                    {
                        // Variants and supplies only once; other facings show the same animal.
                        this.fillWithVariants(pen, kind, type, 4);
                        this.supplyChest(pos.east(), type, kind);
                    }
                    else
                    {
                        this.fill(pen, PenFixture.createStorage(this.level, kind, type, 4));
                    }

                    this.sign(pos.east().south(), block.getName(), Component.literal(facing.getName()));
                });
            }
        }
    }


    /**
     * One row per container kind with every decoration.
     */
    private void buildDecorationRows(int firstRow)
    {
        int row = firstRow;

        for (PenKind kind : PenKind.values())
        {
            this.rowLabel(row, kind.id() + " decorations");

            // Unplaced block entity, only to read how many decorations this block has.
            BlockState state = kind.block().defaultBlockState();
            int decorations = 0;

            if (kind.block() instanceof EntityBlock entityBlock &&
                entityBlock.newBlockEntity(BlockPos.ZERO, state) instanceof AbstractAnimalPenBlockEntity template)
            {
                decorations = template.getDecorations().size();
            }

            for (int index = 0; index < decorations; index++)
            {
                BlockPos pos = this.cellPos(row, index);
                int decoration = index;

                this.guarded(kind.id() + " decoration " + index, () ->
                {
                    AbstractAnimalPenBlockEntity pen = this.placeContainer(pos, kind.block().defaultBlockState());
                    this.fill(pen, PenFixture.createStorage(this.level, kind, representative(kind), 4));
                    pen.setAndUpdateBlockState(decoration);
                    this.sign(pos.south(), Component.literal("Decoration " + decoration), Component.literal(""));
                });
            }

            row++;
        }
    }


    /**
     * Stations for behaviour that needs real blocks or several steps.
     */
    private void buildStationRow(int row)
    {
        this.rowLabel(row, "test stations");

        for (Station station : Station.values())
        {
            BlockPos pos = this.stationPos(station);

            this.guarded(station.id() + " station", () ->
            {
                switch (station)
                {
                    case HOPPER -> this.hopperStation(pos);
                    case DISPENSER -> this.dispenserStation(pos);
                    case COMPARATOR -> this.comparatorStation(pos);
                    case LOCKED -> this.lockedStation(pos);
                    case PROTECTED -> this.protectedStation(pos);
                    case MAXIMUM -> this.maximumStation(pos);
                    case DYING_SHEEP -> this.dyingSheepStation(pos);
                    case DEPOSIT -> this.depositStation(pos);
                    case CATCH -> this.catchStation(pos);
                    case MOOSHROOM_RED -> this.mooshroomStation(pos, "red");
                    case MOOSHROOM_BROWN -> this.mooshroomStation(pos, "brown");
                    case FIRE_ASPECT -> this.fireAspectStation(pos);
                    case COPPER_AVIARY -> this.copperAviaryStation(pos);
                }
            });
        }
    }


// ---------------------------------------------------------------------
// Section: Stations
// ---------------------------------------------------------------------


    /**
     * Pen on a hopper that feeds a chest. Kill cows until one drops no leather: no error (MERGE_FIXES 5b), and
     * loot and eggs go into the chest.
     */
    private void hopperStation(BlockPos pos)
    {
        this.level.setBlock(pos.below(), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        this.level.setBlock(pos, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN),
            Block.UPDATE_ALL);

        AbstractAnimalPenBlockEntity pen = this.placeContainer(pos.above(), PenKind.PEN.block().defaultBlockState());
        this.fill(pen, PenFixture.createStorage(this.level, PenKind.PEN, EntityTypes.COW, 16));

        this.chestWith(pos.east(), List.of(new ItemStack(Items.IRON_SWORD), new ItemStack(Items.BUCKET, 16)));
        this.sign(pos.east().south(), Component.literal("Kill cows:"), Component.literal("loot into chest"));
    }


    /**
     * Pen fed by a dispenser with a button on top.
     */
    private void dispenserStation(BlockPos pos)
    {
        AbstractAnimalPenBlockEntity pen = this.placeContainer(pos, PenKind.PEN.block().defaultBlockState());
        this.fill(pen, PenFixture.createStorage(this.level, PenKind.PEN, EntityTypes.COW, 4));

        BlockPos dispenserPos = pos.east();
        this.level.setBlock(dispenserPos,
            Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.WEST),
            Block.UPDATE_ALL);

        if (this.level.getBlockEntity(dispenserPos) instanceof Container dispenser)
        {
            dispenser.setItem(0, new ItemStack(Items.WHEAT, 64));
            dispenser.setItem(1, new ItemStack(Items.BUCKET, 16));
        }

        this.level.setBlock(dispenserPos.above(),
            Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.FLOOR),
            Block.UPDATE_ALL);

        this.sign(dispenserPos.south(), Component.literal("Press button:"), Component.literal("feed / milk"));
    }


    /**
     * Comparator reading a pen, followed by a redstone line: lit length shows the signal strength.
     */
    private void comparatorStation(BlockPos pos)
    {
        AbstractAnimalPenBlockEntity pen = this.placeContainer(pos, PenKind.PEN.block().defaultBlockState());
        this.fill(pen, PenFixture.createStorage(this.level, PenKind.PEN, EntityTypes.COW, 4));

        // Comparator input is the block it faces, so facing west reads the pen and outputs east.
        this.level.setBlock(pos.east(),
            Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.WEST),
            Block.UPDATE_ALL);

        // Expected comparator output: now, and after feeding clears the feeding bit while it is on cooldown.
        int before = pen.getRedStoneSignal();
        int after = before & ~feedingBit(EntityTypes.COW);

        // Dust power drops by 1 per block, so the dust at index (signal - 1) is the last one powered. Dust powers
        // the block below it, so a lamp there marks where the signal must end.
        this.signalEndLamp(pos, before);
        this.signalEndLamp(pos, after);

        for (int i = 2; i < 2 + REDSTONE_LINE; i++)
        {
            this.level.setBlock(pos.east(i), Blocks.REDSTONE_WIRE.defaultBlockState(), Block.UPDATE_ALL);
        }

        this.chestWith(pos.north(), List.of(new ItemStack(Items.WHEAT, 64), new ItemStack(Items.BUCKET, 16)));
        this.sign(pos.east().south(),
            Component.literal("Feed only:"),
            Component.literal("lamps " + before + " -> " + after));
    }


    /**
     * Puts a lamp under the dust that is the last one powered by given comparator signal.
     */
    private void signalEndLamp(BlockPos stationPos, int signal)
    {
        if (signal > 0 && signal <= REDSTONE_LINE)
        {
            // Dust starts 2 blocks east of the pen, right after the comparator.
            BlockPos lampPos = stationPos.east(2 + signal - 1).below();
            this.level.setBlock(lampPos, Blocks.REDSTONE_LAMP.defaultBlockState(), Block.UPDATE_ALL);
        }
    }


    /**
     * Returns the redstone bit of the animal's feeding interaction, or 0 if it has none.
     */
    static int feedingBit(EntityType<?> type)
    {
        List<AnimalInteraction> interactions = PenFixture.interactions(type);
        int bit = 0;

        if (interactions != null)
        {
            for (AnimalInteraction interaction : interactions)
            {
                int signal = interaction.redstoneSignal();

                // Same rule as getRedStoneSignal: only signals 1-3 set a bit.
                if (interaction.id().equals("feeding") && signal > 0 && signal < 4)
                {
                    bit = 1 << signal;
                }
            }
        }

        return bit;
    }


    /**
     * Pen locked to someone else: players cannot interact, dispensers are blocked.
     */
    private void lockedStation(BlockPos pos)
    {
        AbstractAnimalPenBlockEntity pen = this.placeContainer(pos, PenKind.PEN.block().defaultBlockState());
        this.fill(pen, PenFixture.createStorage(this.level, PenKind.PEN, EntityTypes.COW, 4));
        pen.setOwner(UUID.nameUUIDFromBytes("animal_pen_debug:stranger".getBytes()));

        this.sign(pos.south(), Component.literal("Locked to"), Component.literal("someone else"));
    }


    /**
     * Pen with 3 of 4 animals protected: only one can be killed or split off.
     */
    private void protectedStation(BlockPos pos)
    {
        AbstractAnimalPenBlockEntity pen = this.placeContainer(pos, PenKind.PEN.block().defaultBlockState());
        this.fill(pen, PenFixture.createStorage(this.level, PenKind.PEN, EntityTypes.COW, 4));
        pen.setProtectedAmount(3);

        this.sign(pos.south(), Component.literal("Protected:"), Component.literal("3 of 4"));
    }


    /**
     * Pen one below the configured maximum, or a big pen when there is no maximum.
     */
    private void maximumStation(BlockPos pos)
    {
        long maximum = AnimalPen.config().getMaximalAnimalCount();
        long amount = maximum > 0 ? maximum - 1 : BIG_PEN;

        AbstractAnimalPenBlockEntity pen = this.placeContainer(pos, PenKind.PEN.block().defaultBlockState());
        this.fill(pen, PenFixture.createStorage(this.level, PenKind.PEN, EntityTypes.COW, amount));

        this.sign(pos.south(),
            Component.literal(maximum > 0 ? "Max - 1: feed" : "No maximum"),
            Component.literal(amount + " cows"));
    }


    /**
     * White and black sheep pens: kill the white, then the black. The black death animation must show a black
     * sheep.
     */
    private void dyingSheepStation(BlockPos pos)
    {
        for (int i = 0; i < 2; i++)
        {
            DyeColor color = i == 0 ? DyeColor.WHITE : DyeColor.BLACK;
            ItemStack storage = PenFixture.createStorage(this.level, PenKind.PEN, EntityTypes.SHEEP, 4);
            PenFixture.editStorage(storage, tag -> tag.getCompoundOrEmpty(AnimalPenCompoundTags.TAG_ANIMAL).
                putByte("Color", (byte) color.getId()));

            AbstractAnimalPenBlockEntity pen =
                this.placeContainer(pos.east(i), PenKind.PEN.block().defaultBlockState());
            this.fill(pen, storage);
        }

        this.sign(pos.south(), Component.literal("Kill white,"), Component.literal("then black"));
    }


    /**
     * Empty pen and a chest of cages: deposit, merge, refuse other animal, split, take out.
     */
    private void depositStation(BlockPos pos)
    {
        this.placeContainer(pos, PenKind.PEN.block().defaultBlockState());

        this.chestWith(pos.east(), List.of(
            PenFixture.createStorage(this.level, PenKind.PEN, EntityTypes.COW, 2),
            PenFixture.createStorage(this.level, PenKind.PEN, EntityTypes.COW, 3),
            PenFixture.createStorage(this.level, PenKind.PEN, EntityTypes.PIG, 1),
            new ItemStack(AnimalPensItemRegistry.ANIMAL_CAGE.get())));

        this.sign(pos.east().south(), Component.literal("Deposit, merge,"), Component.literal("split, take out"));
    }


    /**
     * Mooshroom pen of given type ("red" or "brown") with everything its interactions use. Only brown mooshrooms
     * take flowers and give suspicious stew, so each type gets its own station.
     */
    private void mooshroomStation(BlockPos pos, String mooshroomType)
    {
        AbstractAnimalPenBlockEntity pen = this.placeContainer(pos, PenKind.PEN.block().defaultBlockState());
        this.fill(pen, mooshroomStorage(this.level, mooshroomType, 4));

        this.chestWith(pos.east(), List.of(
            new ItemStack(Items.BUCKET, 16),
            new ItemStack(Items.BOWL, 16),
            new ItemStack(Items.DANDELION, 16),
            new ItemStack(Items.POPPY, 16),
            new ItemStack(Items.WHEAT, 64),
            new ItemStack(Items.IRON_SWORD)));

        this.sign(pos.east().south(), Component.literal(mooshroomType + " mooshroom"), Component.literal(""));
    }


    /**
     * Pen of cows with a Fire Aspect sword: kills must drop cooked beef, plain sword kills raw beef.
     */
    private void fireAspectStation(BlockPos pos)
    {
        AbstractAnimalPenBlockEntity pen = this.placeContainer(pos, PenKind.PEN.block().defaultBlockState());
        this.fill(pen, PenFixture.createStorage(this.level, PenKind.PEN, EntityTypes.COW, 16));

        this.chestWith(pos.east(), List.of(fireAspectSword(this.level), new ItemStack(Items.IRON_SWORD)));
        this.sign(pos.east().south(), Component.literal("Fire aspect:"), Component.literal("cooked beef"));
    }


    private void copperAviaryStation(BlockPos pos)
    {
        this.placeCopperAviaries(pos);

        this.chestWith(pos.east(2), List.of(new ItemStack(Items.HONEYCOMB, 16), new ItemStack(Items.IRON_AXE)));
        this.sign(pos.south(), Component.literal("Copper aviaries:"), Component.literal("wax and scrape"));
    }


    /**
     * Positions of the copper aviary station's aviaries and the facing of each: a 2 by 2 square, so all four
     * rotations stand side by side.
     */
    static Map<BlockPos, Direction> copperAviaries(BlockPos pos)
    {
        Map<BlockPos, Direction> aviaries = new LinkedHashMap<>();
        aviaries.put(pos, Direction.NORTH);
        aviaries.put(pos.east(), Direction.EAST);
        aviaries.put(pos.north(), Direction.SOUTH);
        aviaries.put(pos.north().east(), Direction.WEST);
        return aviaries;
    }


    /**
     * Places (or puts back) the copper aviary station: oxidized aviaries with 3 parrots and their second
     * decoration, so every scraping step and waxing can be tried. Old aviaries are emptied first, so replacing
     * them drops nothing.
     */
    void placeCopperAviaries(BlockPos pos)
    {
        Block oxidized = AnimalPenBlockRegistry.COPPER_AVIARIES.get(WeatheringCopper.WeatherState.OXIDIZED).get();

        copperAviaries(pos).forEach((aviaryPos, facing) ->
        {
            if (this.level.getBlockEntity(aviaryPos) instanceof AbstractAnimalPenBlockEntity old)
            {
                old.getInventory().clearContent();
            }

            this.level.setBlock(aviaryPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);

            AbstractAnimalPenBlockEntity aviary = this.placeContainer(aviaryPos, oxidized.defaultBlockState(), facing);
            this.fill(aviary, PenFixture.createStorage(this.level, PenKind.AVIARY, EntityTypes.PARROT, 3));
            aviary.setAndUpdateBlockState(1);
        });
    }


    /**
     * Iron sword with Fire Aspect II.
     */
    static ItemStack fireAspectSword(Level level)
    {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        PenFixture.enchant(level, sword, Enchantments.FIRE_ASPECT, 2);
        return sword;
    }


    /**
     * Storage item with mooshrooms of given type. The type is the 1.18.2 save key {@code Type}.
     */
    static ItemStack mooshroomStorage(ServerLevel level, String mooshroomType, long amount)
    {
        ItemStack storage = PenFixture.createStorage(level, PenKind.PEN, EntityTypes.MOOSHROOM, amount);
        PenFixture.editStorage(storage,
            tag -> tag.getCompoundOrEmpty(AnimalPenCompoundTags.TAG_ANIMAL).putString("Type", mooshroomType));
        return storage;
    }


    /**
     * Chest with empty storage items and spawn eggs of a few animals per container kind.
     */
    private void catchStation(BlockPos pos)
    {
        List<ItemStack> items = new ArrayList<>();

        for (PenKind kind : PenKind.values())
        {
            items.add(new ItemStack(kind.storageItem()));

            animalsOf(kind).stream().
                limit(SPAWN_EGGS_PER_KIND).
                map(SpawnEggItem::byId).
                flatMap(Optional::stream).
                forEach(egg -> items.add(new ItemStack(egg, 16)));
        }

        this.chestWith(pos, items);
        this.sign(pos.south(), Component.literal("Catch and"), Component.literal("release"));
    }


// ---------------------------------------------------------------------
// Section: Placing
// ---------------------------------------------------------------------


    private AbstractAnimalPenBlockEntity placeContainer(BlockPos pos, BlockState state)
    {
        // South faces the path the player walks along.
        return this.placeContainer(pos, state, Direction.SOUTH);
    }


    private AbstractAnimalPenBlockEntity placeContainer(BlockPos pos, BlockState state, Direction facing)
    {
        BlockState facingState = state.hasProperty(HorizontalDirectionalBlock.FACING) ?
            state.setValue(HorizontalDirectionalBlock.FACING, facing) : state;

        this.level.setBlock(pos, facingState, Block.UPDATE_ALL);

        if (!(this.level.getBlockEntity(pos) instanceof AbstractAnimalPenBlockEntity pen))
        {
            throw new IllegalStateException(state.getBlock() + " has no animal pen block entity");
        }

        this.containers++;
        return pen;
    }


    private void fill(AbstractAnimalPenBlockEntity pen, ItemStack storage)
    {
        PenFixture.fill(pen, storage);
        pen.triggerUpdate();
    }


    /**
     * Fills the pen and stores variants made by spawning the animal like a spawn egg does, so each version
     * gets its own random colours and types without listing them.
     */
    private void fillWithVariants(AbstractAnimalPenBlockEntity pen, PenKind kind, EntityType<?> type, long amount)
    {
        ItemStack storage = PenFixture.createStorage(this.level, kind, type, amount);

        if (storage.isEmpty())
        {
            throw new IllegalStateException("does not create a mob");
        }

        // Variants that spawning never gives (brown mooshroom), or gives only in some biomes or rarely.
        for (CompoundTag patch : knownVariants(this.level, type))
        {
            if (type.create(this.level, EntitySpawnReason.TRIGGERED) instanceof Mob mob)
            {
                try
                {
                    mob.snapTo(pen.getBlockPos(), 0, 0);
                    CompoundTag mobTag = PenFixture.saveEntity(mob);
                    PenFixture.loadEntity(mob, mobTag.merge(patch));
                    AnimalPenVariantHelper.storeAnimalVariant(storage, mob, null, error -> {});
                }
                finally
                {
                    mob.discard();
                }
            }
        }

        for (int i = 0; i < VARIANT_ATTEMPTS; i++)
        {
            if (type.create(this.level, EntitySpawnReason.TRIGGERED) instanceof Mob mob)
            {
                try
                {
                    mob.snapTo(pen.getBlockPos(), 0, 0);
                    mob.finalizeSpawn(this.level,
                        this.level.getCurrentDifficultyAt(pen.getBlockPos()),
                        EntitySpawnReason.SPAWN_ITEM_USE,
                        null);
                    mob.ejectPassengers();
                    AnimalPenVariantHelper.storeAnimalVariant(storage, mob, null, error -> {});
                }
                finally
                {
                    mob.discard();
                }
            }
        }

        this.fill(pen, storage);
    }


    /**
     * Chest with every item the animal's interactions accept, plus its empty storage item and a sword.
     */
    private void supplyChest(BlockPos pos, EntityType<?> type, PenKind kind)
    {
        List<ItemStack> items = new ArrayList<>();
        items.add(new ItemStack(kind.storageItem()));
        items.add(new ItemStack(Items.IRON_SWORD));

        List<AnimalInteraction> interactions = PenFixture.interactions(type);

        if (interactions != null)
        {
            for (AnimalInteraction interaction : interactions)
            {
                for (ItemStackTemplate template : interaction.ingredient().getItems())
                {
                    ItemStack candidate = template.create();

                    if (items.stream().noneMatch(stack -> ItemStack.isSameItemSameComponents(stack, candidate)))
                    {
                        ItemStack stack = candidate.copy();
                        stack.setCount(stack.getMaxStackSize());
                        items.add(stack);
                    }
                }
            }
        }

        this.chestWith(pos, items);
    }


    private void chestWith(BlockPos pos, List<ItemStack> items)
    {
        this.level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);

        if (this.level.getBlockEntity(pos) instanceof Container chest)
        {
            for (int i = 0; i < items.size() && i < chest.getContainerSize(); i++)
            {
                chest.setItem(i, items.get(i));
            }

            if (items.size() > chest.getContainerSize())
            {
                this.problems.add("Chest at " + pos.toShortString() + " is too small for " + items.size() + " items");
            }
        }
    }


    private void sign(BlockPos pos, Component firstLine, Component secondLine)
    {
        // Rotation 0 faces south, towards the path the player walks along.
        this.level.setBlock(pos, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0),
            Block.UPDATE_ALL);

        if (this.level.getBlockEntity(pos) instanceof SignBlockEntity sign)
        {
            sign.updateText(text -> text.asMutable().setLine(0, firstLine).setLine(1, secondLine).asImmutable(),
                SignTextSlot.FRONT);
            sign.setChanged();
            this.level.sendBlockUpdated(pos, sign.getBlockState(), sign.getBlockState(), Block.UPDATE_ALL);
        }
    }


    private void rowLabel(int row, String label)
    {
        this.sign(this.cellPos(row, 0).west(2).south(), Component.literal(label), Component.literal(""));
    }


    private void clearBlock(BlockPos pos, boolean belowGround)
    {
        BlockEntity blockEntity = this.level.getBlockEntity(pos);

        if (blockEntity instanceof AbstractAnimalPenBlockEntity pen)
        {
            StoredMobVariantKey variantKey =
                pen.getInventory().getItem(0).get(AnimalPenDataComponentRegistry.MOB_VARIANT_KEY.get());

            if (variantKey != null)
            {
                IndividualPenStorage.delete(this.level, variantKey.key());
            }

            pen.getInventory().clearContent();
        }
        else
        {
            if (blockEntity instanceof Clearable clearable)
            {
                clearable.clearContent();
            }

        }

        if (belowGround)
        {
            // Only the hopper station chest and comparator lamps go into the ground: put dirt back there.
            if (blockEntity != null || this.level.getBlockState(pos).is(Blocks.REDSTONE_LAMP))
            {
                this.level.setBlock(pos, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        else if (!this.level.getBlockState(pos).isAir())
        {
            this.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }


    private void guarded(String what, Runnable action)
    {
        try
        {
            action.run();
        }
        catch (RuntimeException exception)
        {
            AnimalPen.LOGGER.error("Debug world: {} failed", what, exception);
            this.problems.add(what + ": " + exception);
        }
    }


// ---------------------------------------------------------------------
// Section: Lookups
// ---------------------------------------------------------------------


    private BlockPos cellPos(int row, int cell)
    {
        return new BlockPos(FIRST_X + cell * CELL_WIDTH, this.groundY, FIRST_Z + row * ROW_DEPTH);
    }


    /**
     * Entity types that this container kind can store, sorted by id.
     */
    static List<EntityType<?>> animalsOf(PenKind kind)
    {
        return StreamSupport.stream(BuiltInRegistries.ENTITY_TYPE.spliterator(), false).
            filter(type -> type.builtInRegistryHolder().is(kind.pickableTag())).
            sorted(Comparator.comparing(type -> BuiltInRegistries.ENTITY_TYPE.getKey(type).toString())).
            toList();
    }


    /**
     * A familiar animal for the kind, or its first one.
     */
    private static EntityType<?> representative(PenKind kind)
    {
        EntityType<?> preferred = switch (kind)
        {
            case PEN -> EntityTypes.COW;
            case AQUARIUM -> EntityTypes.TROPICAL_FISH;
            case AVIARY -> EntityTypes.PARROT;
        };

        List<EntityType<?>> animals = animalsOf(kind);

        if (animals.contains(preferred) || animals.isEmpty())
        {
            return preferred;
        }

        return animals.get(0);
    }


    /**
     * NBT patches for every variant of animals whose variants spawning does not cover. Keys are the 1.18.2 save
     * format: check them when merging up, as several moved to registries in later versions.
     */
    private static List<CompoundTag> knownVariants(ServerLevel level, EntityType<?> type)
    {
        List<CompoundTag> variants = new ArrayList<>();

        if (type == EntityTypes.MOOSHROOM)
        {
            for (MushroomCow.Variant mushroomType : MushroomCow.Variant.values())
            {
                variants.add(stringTag("Type", mushroomType.getSerializedName()));
            }
        }
        else if (type == EntityTypes.FOX)
        {
            for (Fox.Variant foxType : Fox.Variant.values())
            {
                variants.add(stringTag("Type", foxType.getSerializedName()));
            }
        }
        else if (type == EntityTypes.SHEEP)
        {
            for (DyeColor color : DyeColor.values())
            {
                CompoundTag tag = new CompoundTag();
                tag.putByte("Color", (byte) color.getId());
                variants.add(tag);
            }
        }
        else if (type == EntityTypes.RABBIT)
        {
            // Includes the killer bunny (99).
            for (Rabbit.Variant rabbitType : Rabbit.Variant.values())
            {
                variants.add(intTag("RabbitType", rabbitType.id()));
            }
        }
        else if (type == EntityTypes.PANDA)
        {
            for (Panda.Gene gene : Panda.Gene.values())
            {
                // Both genes the same, so the gene is shown.
                CompoundTag tag = stringTag("MainGene", gene.getSerializedName());
                tag.putString("HiddenGene", gene.getSerializedName());
                variants.add(tag);
            }
        }
        else if (type == EntityTypes.AXOLOTL)
        {
            for (Axolotl.Variant variant : Axolotl.Variant.values())
            {
                variants.add(intTag("Variant", variant.getId()));
            }
        }
        else if (type == EntityTypes.PARROT)
        {
            for (Parrot.Variant variant : Parrot.Variant.values())
            {
                variants.add(intTag("Variant", variant.getId()));
            }
        }
        else if (type == EntityTypes.LLAMA || type == EntityTypes.TRADER_LLAMA)
        {
            for (Llama.Variant variant : Llama.Variant.values())
            {
                variants.add(intTag("Variant", variant.getId()));
            }
        }
        else if (type == EntityTypes.HORSE)
        {
            // Colours without markings; markings stay random from spawning.
            for (Variant variant : Variant.values())
            {
                variants.add(intTag("Variant", variant.getId()));
            }
        }
        else if (type == EntityTypes.CAT)
        {
            // Cats save their variant as a registry key (since 1.19), not the old CatType number. A datapack registry
            // since 1.21.5, like frog variants.
            registryKeys(variants, level.registryAccess().lookupOrThrow(Registries.CAT_VARIANT));
        }
        else if (type == EntityTypes.FROG)
        {
            // Spawned frogs take their variant from the biome, so the flat debug world gives only one.
            registryKeys(variants, level.registryAccess().lookupOrThrow(Registries.FROG_VARIANT));
        }
        else if (type == EntityTypes.WOLF)
        {
            // Since 1.20.5 wolves take their variant from the biome too. Wolf variants are a datapack registry, so
            // this also lists variants added by datapacks.
            registryKeys(variants, level.registryAccess().lookupOrThrow(Registries.WOLF_VARIANT));
        }

        return variants;
    }


    /**
     * Adds every key of the registry, sorted, as a {@code variant} tag.
     */
    private static void registryKeys(List<CompoundTag> variants, Registry<?> registry)
    {
        registry.registryKeySet().stream().
            map(key -> key.identifier().toString()).
            sorted().
            forEach(id -> variants.add(stringTag("variant", id)));
    }


    private static CompoundTag intTag(String key, int value)
    {
        CompoundTag tag = new CompoundTag();
        tag.putInt(key, value);
        return tag;
    }


    private static CompoundTag stringTag(String key, String value)
    {
        CompoundTag tag = new CompoundTag();
        tag.putString(key, value);
        return tag;
    }


    private static PenKind kindOf(AbstractAnimalPenBlockEntity pen)
    {
        for (PenKind kind : PenKind.values())
        {
            if (pen.validateItemStack(new ItemStack(kind.storageItem())))
            {
                return kind;
            }
        }

        throw new IllegalStateException(pen.getBlockState().getBlock() + " accepts no known storage item");
    }


// ---------------------------------------------------------------------
// Section: Variables
// ---------------------------------------------------------------------


    private static final int FIRST_X = 4;

    private static final int FIRST_Z = 4;

    private static final int CELL_WIDTH = 3;

    private static final int ROW_DEPTH = 5;

    /**
     * Station row comes after animal rows, container rows (one per facing) and decoration rows. The 4 is
     * ROTATIONS.length, written out because ROTATIONS is declared below.
     */
    private static final int STATION_ROW = PenKind.values().length + 4 + PenKind.values().length;

    /**
     * Facings of the container rows, one row each, from north to south.
     */
    private static final Direction[] ROTATIONS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    /**
     * Area cleared before build and by clear. Large enough for a few hundred animals per row.
     */
    private static final int CLEAR_X = 400;

    private static final int CLEAR_Z = 80;

    private static final int CLEAR_HEIGHT = 4;

    /**
     * Spawn attempts per animal. Duplicates are not stored, so this is the most variants one pen gets.
     */
    private static final int VARIANT_ATTEMPTS = 8;

    private static final int REDSTONE_LINE = 15;

    private static final int SPAWN_EGGS_PER_KIND = 5;

    private static final long BIG_PEN = 1000;

    private final ServerLevel level;

    private final int groundY;

    private final List<String> problems = new ArrayList<>();

    private int containers;

    private int animals;
}
