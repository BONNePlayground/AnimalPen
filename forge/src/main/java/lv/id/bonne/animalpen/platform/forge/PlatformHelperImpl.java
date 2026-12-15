package lv.id.bonne.animalpen.platform.forge;


import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.objectweb.asm.Type;

import lv.id.bonne.animalpen.api.AnimalPenAddon;
import lv.id.bonne.animalpen.api.AnimalPenPlugin;
import lv.id.bonne.animalpen.platform.PlatformHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.ModFileScanData;


public class PlatformHelperImpl
{
    public static SpawnEggItem getSpawnEgg(EntityType<?> entityType)
    {
        return ForgeSpawnEggItem.fromEntityType(entityType);
    }


    @NotNull
    public static List<PlatformHelper.Addon> getAddons()
    {
        Type pluginType = Type.getType(AnimalPenPlugin.class);
        List<PlatformHelper.Addon> addons = new ArrayList<>();

        for (ModFileScanData scanData : ModList.get().getAllScanData())
        {
            for (ModFileScanData.AnnotationData annotation : scanData.getAnnotations())
            {
                if (pluginType.equals(annotation.annotationType()))
                {
                    String modId = scanData.getIModInfoData().get(0).getMods().get(0).getModId();
                    addons.add(new PlatformHelper.Addon(modId, createAddon(annotation.clazz().getClassName())));
                }
            }
        }

        return addons;
    }


    @NotNull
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
