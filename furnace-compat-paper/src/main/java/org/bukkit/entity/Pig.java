package org.bukkit.entity;

/** 돼지. 안장 메서드는 아직 없다(Steerable). */
public interface Pig extends Steerable, Vehicle {

    /** Paper 1.21.5 돼지 기후 변종. */
    @org.jetbrains.annotations.NotNull Variant getVariant();

    void setVariant(@org.jetbrains.annotations.NotNull Variant variant);

    interface Variant extends org.bukkit.Keyed {

        Variant COLD = getVariant("cold");
        Variant TEMPERATE = getVariant("temperate");
        Variant WARM = getVariant("warm");

        private static Variant getVariant(String key) {
            return org.bukkit.Registry.PIG_VARIANT.getOrThrow(org.bukkit.NamespacedKey.minecraft(key));
        }
    }
}
