package org.bukkit.block;

/**
 * Paper 1.21.1 Lidded: 여닫는 뚜껑을 가진 블록(상자·통·엔더 상자·셜커 상자). 열기·닫기는 소리·열림 상태를 내고 열린 쪽으로 표시한다
 * (실제 플레이어가 연 수와는 따로이며 플레이어가 열어 둔 동안은 닫혀도 열린 채로 남는다). 놓이지 않은 상태에서 open/close 는 IllegalStateException.
 */
public interface Lidded {

    /** 소리와 함께 뚜껑을 연다. 이미 열려 있으면 아무것도 안 한다. */
    default void open() {
        org.domi.furnace.compat.paper.LidAccess.set(this, true);
    }

    /** 소리와 함께 뚜껑을 닫는다. */
    default void close() {
        org.domi.furnace.compat.paper.LidAccess.set(this, false);
    }

    /** 플러그인이 열어 둔 상태인가(플레이어가 연 것은 세지 않는다). */
    default boolean isOpen() {
        return org.domi.furnace.compat.paper.LidAccess.get(this);
    }
}
