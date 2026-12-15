package lv.id.bonne.animalpen.platform.neoforge;


import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.objectweb.asm.Type;

import lv.id.bonne.animalpen.api.AnimalPenAddon;
import lv.id.bonne.animalpen.api.AnimalPenPlugin;
import lv.id.bonne.animalpen.platform.services.IPlatformHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.ModFileScanData;
import net.neoforged.neoforge.common.util.FakePlayer;


public class PlatformHelperImpl implements IPlatformHelper
{

    @Override
    public <T extends BlockEntity> BlockEntityType<T> createBlockEntity(BlockEntityType.BlockEntitySupplier<? extends T> blockEntityFactory,
        Block... blocks)
    {
        return new BlockEntityType<>(blockEntityFactory, blocks);
    }


    @Override
    public <T extends ItemLike> CreativeModeTab createCreativeTab(Component title,
        Supplier<ItemStack> icon,
        List<T> itemStacks)
    {
        return CreativeModeTab.builder()
            .title(title)
            .icon(icon)
            .displayItems((par, output) ->
            {
                for (ItemLike itemStack : itemStacks)
                {
                    output.accept(itemStack);
                }
            })
            .build();
    }


    @Override
    public boolean isModLoaded(String modId)
    {

        return ModList.get().isLoaded(modId);
    }


    @Override
    public boolean isFake(Player player)
    {
        return player instanceof FakePlayer;
    }


    @Override
    public List<Addon> getAddons()
    {
        Type pluginType = Type.getType(AnimalPenPlugin.class);
        List<Addon> addons = new ArrayList<>();

        for (ModFileScanData scanData : ModList.get().getAllScanData())
        {
            for (ModFileScanData.AnnotationData annotation : scanData.getAnnotations())
            {
                if (pluginType.equals(annotation.annotationType()))
                {
                    String modId = scanData.getIModInfoData().get(0).getMods().get(0).getModId();
                    addons.add(new Addon(modId, createAddon(annotation.clazz().getClassName())));
                }
            }
        }

        return addons;
    }


    private static AnimalPenAddon createAddon(String className)
    {
        try
        {
            return Class.forName(className).
                asSubclass(AnimalPenAddon.class).
                getDeclaredConstructor().
                newInstance();
        }
        catch (ReflectiveOperationException | ClassCastException exception)
        {
            throw new IllegalStateException("Failed to create Animal Pen addon " + className, exception);
        }
    }
}
