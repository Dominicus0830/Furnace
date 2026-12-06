package org.bukkit.entity;

/** Paper 1.21.1 Fox — 종류·웅크림·잠·믿는 플레이어·얼굴 박기·관심·덮치기·지키기. */
public interface Fox extends Animals, Sittable {

    Type getFoxType();

    void setFoxType(Type type);

    boolean isCrouching();

    void setCrouching(boolean crouching);

    void setSleeping(boolean sleeping);

    AnimalTamer getFirstTrustedPlayer();

    void setFirstTrustedPlayer(AnimalTamer player);

    AnimalTamer getSecondTrustedPlayer();

    void setSecondTrustedPlayer(AnimalTamer player);

    boolean isFaceplanted();

    void setInterested(boolean interested);

    boolean isInterested();

    void setLeaping(boolean leaping);

    boolean isLeaping();

    void setDefending(boolean defending);

    boolean isDefending();

    void setFaceplanted(boolean faceplanted);

    /** 여우 종류(바닐라 차례). */
    enum Type {
        RED, SNOW
    }
}
