package org.domi.furnace.api.world;

/** 폭발이 블록과 어떻게 어울리는가(바닐라 Level.ExplosionInteraction 1.21.1). */
public enum ExplosionInteraction {
    /** 블록을 건드리지 않는다. */
    NONE,
    /** 블록 폭발(블록 폭발 전리품 감쇠 규칙). */
    BLOCK,
    /** 몹 폭발(mobGriefing 이 꺼지면 블록을 건드리지 않는다). */
    MOB,
    /** TNT 폭발(TNT 전리품 감쇠 규칙). */
    TNT,
    /** 윈드 차지 식으로 블록을 작동시킨다(부수지 않는다). */
    TRIGGER,
    /** 블록을 부순다(전리품 감쇠 없음). 원인 없는 Bukkit 폭발이 쓴다. */
    STANDARD
}
