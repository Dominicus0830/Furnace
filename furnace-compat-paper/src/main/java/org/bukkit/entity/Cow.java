// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.entity;

/** Paper 1.21.1 Cow 의 형(종류 가르기용). 메서드는 아직 없다. */
public interface Cow extends AbstractCow {

    /** Paper 1.21.5 소 기후 변종. */
    @org.jetbrains.annotations.NotNull Variant getVariant();

    void setVariant(@org.jetbrains.annotations.NotNull Variant variant);

    interface Variant extends org.bukkit.Keyed {

        Variant COLD = getVariant("cold");
        Variant TEMPERATE = getVariant("temperate");
        Variant WARM = getVariant("warm");

        private static Variant getVariant(String key) {
            return org.bukkit.Registry.COW_VARIANT.getOrThrow(org.bukkit.NamespacedKey.minecraft(key));
        }
    }
}
