// 습격 한 건을 소유 region 스레드에서 읽고 고치는 접근 객체(World.editRaidNow·editRaid 의 콜백 안에서만 쓴다).
package org.domi.furnace.api.world;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.domi.furnace.api.bossbar.BossBar;
import org.domi.furnace.api.persistence.PersistentDataContainer;
import org.domi.furnace.api.text.Text;

public interface RaidAccess {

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

    /** 습격 보스바의 지금 모습. */
    Bar bar();

    void barName(Text name);

    void barProgress(float progress);

    void barStyle(BossBar.Color color, BossBar.Overlay overlay);

    void barFlags(Set<BossBar.Flag> flags);

    /** 숨기면 보는 사람 목록은 그대로 두고 화면에서만 뺀다(ServerBossEvent.setVisible). */
    void barVisible(boolean visible);

    void addBarPlayer(UUID player);

    void removeBarPlayer(UUID player);

    void clearBarPlayers();

    /** 습격 보스바 사본. players 는 지금 이 습격 막대를 보는 플레이어. */
    record Bar(Text name, float progress, BossBar.Color color, BossBar.Overlay overlay, Set<BossBar.Flag> flags, boolean visible, List<UUID> players) {
        public Bar {
            flags = Set.copyOf(flags);
            players = List.copyOf(players);
        }
    }
}
