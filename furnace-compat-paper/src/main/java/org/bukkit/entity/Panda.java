package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;

/** Paper 1.21.1 Panda — 유전자·재채기·먹기·구르기·눕기·언짢음. */
public interface Panda extends Animals, Sittable {

    Gene getMainGene();

    void setMainGene(Gene gene);

    Gene getHiddenGene();

    void setHiddenGene(Gene gene);

    boolean isRolling();

    void setRolling(boolean rolling);

    boolean isSneezing();

    void setSneezing(boolean sneezing);

    boolean isOnBack();

    void setOnBack(boolean onBack);

    boolean isEating();

    void setEating(boolean eating);

    boolean isScared();

    int getUnhappyTicks();

    void setSneezeTicks(int ticks);

    int getSneezeTicks();

    void setEatingTicks(int ticks);

    int getEatingTicks();

    void setUnhappyTicks(int ticks);

    @Deprecated
    default void setIsOnBack(boolean onBack) { setOnBack(onBack); }

    @Deprecated
    default void setIsSitting(boolean sitting) { setSitting(sitting); }

    @Override
    void setSitting(boolean sitting);

    @Override
    boolean isSitting();



    /** 판다 유전자(바닐라 차례). */
    enum Gene {
        NORMAL(false), LAZY(false), WORRIED(false), PLAYFUL(false), BROWN(true), WEAK(true), AGGRESSIVE(false);

        private final boolean recessive;

        Gene(boolean recessive) { this.recessive = recessive; }

        public boolean isRecessive() { return recessive; }
    }
}
