package lv.id.bonne.animalpen.processing.executor;


import lv.id.bonne.animalpen.interaction.ingredient.CustomIngredient;
import lv.id.bonne.animalpen.interaction.model.AnimalInteraction;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;


/**
 * This interface allows easier managing of interactions
 */
public interface AnimalInteractionExecutor
{
    /**
     * Counts items that are the same as given item and match interaction ingredient.
     */
    int countAvailable(ItemStack item, CustomIngredient ingredient);


    /**
     * Consumes items that are the same as given item and match interaction ingredient.
     */
    void consume(ItemStack item, int amount, CustomIngredient ingredient);


    /**
     * This method checks if stack can be consumed instead of given item.
     */
    static boolean matches(ItemStack stack, ItemStack item, CustomIngredient ingredient)
    {
        return ItemStack.isSameItem(stack, item) && ingredient.test(stack);
    }


    void drop(ItemStack item);


    void damageItem(ItemStack item, int amount);


    ItemStack giveFirst(ItemStack consumedItem, ItemStack lootItem);


    boolean triggerFunctions(AnimalInteraction interaction,
        ItemStack consumedItem,
        int consumedAmount,
        Mob animal,
        CompoundTag mobNBT,
        BlockPos blockPos);


    void triggerItemUse(Mob animal, ItemStack itemInHand, int consumedAmount);
}