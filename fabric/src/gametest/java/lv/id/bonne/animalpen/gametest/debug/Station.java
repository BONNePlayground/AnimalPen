//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.debug;


import java.util.Locale;


/**
 * Test stations of the debug world and their cell in the station row. Both the builder and the scenario runner
 * use these cells, so they always agree where a station is.
 */
public enum Station
{
    HOPPER(0),
    DISPENSER(1),
    /**
     * Comparator station's redstone line takes the cells after it, up to cell 8.
     */
    COMPARATOR(2),
    LOCKED(9),
    PROTECTED(10),
    MAXIMUM(11),
    /**
     * Two pens: white sheep in the cell, black sheep one block east.
     */
    DYING_SHEEP(12),
    DEPOSIT(13),
    CATCH(14),
    MOOSHROOM_RED(15),
    MOOSHROOM_BROWN(16),
    FIRE_ASPECT(17),
    /**
     * Four copper aviaries, one per facing, in a 2 by 2 square; chest with honeycomb and an axe two blocks east.
     */
    COPPER_AVIARY(18);


    Station(int cell)
    {
        this.cell = cell;
    }


    public int cell()
    {
        return this.cell;
    }


    /**
     * Name used in commands, for example {@code mooshroom_red}.
     */
    public String id()
    {
        return this.name().toLowerCase(Locale.ROOT);
    }


    private final int cell;
}
