// 접속 중인 플레이어가 client_information 으로 언어(locale)를 바꿨을 때, 서버가 새 값을 적용하기 전에 불린다(Paper PlayerLocaleChangeEvent).
// 접속 때 처음 받는 언어에는 오지 않는다. 그 플레이어가 선 region 의 틱 스레드에서 불리고, 이때 player().locale() 은 아직 옛 값이다. 취소할 수 없다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;

public final class PlayerLocaleChangeEvent extends PlayerEvent {

    private final String locale;

    public PlayerLocaleChangeEvent(Player player, String locale) {
        super(player);
        this.locale = locale;
    }

    /** 새 언어(소문자 en_us 형식). */
    public String locale() { return locale; }
}
