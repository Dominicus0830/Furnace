# 플레이어 서버 속도 2b-2: 밀기·폭발·철퇴·급류·엔티티 밀기 (2026-12-04)

바닐라 1.21.1 기준. 플레이어 서버 속도 그림자(`PlayerMotion`)에 다음을 바닐라 규칙대로 넣었다.

| 경로 | 바닐라 | Furnace |
|---|---|---|
| `Entity.push` (플레이어가 받는 모든 밀기) | 속도에 더하고 hasImpulse, 패킷 없음 | `Player.addDeltaMovement` = 그림자에 push, 패킷 없음 |
| 철퇴 `hurtEnemy`(때린 쪽) | 속도 Y 를 0.01F 로 바꾸고 즉시 SetEntityMotion | `setVelocityYAndSendNow` |
| 철퇴 `knockback`(주변) | push(x, 0.7F, z) 뒤 ServerPlayer 에 즉시 SetEntityMotion | `pushAndSendNow` |
| 폭발 | 모든 대상 deltaMovement 에 벡터를 더함(hasImpulse 없음), 패킷에는 같은 벡터 | `addVelocityNoImpulse` (창조 비행 플레이어는 속도는 더하고 패킷 표 `hitPlayers` 에서만 뺀다) |
| 급류 돌진 | 서버도 `player.push(방향 × 세기)` | `Tridents.release` 에서 push (패킷 없음) |
| 때린 쪽 넉백 | `setDeltaMovement(× (0.6, 1, 0.6))` | `scaleVelocityAfterAttack` |
| 몹·플레이어가 플레이어를 미는 `Entity.push(other)` | 양쪽 모두 ±d (0.05배) | `Entity.pushByPlayer` 에 플레이어 몫 추가, 플레이어끼리는 `PushScratch.pushPlayers` |
| 라바저 강한 밀치기·호글린 던지기 | push 뒤 `hurtMarked = true` | 플레이어도 `markHurt` (다음 틱 머리에서 한 번 보냄) |

## 다른 region 에서 맞을 때 최대 한 틱(50ms) 지연
모두 `runOnOwnerOrNow` 로 주인 region 스레드 작업에 넣는다(순서 보존). 주인 스레드에서 부르면 바로 적용된다.

## 일부러 뺀 것
- **급류 땅에서 1.2 띄우기 `move(SELF)`**: 서버 위치는 다음 이동 패킷이 덮어쓰므로 그림자 위치에서는 효과가 없다. 속도 push 만 넣었다.
- **B 세 번째 조각**(stepOn 두 이동 모두, 물 닿음 `resetFallDistance`/`clearFire`, 서버 이동 통계 `checkMovementStatistics`)은 아직 안 했다. 끝내기 전에 반드시 한다.
- 플레이어가 탈것(승객 보유)인 경우의 `isVehicle` 검사는 넣지 않았다.
- 급류 move 를 뺀 차이: 윗머리가 막힌 곳에서 바닐라 move 가 Y 속도를 0 으로 만드는 것도 그림자에 없다.
- 폭발 속도 더하기는 관전자를 제외(바닐라 NO_SPECTATORS 대상 수집). 창조 비행은 속도는 더하고 패킷 표에서만 뺀다.
