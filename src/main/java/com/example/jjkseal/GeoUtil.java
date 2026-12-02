package com.example.jjkseal;

import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;

public final class GeoUtil {
    /** Анимации idle / walk / attack по имени модели. */
    public static <E extends LivingEntity & GeoEntity> AnimationController<E> controller(E entity, String model) {
        return new AnimationController<>(entity, "main", 4, state -> {
            if (entity.swinging) return state.setAndContinue(RawAnimation.begin().thenPlay("animation." + model + ".attack"));
            if (state.isMoving()) return state.setAndContinue(RawAnimation.begin().thenLoop("animation." + model + ".walk"));
            return state.setAndContinue(RawAnimation.begin().thenLoop("animation." + model + ".idle"));
        });
    }
}
