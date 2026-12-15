//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.api;


/**
 * Entry point for mods that extend Animal Pen with their own animal pens, aquariums, aviaries and mob animations.
 * <p>
 * Animal Pen finds addons while it registers its own blocks, so mod load order does not matter:
 * <ul>
 *     <li>Fabric: add the class to the {@code "animal_pen"} entrypoint in {@code fabric.mod.json}.</li>
 *     <li>NeoForge: annotate the class with {@link AnimalPenPlugin}.</li>
 * </ul>
 * The class needs a public constructor without arguments.
 * <p>
 * Animal Pen registers only the blocks and their items. The addon must ship the block state, block model,
 * item model, language entry, loot table and recipe for every block it adds, and add the blocks to the
 * {@code animal_pen:animal_pens}, {@code animal_pen:aquariums} or {@code animal_pen:aviaries} block tag.
 * Pens and aviaries also go into the item tag with the same name.
 */
public interface AnimalPenAddon
{
    /**
     * Called once on both client and server while Animal Pen registers its blocks.
     *
     * @param registrar Registrar that adds new animal pens, aquariums and aviaries.
     */
    default void register(AnimalPenRegistrar registrar)
    {
    }


    /**
     * Called once on the client after Animal Pen registers its built-in mob animations.
     * Only client classes may be used here.
     *
     * @param registrar Registrar that adds mob animations.
     */
    default void registerClient(AnimalPenClientRegistrar registrar)
    {
    }
}
