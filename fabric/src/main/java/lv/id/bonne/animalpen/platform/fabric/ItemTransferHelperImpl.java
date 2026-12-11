package lv.id.bonne.animalpen.platform.fabric;


import lv.id.bonne.animalpen.platform.services.IItemTransferHelper;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;


public class ItemTransferHelperImpl implements IItemTransferHelper
{
    @Override
    public boolean canInsert(Level level, BlockPos pos, Direction side, ItemStack stack)
    {
        if (stack.isEmpty())
        {
            // ItemVariant of an empty stack is blank, and Transfer API throws on blank variants.
            return false;
        }

        // Check Fabric Transfer API
        Storage<ItemVariant> storage = ItemStorage.SIDED.find(level, pos, side);

        if (storage == null)
        {
            return false;
        }

        try (Transaction transaction = Transaction.openOuter())
        {
            long inserted = StorageUtil.simulateInsert(storage, ItemVariant.of(stack), stack.getCount(), transaction);
            return inserted > 0;
        }
    }


    @Override
    public ItemStack insert(Level level, BlockPos pos, Direction side, ItemStack stack)
    {
        if (stack.isEmpty())
        {
            return ItemStack.EMPTY;
        }

        // Handle Fabric Transfer API
        Storage<ItemVariant> storage = ItemStorage.SIDED.find(level, pos, side);

        if (storage == null)
        {
            return stack;
        }

        ItemVariant variant = ItemVariant.of(stack);
        ItemStack remaining = stack.copy();

        try (Transaction transaction = Transaction.openOuter())
        {
            long inserted = StorageUtil.tryInsertStacking(storage, variant, remaining.getCount(), transaction);

            if (inserted > 0)
            {
                remaining.shrink((int) inserted);
                transaction.commit();
            }
        }

        return remaining;
    }
}