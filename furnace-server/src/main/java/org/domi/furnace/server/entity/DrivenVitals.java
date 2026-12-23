// 플러그인이 만든 플레이어의 생존 상태(docs/compat/plugin-made-player-2026-12-23.md 4장).
package org.domi.furnace.server.entity;

/** {@link DrivenPlayer} 의 생존 상태. 피해·죽음·효과 입구를 플러그인 객체로 보내는 자리다. 지금은 가로채는 것이 없다. */
final class DrivenVitals extends PlayerVitals {

    DrivenVitals(DrivenPlayer player) {
        super(player);
    }
}
