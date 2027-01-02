// 글자·대화 창의 custom 누름(custom_click_action)을 받았을 때. 플레이 단계의 연결(네트워크) 스레드에서 불린다.
// payload 는 SNBT 문자열이고 없으면 null.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;

public final class PlayerCustomClickEvent extends PlayerEvent {

    private final String id;
    private final String payload;

    public PlayerCustomClickEvent(Player player, String id, String payload) {
        super(player);
        this.id = id;
        this.payload = payload;
    }

    public String id() { return id; }

    public String payload() { return payload; }
}
