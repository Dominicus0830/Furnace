// 지도 데이터가 처음 올라올 때(디스크에서 처음 읽었거나 새 지도·잠근 복사본이 만들어졌을 때) 불린다(Bukkit MapInitializeEvent, 바닐라 getMapData·setMapData 가 있던 자리).
// 지도 번호만 들고 있다 — 그리기 도구를 붙이려면 그 번호로 지도 보기를 얻는다. 지도를 처음 읽은 스레드에서 곧바로 불린다.
package org.domi.furnace.api.event.server;

import org.domi.furnace.api.event.Event;

public final class MapInitializeEvent extends Event {

    private final int mapId;

    public MapInitializeEvent(int mapId) { this.mapId = mapId; }

    /** 지도 번호(filled_map 의 map_id). */
    public int mapId() { return mapId; }
}
