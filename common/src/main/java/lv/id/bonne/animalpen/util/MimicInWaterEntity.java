//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.util;


/**
 * Implemented on Entity via mixin. Allows displayed entities to be rendered as if they are in water.
 * Replaces the removed {@code Entity#wasTouchingWater} field.
 */
public interface MimicInWaterEntity
{
    void animalPen$setInWater(boolean value);
}
