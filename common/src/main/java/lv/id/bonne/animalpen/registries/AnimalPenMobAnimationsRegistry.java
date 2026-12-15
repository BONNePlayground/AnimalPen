//
// Created by BONNe
// Copyright - 2025
//


package lv.id.bonne.animalpen.registries;


import java.util.HashMap;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

import lv.id.bonne.animalpen.AnimalPen;
import lv.id.bonne.animalpen.api.AnimalPenClientRegistrar;
import lv.id.bonne.animalpen.api.MobDisplayAnimator;
import lv.id.bonne.animalpen.platform.services.IPlatformHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.animal.turtle.Turtle;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.frog.Frog;


/**
 * This class makes new entity rendering registry that allows to define how entity movement
 * should be rendered. This is client-side only thing that is needed to correctly display
 * entity movement, especially in aquarium and aviary.
 */
public class AnimalPenMobAnimationsRegistry
{
    public static void init()
    {
        // Render default renderers

        // Squids have custom animation that depends on body rotation and tentacle angles/movement etc.
        MobDisplayAnimator squidAnimation = mob ->
        {
            if (mob instanceof Squid squid)
            {
                squid.xBodyRotO = squid.xBodyRot;

                if (squid.oldTentacleMovement == 0)
                {
                    // squid tentacle speed is private. Abuse oldTentacleMovement for replacing it.
                    squid.oldTentacleMovement = 1.0F / (squid.getRandom().nextFloat() + 1.0F) * 0.2F;
                }

                squid.tentacleMovement += squid.oldTentacleMovement;

                if (squid.tentacleMovement > (Math.PI * 2D))
                {
                    squid.tentacleMovement -= ((float) Math.PI) * 2F;

                    if (squid.getRandom().nextInt(10) == 0)
                    {
                        squid.oldTentacleMovement = 1.0F / (squid.getRandom().nextFloat() + 1.0F) * 0.2F;
                    }
                }

                squid.oldTentacleAngle = squid.tentacleAngle;
                squid.tentacleAngle = Mth.abs(Mth.sin(squid.tentacleMovement)) * (float)Math.PI * 0.25F;
                squid.xBodyRot = -45.0F + Mth.sin(squid.tickCount * 0.1F) * 2.0F;
            }
        };

        AQUARIUM_ANIMATIONS.put(EntityTypes.SQUID, squidAnimation);
        AQUARIUM_ANIMATIONS.put(EntityTypes.GLOW_SQUID, squidAnimation);

        AQUARIUM_ANIMATIONS.put(EntityTypes.FROG, mob ->
        {
            if (mob instanceof Frog frog)
            {
                frog.walkAnimation.update(0.6f, 0.4f, 1.0F);
            }
        });

        AQUARIUM_ANIMATIONS.put(EntityTypes.TURTLE, mob ->
        {
            if (mob instanceof Turtle turtle)
            {
                turtle.walkAnimation.update(0.6f, 0.4f, 1.0F);
            }
        });

        AQUARIUM_ANIMATIONS.put(EntityTypes.AXOLOTL, mob ->
        {
            if (mob instanceof Axolotl axolotl)
            {
                axolotl.inWaterAnimator.tick(true);
                axolotl.movingAnimator.tick(true);
            }
        });

        // Parrots also have some animation requirements
        AVIARY_ANIMATIONS.put(EntityTypes.PARROT, mob ->
        {
            if (mob instanceof Parrot parrot)
            {
                parrot.oFlap = parrot.flap;
                parrot.oFlapSpeed = parrot.flapSpeed;

                parrot.flapSpeed += (float) 4 * 0.3F;
                parrot.flapSpeed = Math.clamp(parrot.flapSpeed, 0.0F, 1.0F);

                parrot.flap += 1.8f;
            }
        });

        AVIARY_ANIMATIONS.put(EntityTypes.BAT, mob ->
        {
            if (mob instanceof Bat bat)
            {
                bat.flyAnimationState.startIfStopped(bat.tickCount);
            }
        });

        // Register animations from addons.
        for (IPlatformHelper.Addon addon : AnimalPen.getAddons())
        {
            addon.addon().registerClient(new AnimalPenClientRegistrar()
            {
                @Override
                public void registerPenAnimation(EntityType<?> entityType,
                    @Nullable MobDisplayAnimator animator,
                    float offset)
                {
                    register(ANIMAL_PEN_ANIMATIONS, ANIMAL_PEN_OFFSETS, entityType, animator, offset);
                }


                @Override
                public void registerAquariumAnimation(EntityType<?> entityType,
                    @Nullable MobDisplayAnimator animator,
                    float offset)
                {
                    register(AQUARIUM_ANIMATIONS, AQUARIUM_OFFSETS, entityType, animator, offset);
                }


                @Override
                public void registerAviaryAnimation(EntityType<?> entityType,
                    @Nullable MobDisplayAnimator animator,
                    float offset)
                {
                    register(AVIARY_ANIMATIONS, AVIARY_OFFSETS, entityType, animator, offset);
                }
            });
        }
    }


    /**
     * Stores animation and offset for an entity type. A {@code null} animator keeps the current animation.
     *
     * @param animations Animation map of the container.
     * @param offsets Offset map of the container.
     * @param entityType Entity type that is animated.
     * @param animator Animation, or {@code null}.
     * @param offset Vertical offset of the mob in blocks.
     */
    private static void register(Map<EntityType<?>, MobDisplayAnimator> animations,
        Map<EntityType<?>, Float> offsets,
        EntityType<?> entityType,
        @Nullable MobDisplayAnimator animator,
        float offset)
    {
        if (animator != null)
        {
            animations.put(entityType, animator);
        }

        offsets.put(entityType, offset);
    }


    /**
     * The mob animation for Animal Pens
     */
    public static final Map<EntityType<?>, MobDisplayAnimator> ANIMAL_PEN_ANIMATIONS = new HashMap<>();

    /**
     * The mob animation for Aquariums
     */
    public static final Map<EntityType<?>, MobDisplayAnimator> AQUARIUM_ANIMATIONS = new HashMap<>();

    /**
     * The mob animations for Aviary
     */
    public static final Map<EntityType<?>, MobDisplayAnimator> AVIARY_ANIMATIONS = new HashMap<>();

    /**
     * The mob vertical display offsets for Animal Pens
     */
    public static final Map<EntityType<?>, Float> ANIMAL_PEN_OFFSETS = new HashMap<>();

    /**
     * The mob vertical display offsets for Aquariums
     */
    public static final Map<EntityType<?>, Float> AQUARIUM_OFFSETS = new HashMap<>();

    /**
     * The mob vertical display offsets for Aviary
     */
    public static final Map<EntityType<?>, Float> AVIARY_OFFSETS = new HashMap<>();
}
