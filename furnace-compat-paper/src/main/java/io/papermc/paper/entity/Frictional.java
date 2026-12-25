package io.papermc.paper.entity;

import net.kyori.adventure.util.TriState;

/** Paper API: 마찰을 켜고 끄는 엔티티(아이템·생물·수레). */
public interface Frictional {

    /** 마찰 상태. NOT_SET 이면 바닐라 규칙대로. */
    TriState getFrictionState();

    /** TRUE 면 마찰을 적용하고 FALSE 면 적용하지 않는다. */
    void setFrictionState(TriState state);
}
