package org.bukkit.entity;

/** Paper 1.21.1 WitherSkull 의 형(종류 가르기용). */
public interface WitherSkull extends Fireball {

    /** 파란(위험) 해골인가. */
    boolean isCharged();

    void setCharged(boolean charged);
}
