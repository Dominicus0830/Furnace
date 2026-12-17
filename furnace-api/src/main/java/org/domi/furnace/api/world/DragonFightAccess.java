// 엔드 드래곤 전투(바닐라 EndDragonFight) 하나를 소유 region 스레드(엔드 (0,0) 청크 주인)에서 읽고 고치는 접근 객체.
// World.editDragonFightNow·editDragonFight 의 콜백 안에서만 쓴다. Paper CraftDragonBattle 의 몸통이 부르는 것과 같다.
package org.domi.furnace.api.world;

import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.bossbar.LiveBossBar;

public interface DragonFightAccess {

    /** 전투의 드래곤 UUID(없으면 null). */
    UUID dragonUuid();

    /** 출구 포털 자리(아직 모르면 null). */
    BlockPos portalLocation();

    /** Paper generateEndPortal: 이미 알거나 찾을 수 있으면 거짓, 아니면 받침대를 놓고 참. */
    boolean generateEndPortal(boolean withPortals);

    boolean previouslyKilled();

    void setPreviouslyKilled(boolean killed);

    /** 바닐라(Paper) tryRespawn: 포털 둘레 네 방향에 수정이 있으면 부활 시작, 시작했으면 참. */
    boolean tryRespawn();

    /** Paper respawnDragon(수정 목록): 처치됐고 부활 중이 아니면 이 수정들로 부활 시작(참). 모르는 UUID 는 뺀다. */
    boolean respawnWith(List<UUID> crystals);

    /** 부활 단계 서수(START 0 … END 4), 부활 중이 아니면 -1. */
    int respawnStage();

    /** 부활 중이면 단계를 바꾸고 참(END 면 새 드래곤), 아니면 거짓. */
    boolean setRespawnStage(int stage);

    /** 기둥 수정의 무적·광선을 푼다(바닐라 resetSpikeCrystals). */
    void resetCrystals();

    /** 아직 열지 않은 관문 수(바닐라 gateways.size). */
    int gatewaysLeft();

    /** Paper spawnNewGatewayIfPossible. */
    boolean spawnNewGateway();

    /** 그 자리에 관문(이벤트 3000 + 관문 놓기). */
    void spawnGatewayAt(BlockPos pos);

    /** 부활에 쓰는 수정 중 살아 있는 것(부활 중이 아니면 빈 목록). */
    List<UUID> respawnCrystals();

    /** 기둥 꼭대기 수정(Paper getSpikeCrystals). */
    List<UUID> healingCrystals();

    /** 전투 보스바(바닐라 dragonEvent). */
    LiveBossBar bossBar();
}
