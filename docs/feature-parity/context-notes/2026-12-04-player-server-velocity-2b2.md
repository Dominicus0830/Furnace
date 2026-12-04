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

## 남은 차이(구조상)
- **급류 땅 띄우기 `move(SELF)`**: 이제 서버 그림자에도 한다(`PlayerMotion.moveOnce` — 천장에 막히면 Y 속도 0 포함). 실제 위치는 다음 이동 패킷이 정한다.
- **B 세 번째 조각**(stepOn 두 이동, 물 닿음, 서버 이동 통계)은 PR 725 에서 끝냈다.
- 플레이어가 승객을 태우는 경우: Furnace 에서는 플레이어가 탈것이 될 수 없어(`Rider` 설계) 바닐라의 `isVehicle` 검사가 항상 거짓이다 — 같은 결과.
- 급류 띄우기 move 의 칸 안 효과(`insideBlocksShadow`)는 그림자 위치 기준이라, 바닐라가 띄운 자리에서 보는 것과 미세하게 다를 수 있다(위치는 다음 이동 패킷이 정한다).
