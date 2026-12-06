package org.bukkit.entity;

/** Paper 1.21.1 Wolf — 화남·목걸이·젖음·꼬리 각도·관심·변종. */
public interface Wolf extends Tameable, Sittable, io.papermc.paper.entity.CollarColorable {

    boolean isAngry();

    void setAngry(boolean angry);

    @Override
    org.bukkit.DyeColor getCollarColor();

    @Override
    void setCollarColor(org.bukkit.DyeColor color);

    boolean isWet();

    float getTailAngle();

    boolean isInterested();

    void setInterested(boolean interested);

    Variant getVariant();

    void setVariant(Variant variant);

    /** Paper Wolf.Variant: 데이터 팩 레지스트리 값(키마다 한 객체). */
    interface Variant extends org.bukkit.Keyed {

        Variant PALE = getVariant("pale");
        Variant SPOTTED = getVariant("spotted");
        Variant SNOWY = getVariant("snowy");
        Variant BLACK = getVariant("black");
        Variant ASHEN = getVariant("ashen");
        Variant RUSTY = getVariant("rusty");
        Variant WOODS = getVariant("woods");
        Variant CHESTNUT = getVariant("chestnut");
        Variant STRIPED = getVariant("striped");

        private static Variant getVariant(String key) {
            return org.bukkit.Registry.WOLF_VARIANT.getOrThrow(org.bukkit.NamespacedKey.minecraft(key));
        }
    }
}
