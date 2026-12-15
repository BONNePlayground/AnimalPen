package lv.id.bonne.animalpen.platform.fabric;


import org.jetbrains.annotations.NotNull;
import java.util.List;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.api.AnimalPenAddon;
import lv.id.bonne.animalpen.platform.PlatformHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.SpawnEggItem;


public class PlatformHelperImpl
{
    public static SpawnEggItem getSpawnEgg(EntityType<?> entityType)
    {
        return SpawnEggItem.byId(entityType);
    }


    @NotNull
    public static List<PlatformHelper.Addon> getAddons()
    {
        return FabricLoader.getInstance().
            getEntrypointContainers(AnimalPen.MOD_ID, AnimalPenAddon.class).
            stream().
            map(container -> new PlatformHelper.Addon(
                container.getProvider().getMetadata().getId(),
                container.getEntrypoint())).
            toList();
    }
}
