package net.minecraft.world.entity.animal.frog;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/** 개구리 변종의 키(바닐라 FrogVariants — 값은 데이터 팩에 있다). */
public interface FrogVariants {
    ResourceKey<FrogVariant> TEMPERATE = createKey("temperate");
    ResourceKey<FrogVariant> WARM = createKey("warm");
    ResourceKey<FrogVariant> COLD = createKey("cold");

    private static ResourceKey<FrogVariant> createKey(String name) {
        return ResourceKey.create(Registries.FROG_VARIANT, ResourceLocation.withDefaultNamespace(name));
    }
}
