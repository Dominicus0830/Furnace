// 이식 다리 container 받는 쪽(kinds/container.md): 서버가 연 창의 컨테이너 거울이 (주인 플레이어, 창 번호, 그 컨테이너를 쓰는 칸)을 낸다.
package org.domi.furnace.compat.nms.port;

/** 서버가 연 창의 컨테이너 하나를 비추는 shim 컨테이너. 서버가 그 창의 그 칸으로 컨테이너를 찾는다 — 서버 형식을 이름으로 쓰지 않는다. */
public interface PortContainerPeer {

    /** 창의 주인 플레이어(Furnace 핸들). */
    org.domi.furnace.api.entity.Player furnacePortPlayer();

    /** 창 번호(인벤토리 창 0). */
    int furnacePortContainerId();

    /** 이 컨테이너를 쓰는 창 칸 하나의 번호. */
    int furnacePortMenuSlot();
}
