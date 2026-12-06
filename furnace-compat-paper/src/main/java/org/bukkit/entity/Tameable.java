package org.bukkit.entity;

/** Paper 1.21.1 Tameable — 길들이는 동물·말 무리. */
public interface Tameable extends Animals {

    /** 길들었나. */
    boolean isTamed();

    /** 길들임 깃발(체력·속성 부수효과 없이). 길들이는 동물은 거짓이면 주인도 지운다. */
    void setTamed(boolean tame);

    /** 주인 UUID(없으면 null). */
    java.util.UUID getOwnerUniqueId();

    /** 주인(접속 중이면 그 플레이어, 아니면 오프라인 플레이어 — 말 무리는 늘 오프라인 플레이어). */
    AnimalTamer getOwner();

    /** null 이 아니면 길들이고 공격 대상을 지운 뒤 주인을 정한다. null 이면 길들임을 풀고 주인을 지운다. */
    void setOwner(AnimalTamer tamer);
}
