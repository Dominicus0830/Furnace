package org.bukkit.entity;

public interface Chicken extends Animals {

    int getEggLayTime();

    void setEggLayTime(int eggLayTime);

    boolean isChickenJockey();

    void setIsChickenJockey(boolean isChickenJockey);

    /** Paper 1.21.5 닭 기후 변종. */
    @org.jetbrains.annotations.NotNull Variant getVariant();

    void setVariant(@org.jetbrains.annotations.NotNull Variant variant);

    interface Variant extends org.bukkit.Keyed {

        Variant COLD = getVariant("cold");
        Variant TEMPERATE = getVariant("temperate");
        Variant WARM = getVariant("warm");

        private static Variant getVariant(String key) {
            return org.bukkit.Registry.CHICKEN_VARIANT.getOrThrow(org.bukkit.NamespacedKey.minecraft(key));
        }
    }
}
