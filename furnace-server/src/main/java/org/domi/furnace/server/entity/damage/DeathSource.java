package org.domi.furnace.server.entity.damage;

import org.domi.furnace.server.entity.Rider;

/**
 * 생물을 죽인 피해(바닐라 die(DamageSource)): 피해 종류 키, 주인, 직접 엔티티, 명시 위치(없으면 null). 사망 이벤트가 플러그인에 보인다.
 */
public record DeathSource(String type, Rider causing, Rider direct, double[] location) {

    public static final DeathSource GENERIC = new DeathSource("generic", null, null, null);

    /** 피해 경로가 넘긴 값에 지금 피해의 덧붙임({@link DamageContext#killing})을 얹는다: 경로가 못 넘긴 직접 엔티티·명시 위치. */
    public static DeathSource of(String type, Rider causing, Rider direct, double[] location) {
        DamageContext.Extras x = DamageContext.killing();
        if (x != null) {
            if (x.direct() != null) direct = x.direct();
            if (location == null) location = x.location();
        }
        return new DeathSource(type, causing, direct, location);
    }
}
