// 아이템 사용 처리기의 결과(바닐라 InteractionResult).
package org.domi.furnace.api.item;

public enum ItemUseResult {
    /** 아무 일도 안 했다 — 바닐라 동작이 이어진다. */
    PASS,
    /** 썼다, 손을 휘두른다. 바닐라 동작은 건너뛴다. */
    SUCCESS,
    /** 썼다, 손은 휘두르지 않는다. 바닐라 동작은 건너뛴다. */
    CONSUME,
    /** 쓰지 못했다. 바닐라 동작도 건너뛴다. */
    FAIL
}
