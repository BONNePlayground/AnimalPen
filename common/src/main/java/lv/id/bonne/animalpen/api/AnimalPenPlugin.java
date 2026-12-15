//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.api;


import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;


/**
 * Marks an {@link AnimalPenAddon} implementation on NeoForge, so Animal Pen can find it.
 * Fabric uses the {@code "animal_pen"} entrypoint instead.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface AnimalPenPlugin
{
}
