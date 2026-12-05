// 이식 다리 menu 받는 쪽(설계 8.1): 서버가 연 창의 보기가 그 창의 주인 플레이어 핸들과 창 번호를 낸다.
package org.domi.furnace.compat.nms.port;

/** 서버가 연 창에 묶인 shim 창. 서버가 (플레이어, 창 번호)로 그 창을 찾는다 — 서버 형식을 이름으로 쓰지 않는다. */
public interface PortMenuPeer {

    /** 창의 주인 플레이어(Furnace 핸들). 서버 창에 묶이지 않았으면 null. */
    org.domi.furnace.api.entity.Player furnacePortPlayer();

    /** 창 번호(인벤토리 창 0). */
    int furnacePortContainerId();
}
