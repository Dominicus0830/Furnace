// 습격 한 건을 소유 region 스레드에서 읽고 고치는 접근 객체(World.editRaidNow·editRaid 의 콜백 안에서만 쓴다).
package org.domi.furnace.api.world;

import java.util.UUID;
import org.domi.furnace.api.persistence.PersistentDataContainer;

/** 습격 보스바(bar·barName·…)는 {@link org.domi.furnace.api.bossbar.LiveBossBar} 로. */
public interface RaidAccess extends org.domi.furnace.api.bossbar.LiveBossBar {

    /** 지금 값(관측 사본). */
    RaidInfo info();

    /** 바닐라 Raid.stop: 비활성·보스바 사람 비우기·멈춤 상태(습격자는 남는다). */
    default void stop() { throw new UnsupportedOperationException("stop"); }

    /** 바닐라 Raid.totalHealth: 지금 파도 습격자들이 들어올 때 체력 합(보스바 분모). */
    default float totalHealth() { throw new UnsupportedOperationException("totalHealth"); }

    /** 바닐라 Raid.getLeader(wave): 그 파도의 대장 UUID(없으면 null). */
    default UUID leader(int wave) { throw new UnsupportedOperationException("leader"); }

    /** 바닐라 Raid.addHeroOfTheVillage: 영웅 목록에 UUID 를 더한다(습격이 이기면 마을의 영웅 효과를 받는다). */
    default void addHero(UUID entity) { throw new UnsupportedOperationException("addHero"); }

    /** 습격 징조 단계를 바꾼다(바닐라 Raid.raidOmenLevel 직접 쓰기). 0..5 밖이면 IllegalArgumentException. */
    void setOmenLevel(int level);

    /** 습격의 영속 데이터(raids.dat 의 BukkitValues). 바뀌면 저장된다. */
    PersistentDataContainer persistentData();
}
