package org.bukkit.block;

import org.bukkit.Location;

/** Paper 1.21.1 Beehive: 벌집·벌통. 꽃 위치·진정 상태. 벌 목록은 EntityBlockStorage. */
public interface Beehive extends EntityBlockStorage<org.bukkit.entity.Bee> {

    /** 벌들이 향할 꽃 위치(없으면 null). */
    Location getFlower();

    /** 꽃 위치를 정한다(null 이면 지움). 다른 월드면 IllegalArgumentException. */
    void setFlower(Location location);

    /** 켜진 모닥불 연기로 진정 상태인가. */
    boolean isSedated();
}
