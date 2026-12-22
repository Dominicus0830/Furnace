// 서버가 가진 보스바 하나(습격·위더·엔더 드래곤 싸움 — 바닐라 ServerBossEvent)를 소유 스레드에서 읽고 고치는 접근 객체.
// 그것을 준 콜백(World.editRaidNow, 엔티티 상태 등) 안에서만 쓴다.
package org.domi.furnace.api.bossbar;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.domi.furnace.api.text.Text;

public interface LiveBossBar {

    /** 클라이언트가 아는 막대 번호(boss_event 패킷의 UUID — 막대가 사는 동안 같다). */
    default UUID barId() { throw new UnsupportedOperationException("barId"); }

    /** 지금 모습(사본). */
    Bar bar();

    void barName(Text name);

    void barProgress(float progress);

    void barStyle(BossBar.Color color, BossBar.Overlay overlay);

    void barFlags(Set<BossBar.Flag> flags);

    /** 숨기면 보는 사람 목록은 그대로 두고 화면에서만 뺀다(ServerBossEvent.setVisible). */
    void barVisible(boolean visible);

    /** 그 플레이어가 같은 레벨에 있을 때만 붙는다(다른 region·차원의 플레이어는 이 스레드에서 못 본다). */
    void addBarPlayer(UUID player);

    void removeBarPlayer(UUID player);

    void clearBarPlayers();

    /** 보스바 사본. players 는 지금 이 막대를 보는 플레이어. */
    record Bar(Text name, float progress, BossBar.Color color, BossBar.Overlay overlay, Set<BossBar.Flag> flags, boolean visible, List<UUID> players) {
        public Bar {
            flags = Set.copyOf(flags);
            players = List.copyOf(players);
        }
    }
}
