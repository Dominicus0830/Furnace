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
