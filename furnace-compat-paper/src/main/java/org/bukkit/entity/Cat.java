package org.bukkit.entity;

/** Paper 1.21.1 Cat — 무늬 종류·목걸이 색·눕기·고개. */
public interface Cat extends Tameable, Sittable, io.papermc.paper.entity.CollarColorable {

    Type getCatType();

    void setCatType(Type type);

    @Override
    org.bukkit.DyeColor getCollarColor();

    @Override
    void setCollarColor(org.bukkit.DyeColor color);

    void setLyingDown(boolean lyingDown);

    boolean isLyingDown();

    void setHeadUp(boolean headUp);

    boolean isHeadUp();

    /** Paper Cat.Type: 레지스트리 값(키마다 한 객체). 상수는 CAT_VARIANT 에서 찾는다. */
    interface Type extends org.bukkit.util.OldEnum<Type>, org.bukkit.Keyed {

        Type TABBY = getType("tabby");
        Type BLACK = getType("black");
        Type RED = getType("red");
        Type SIAMESE = getType("siamese");
        Type BRITISH_SHORTHAIR = getType("british_shorthair");
        Type CALICO = getType("calico");
        Type PERSIAN = getType("persian");
        Type RAGDOLL = getType("ragdoll");
        Type WHITE = getType("white");
        Type JELLIE = getType("jellie");
        Type ALL_BLACK = getType("all_black");

        private static Type getType(String key) {
            return org.bukkit.Registry.CAT_VARIANT.getOrThrow(org.bukkit.NamespacedKey.minecraft(key));
        }

        /** 옛 열거형 이름으로 찾기(Paper — 소문자 키로 읽는다). */
        @Deprecated(since = "1.21")
        static Type valueOf(String name) {
            Type v = org.bukkit.Registry.CAT_VARIANT.get(org.bukkit.NamespacedKey.fromString(name.toLowerCase(java.util.Locale.ROOT)));
            com.google.common.base.Preconditions.checkArgument(v != null, "No cat type found with the name %s", name);
            return v;
        }

        /** 모든 값(레지스트리 순서). */
        @Deprecated(since = "1.21")
        static Type[] values() {
            java.util.List<Type> all = new java.util.ArrayList<>();
            for (Type v : org.bukkit.Registry.CAT_VARIANT) all.add(v);
            return all.toArray(new Type[0]);
        }
    }
}
