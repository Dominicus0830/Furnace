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

    /** Paper 1.21.5 늑대 소리 변종. */
    @org.jetbrains.annotations.NotNull SoundVariant getSoundVariant();

    void setSoundVariant(@org.jetbrains.annotations.NotNull SoundVariant variant);

    interface SoundVariant extends org.bukkit.Keyed {

        SoundVariant ANGRY = getSoundVariant("angry");
        SoundVariant BIG = getSoundVariant("big");
        SoundVariant CLASSIC = getSoundVariant("classic");
        SoundVariant CUTE = getSoundVariant("cute");
        SoundVariant GRUMPY = getSoundVariant("grumpy");
        SoundVariant PUGLIN = getSoundVariant("puglin");
        SoundVariant SAD = getSoundVariant("sad");

        private static SoundVariant getSoundVariant(String key) {
            return org.bukkit.Registry.WOLF_SOUND_VARIANT.getOrThrow(org.bukkit.NamespacedKey.minecraft(key));
        }
    }
}
