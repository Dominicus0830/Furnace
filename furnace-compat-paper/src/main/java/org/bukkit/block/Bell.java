package org.bukkit.block;

import org.bukkit.entity.Entity;

/** Paper 1.21.1 Bell: 종. 흔들림·공명 값은 이 상태를 만든 때의 값(스냅숏)이다. */
public interface Bell extends TileState {

    /** 종을 울린다(원인 엔티티·면). 면은 여섯 방향만(null 이면 종이 보는 쪽). 종이 이미 없으면 false. */
    boolean ring(Entity entity, BlockFace direction);

    boolean ring(Entity entity);

    boolean ring(BlockFace direction);

    boolean ring();

    /** 흔들리는 중인가. */
    boolean isShaking();

    /** 흔들린 틱 수. */
    int getShakingTicks();

    /** 습격자와 공명하는 중인가. */
    boolean isResonating();

    /** Paper: 공명 중이면 흔들린 틱 수, 아니면 0. */
    int getResonatingTicks();
}
