//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.api;


import org.jetbrains.annotations.Nullable;

import net.minecraft.world.entity.EntityType;


/**
 * Registers client side mob animations and vertical display offsets for mobs in animal pens, aquariums and aviaries.
 * Registering an entity type replaces its built-in animation and offset.
 * <p>
 * The offset is in blocks: positive moves the mob up, negative down. It is applied before the mob is scaled.
 * The animator can be {@code null} to only move the mob and keep its current animation.
 */
public interface AnimalPenClientRegistrar
{
    /**
     * Registers animation for mobs displayed in animal pens.
     *
     * @param entityType Entity type that is animated.
     * @param animator Animation that is applied every time the mob is rendered.
     */
    default void registerPenAnimation(EntityType<?> entityType, MobDisplayAnimator animator)
    {
        this.registerPenAnimation(entityType, animator, 0.0f);
    }


    /**
     * Registers animation and display offset for mobs displayed in animal pens.
     *
     * @param entityType Entity type that is animated.
     * @param animator Animation that is applied every time the mob is rendered, or {@code null}.
     * @param offset Vertical offset of the mob in blocks.
     */
    void registerPenAnimation(EntityType<?> entityType, @Nullable MobDisplayAnimator animator, float offset);


    /**
     * Registers animation for mobs displayed in aquariums.
     *
     * @param entityType Entity type that is animated.
     * @param animator Animation that is applied every time the mob is rendered.
     */
    default void registerAquariumAnimation(EntityType<?> entityType, MobDisplayAnimator animator)
    {
        this.registerAquariumAnimation(entityType, animator, 0.0f);
    }


    /**
     * Registers animation and display offset for mobs displayed in aquariums.
     *
     * @param entityType Entity type that is animated.
     * @param animator Animation that is applied every time the mob is rendered, or {@code null}.
     * @param offset Vertical offset of the mob in blocks.
     */
    void registerAquariumAnimation(EntityType<?> entityType, @Nullable MobDisplayAnimator animator, float offset);


    /**
     * Registers animation for mobs displayed in aviaries.
     *
     * @param entityType Entity type that is animated.
     * @param animator Animation that is applied every time the mob is rendered.
     */
    default void registerAviaryAnimation(EntityType<?> entityType, MobDisplayAnimator animator)
    {
        this.registerAviaryAnimation(entityType, animator, 0.0f);
    }


    /**
     * Registers animation and display offset for mobs displayed in aviaries.
     *
     * @param entityType Entity type that is animated.
     * @param animator Animation that is applied every time the mob is rendered, or {@code null}.
     * @param offset Vertical offset of the mob in blocks.
     */
    void registerAviaryAnimation(EntityType<?> entityType, @Nullable MobDisplayAnimator animator, float offset);
}
