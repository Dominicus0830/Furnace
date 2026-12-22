// PlayerChangedMainHandEvent — 접속한 플레이어가 주로 쓰는 손을 바꿔 적용하기 직전. 플레이어의 region 스레드에서 불린다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;

public final class PlayerChangedMainHandEvent extends PlayerEvent {

    private final boolean rightHanded;

    public PlayerChangedMainHandEvent(Player player, boolean rightHanded) {
        super(player);
        this.rightHanded = rightHanded;
    }

    /** 바뀔 손이 오른손인가. */
    public boolean rightHanded() { return rightHanded; }
}
