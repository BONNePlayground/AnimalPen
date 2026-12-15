//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.api;


import net.minecraft.world.entity.Mob;


/**
 * Changes mob animation properties while the mob is displayed in an animal pen, aquarium or aviary.
 */
public interface MobDisplayAnimator
{
    /**
     * This method is triggered when entity is animated in tile entity renderer on client side.
     * @param mob The mob that is rendered.
     */
    void animate(Mob mob);
}
