//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.util;


import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.data.DataProvider;


public class DataOrderInjection
{
    public static void injectCustomOrder()
    {
        Object2IntOpenHashMap<String> map =
            (Object2IntOpenHashMap<String>) DataProvider.FIXED_ORDER_FIELDS;

        map.put("id", 2);
        map.put("items", 3);
        map.put("conditions", 4);
        map.put("requirements", 5);
        map.put("even_entity_count", 6);
        map.put("consumer", 7);
        map.put("loot", 8);
        map.put("cooldown", 9);
        map.put("run_functions", 10);
        map.put("finish_functions", 11);
        map.put("text_lines", 12);
        map.put("sound", 13);
        map.put("redstone_signal", 14);
        map.put("ordering", 15);
        map.put("entity", 16);
        map.put("required_mods", 17);
        map.put("interactions", 18);
        map.put("key", 19);
        map.put("operator", 20);
        map.put("value", 21);
        map.put("drop_limit", 22);
        map.put("per_entity", 23);
        map.put("min", 24);
        map.put("max", 25);
        map.put("base", 26);
        map.put("delta", 27);
        map.put("limit", 28);
        map.put("short_text", 29);
        map.put("long_text", 30);
        map.put("main_item", 31);
        map.put("result_item", 32);
        map.put("visibility", 33);
        map.put("parameters", 34);
    }


    public static void removeCustomOrder()
    {
        Object2IntOpenHashMap<String> map =
            (Object2IntOpenHashMap<String>) DataProvider.FIXED_ORDER_FIELDS;

        map.remove("id", 2);
        map.remove("items", 3);
        map.remove("conditions", 4);
        map.remove("requirements", 5);
        map.remove("even_entity_count", 6);
        map.remove("consumer", 7);
        map.remove("loot", 8);
        map.remove("cooldown", 9);
        map.remove("run_functions", 10);
        map.remove("finish_functions", 11);
        map.remove("text_lines", 12);
        map.remove("sound", 13);
        map.remove("redstone_signal", 14);
        map.remove("ordering", 15);
        map.remove("entity", 16);
        map.remove("required_mods", 17);
        map.remove("interactions", 18);
        map.remove("key", 19);
        map.remove("operator", 20);
        map.remove("value", 21);
        map.remove("drop_limit", 22);
        map.remove("per_entity", 23);
        map.remove("min", 24);
        map.remove("max", 25);
        map.remove("base", 26);
        map.remove("delta", 27);
        map.remove("limit", 28);
        map.remove("short_text", 29);
        map.remove("long_text", 30);
        map.remove("main_item", 31);
        map.remove("result_item", 32);
        map.remove("visibility", 33);
        map.remove("parameters", 34);
    }
}
