package org.bukkit.entity;

/** Paper 1.21.1 Frog. */
public interface Frog extends Animals {

    @org.jetbrains.annotations.Nullable
    Entity getTongueTarget();

    void setTongueTarget(@org.jetbrains.annotations.Nullable Entity target);

    @org.jetbrains.annotations.NotNull
    Variant getVariant();

    void setVariant(@org.jetbrains.annotations.NotNull Variant variant);

    /** Paper Frog.Variant: 레지스트리 값(키마다 한 객체). 상수는 FROG_VARIANT 에서 찾는다. */
    interface Variant extends org.bukkit.util.OldEnum<Variant>, org.bukkit.Keyed {

        Variant TEMPERATE = getVariant("temperate");
        Variant WARM = getVariant("warm");
        Variant COLD = getVariant("cold");

        private static Variant getVariant(String key) {
            return org.bukkit.Registry.FROG_VARIANT.getOrThrow(org.bukkit.NamespacedKey.minecraft(key));
        }

        /** 옛 열거형 이름으로 찾기(Paper — 소문자 키로 읽는다). */
        @Deprecated(since = "1.21", forRemoval = true)
        static Variant valueOf(String name) {
            Variant variant = org.bukkit.Registry.FROG_VARIANT.get(org.bukkit.NamespacedKey.fromString(name.toLowerCase(java.util.Locale.ROOT)));
            com.google.common.base.Preconditions.checkArgument(variant != null, "No frog variant found with the name %s", name);
            return variant;
        }

        /** 모든 값(레지스트리 순서). */
        @Deprecated(since = "1.21", forRemoval = true)
        static Variant[] values() {
            return com.google.common.collect.Lists.newArrayList(org.bukkit.Registry.FROG_VARIANT).toArray(new Variant[0]);
        }
    }
}
