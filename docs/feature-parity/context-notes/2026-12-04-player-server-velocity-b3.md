# 플레이어 서버 속도 B 3번째 조각: 서버 travel move 의 stepOn·걸음 소리·이동 통계·물 닿음 (2026-12-04)

바닐라는 플레이어 한 틱에 `Entity.move` 를 두 번 돈다(클라이언트 이동 패킷의 `move(PLAYER)` + 서버 `travel` 의 `move(SELF)`). 지금까지 Furnace 는 두 번째 move 의 칸 순회·불 처리만 했고 나머지는 클라이언트 move 쪽만 했다. 이 조각으로 두 번째 move(그림자 자리·변위)에도 다음을 한다.

| 항목 | 바닐라 | Furnace |
|---|---|---|
| 발밑 `stepOn` | onGround 면 매 move 마다 | `PlayerMovementEmission.onMove`(그림자 자리·그림자 onGround). 서 있기만 해도 레드스톤 광석 켜짐·마그마 피해·조각 감지기 진동 |
| 걸음 거리·걸음/헤엄 소리·STEP/SWIM 게임 이벤트 | 두 move 모두 거리를 더함 | 같은 함수를 그림자 변위로 한 번 더(헤엄 소리 크기는 move 시점 속도 — 충돌 0·낙하 뒤, 블록 속도 계수·중력·마찰 앞) |
| `ServerPlayer.travel` 의 `checkMovementStatistics` | travel 끝에서 그림자 변위로 | `PlayerVitals.onServerTravel` |
| 물에 닿음 `resetFallDistance`·`clearFire` | baseTick 의 updateInWaterState | 그림자 물 판정(`baseTickFluids`)에서도 |

- 관전자는 `noPhysics` 라 emission 이 없다(통계는 그대로 부른다 — 바닐라 travel 이 부른다).
- 시험: `RegionPlayerServerStepOnTest`(서 있기만 해도 광석 켜짐·마그마 피해, 웅크리면 둘 다 면제). 소리·통계 값은 봇 시험으로 본다.
- 이 조각으로 서 있는 플레이어가 매 틱 stepOn 을 받는다(마그마 블록 위에 서 있으면 피해를 받는 것 등) — 이전에는 이동 패킷이 올 때만 받았다.
