package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.world.Location;

/**
 * 생물(플레이어 포함)을 죽인 피해(바닐라 die(DamageSource) 의 DamageSource): 피해 종류 키, 주인(쏜 쪽·켠 쪽), 직접 맞힌 엔티티, 명시 위치.
 * 엔티티는 죽는 순간의 스냅샷이다. 명령·플러그인이 체력을 0 으로 만든 죽음은 {@link #GENERIC}.
 *
 * @param cause          피해 종류 키(minecraft:player_attack, minecraft:fall 등)
 * @param causingEntity  피해의 주인(화살을 쏜 쪽, TNT 를 켠 쪽, 때린 몹), 없으면 null
 * @param directEntity   직접 맞힌 엔티티(화살, TNT, 때린 몹), 없으면 null
 * @param damageLocation 피해의 명시 위치(침대·정박기 폭발 중심, /damage … at), 없으면 null
 */
public record KillingDamage(String cause, Entity causingEntity, Entity directEntity, Location damageLocation) {

    /** 원인 없는 generic 피해(바닐라 damageSources().generic()). */
    public static final KillingDamage GENERIC = new KillingDamage("minecraft:generic", null, null, null);

    public KillingDamage {
        if (cause == null) throw new IllegalArgumentException("cause must not be null");
    }
}
