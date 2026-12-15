package lv.id.bonne.animalpen;


import com.mojang.logging.LogUtils;
import org.slf4j.Logger;
import java.util.List;

import lv.id.bonne.animalpen.config.Configuration;
import lv.id.bonne.animalpen.config.ConfigurationManager;
import lv.id.bonne.animalpen.platform.Services;
import lv.id.bonne.animalpen.platform.services.IPlatformHelper;
import lv.id.bonne.animalpen.registries.*;
import net.minecraft.resources.Identifier;


public final class AnimalPen
{
    public static void init()
    {
        // Write common init code here.
        AnimalPenRegistry.register();
        AnimalPenDataComponentRegistry.register();
        AnimalPenBlockRegistry.register();
        AnimalPensItemRegistry.register();
        AnimalPenTileEntityRegistry.register();
        AnimalPenFunctionRegistry.register();
        AnimalPenCriteriaTriggersRegistry.register();
        AnimalPensCreativeTabRegistry.register();

        AnimalPen.CONFIG_MANAGER.readConfig();
    }


    public static Configuration config()
    {
        return CONFIG_MANAGER.getConfiguration();
    }


    public static void sendDebug(String message)
    {
        if (AnimalPen.config().isDebug())
        {
            AnimalPen.LOGGER.debug(message);
        }
    }


    public static Identifier resourceOf(String key)
    {
        return Identifier.tryBuild(AnimalPen.MOD_ID, key);
    }


    /**
     * Returns addons from other mods. They are searched once, so every call returns the same instances.
     *
     * @return List of addons with the id of the mod that owns them.
     */
    public static List<IPlatformHelper.Addon> getAddons()
    {
        if (addons == null)
        {
            addons = Services.PLATFORM.getAddons();
        }

        return addons;
    }


    /**
     * Addons from other mods. Filled on first {@link #getAddons()} call.
     */
    private static List<IPlatformHelper.Addon> addons;

    public static final String MOD_ID = "animal_pen";

    public static final Logger LOGGER = LogUtils.getLogger();

    public static final ConfigurationManager CONFIG_MANAGER = new ConfigurationManager();
}
