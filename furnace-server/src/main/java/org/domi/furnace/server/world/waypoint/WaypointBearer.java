package org.domi.furnace.server.world.waypoint;

import java.util.UUID;

/** 위치 표시 막대에 점을 보낼 수 있는 것(생물·플레이어). /waypoint modify 가 쓴다. */
public interface WaypointBearer {

    UUID uuid();

    WaypointIcon waypointIcon();

    /** 색·모양을 바꾼다. 다음 틱에 보는 이들에게 끊고 새로 잇는다. 그 엔티티의 주인 스레드에서 부른다. */
    void waypointIcon(WaypointIcon icon);
}
