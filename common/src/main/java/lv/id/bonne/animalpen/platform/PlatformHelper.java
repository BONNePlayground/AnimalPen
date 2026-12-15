package lv.id.bonne.animalpen.platform;


import java.util.List;

import dev.architectury.injectables.annotations.ExpectPlatform;
import lv.id.bonne.animalpen.api.AnimalPenAddon;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.SpawnEggItem;


public class PlatformHelper
{
    @ExpectPlatform
    public static SpawnEggItem getSpawnEgg(EntityType<?> entityType)
    {
        throw new AssertionError();
    }


    /**
     * Finds all Animal Pen addons from other mods.
     *
     * @return List of addons with the id of the mod that owns them.
     */
    @ExpectPlatform
    public static List<Addon> getAddons()
    {
        throw new AssertionError();
    }


    /**
     * Addon with the id of the mod that owns it.
     *
     * @param modId Id of the mod that owns the addon.
     * @param addon The addon.
     */
    public record Addon(String modId, AnimalPenAddon addon)
    {
    }
}
