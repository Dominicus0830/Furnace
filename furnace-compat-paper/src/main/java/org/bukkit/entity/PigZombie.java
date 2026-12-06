package org.bukkit.entity;

/** 좀비화 피글린(Paper 1.21.1). */
public interface PigZombie extends Zombie {

    /** 남은 화남 틱. */
    int getAnger();

    void setAnger(int level);

    /** 참이면 화남 400틱, 거짓이면 0. */
    void setAngry(boolean angry);

    boolean isAngry();

    /** Paper: 늘 거짓. */
    @Override
    boolean isConverting();

    /** Paper: 지원 안 함(UnsupportedOperationException). */
    @Override
    int getConversionTime();

    /** Paper: 지원 안 함(UnsupportedOperationException). */
    @Override
    void setConversionTime(int time);
}
