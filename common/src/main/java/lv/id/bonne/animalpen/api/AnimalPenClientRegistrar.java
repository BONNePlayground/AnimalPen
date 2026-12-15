//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.api;


import net.minecraft.world.entity.EntityType;


/**
 * Registers client side mob animations for mobs displayed in animal pens, aquariums and aviaries.
 * An animation registered for an entity type replaces the built-in one.
 */
public interface AnimalPenClientRegistrar
{
    /**
     * Registers animation for mobs displayed in animal pens.
     *
     * @param entityType Entity type that is animated.
     * @param animator Animation that is applied every time the mob is rendered.
     */
    void registerPenAnimation(EntityType<?> entityType, MobDisplayAnimator animator);


    /**
     * Registers animation for mobs displayed in aquariums.
     *
     * @param entityType Entity type that is animated.
     * @param animator Animation that is applied every time the mob is rendered.
     */
    void registerAquariumAnimation(EntityType<?> entityType, MobDisplayAnimator animator);


    /**
     * Registers animation for mobs displayed in aviaries.
     *
     * @param entityType Entity type that is animated.
     * @param animator Animation that is applied every time the mob is rendered.
     */
    void registerAviaryAnimation(EntityType<?> entityType, MobDisplayAnimator animator);
}
