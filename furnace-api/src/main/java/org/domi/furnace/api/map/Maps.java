// 지도 만들기·찾기(Furnace.server().maps()). 지도 번호는 서버 전체에 하나뿐이다(바닐라는 오버월드 저장소).
package org.domi.furnace.api.map;

public interface Maps {

    /** 새 지도(바닐라 MapItem.createNewSavedData): 중심은 (x, z) 를 배율 격자에 맞춘다. 위치 표시·무제한 표시는 끈다. 아무 스레드. */
    MapCanvas create(String dimension, int x, int z, int scale);

    /** 그 번호의 지도. 없으면 null. */
    MapCanvas get(int id);
}
