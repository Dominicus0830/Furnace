package org.bukkit.entity;

/** Paper 1.21.1 SpectralArrow 의 형(종류 가르기용). */
public interface SpectralArrow extends AbstractArrow {

    /** 맞은 생물에게 거는 발광 틱. */
    int getGlowingTicks();

    void setGlowingTicks(int duration);
}
