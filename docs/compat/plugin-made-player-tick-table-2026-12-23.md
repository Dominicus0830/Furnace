# tickDriven: Region 플레이어 고리의 줄마다 누가 하나 (4단계 초안, 2026-12-23)

`plugin-made-player-2026-12-23.md` 3장의 표. "몸통" = 객체의 `ServerPlayer#tick`(재정의가 없으면 shim 의 기본 몸통). 코드를 보고 적은 초안이며 Paper 실제 호출과는 아직 견주지 않았다.

| 고리의 줄 | 누가 | 까닭 |
|---|---|---|
| 끊김 처리(`isDisconnected`) | 서버 | 목록·추적·청크 정리 |
| `tickDropSpam` | 안 함 | 패킷이 없다 |
| 방치 쫓아내기 | 안 함(3단계에서 끔) | Paper 는 가짜 플레이어에게 돌지 않는다 |
| `tickCooldowns`·`tickAttackStrength`·`tickSwing` | 몸통 | `doTick` 쪽(플러그인이 부를 때만) |
| `tickRiding`·`tickCamera` | 서버 | 탄 자리·관전 시점은 서버가 가진다 |
| `processMoves`(클라이언트 move) | 안 함 | 이동 패킷이 없다. 1.21.3 부터 칸의 효과(`applyEffectsFromBlocks`)는 `aiStep` 이 한다 |
| `drainPending`·`PlayerMoveValidator.tick` | 안 함 | 패킷·이동 검사 |
| `currentLevel`·`ownerRegion`·`drainOwnerTasks`·월드 텔레포트 | 서버 | 스레드 소유 |
| `PlayerSleeping.tick`·`tickVitals`·`PlayerShoulders`·`PlayerPose`·`ElytraFlight` | 몸통 | 두 번 돌면 안 된다 |
| `motion().tick`·서버 move 순회·`tickBodyRotation` | 몸통 | 객체의 `aiStep`·`travel` |
| `drivenInsidePortals`·`handlePlayerPortal` | 서버 | 차원 이동은 region 을 바꾼다(Paper 는 `doTick` 쪽 — 견줄 것) |
| 지도·마법·아이템 동작·XP 지연·`Consuming`·급류 | 몸통 | 인벤토리 틱 |
| `tickArrowCount`·`syncLivingFlags`·`PlayerLocationEffects` | 몸통(플래그 방송은 서버) | |
| `syncEquipment`·`broadcastInventory` | 서버 | 보임 |
| `pushEntities`·`touchEntities` | 몸통 | `aiStep` 끝(줍기 포함) — 5단계에서 잇는다 |
| `tickBreaking` | 안 함 | 캐기는 패킷이 시작한다(플러그인이 부르는 길은 5단계) |
| 다른 region 넘기기·청크 구독·보내기·승객 | 서버 | |

## 4단계에서 실제로 넣은 것
- `placeNewPlayer` 가 `PlayerLifecycle.drive` 로 객체의 `tick()` 을 걸고, `Region.tickDriven` 이 region 틱마다 한 번 부른다. 서버는 `doTick`·`aiStep` 을 부르지 않으므로, 플러그인이 `doTick` 을 부르지 않는 가짜 플레이어는 제자리에 있다.
- `aiStep` 의 이동은 `LivingEntity#travel` 의 Paper 몸통이 객체 위에서 돈다. 발 칸(`inBlockState`)은 서버 물리가 없으니 읽을 때 그 자리에서 구한다.
- 하위 클래스를 만든 플러그인이 꺼지면 다음 틱에 내보낸다(Paper 에 없는 안전장치). 틱이 던지면 그 플레이어는 처음 한 번만 알린다.
- 표의 "몸통" 칸 가운데 지도·마법·아이템 동작·`pushEntities`·`touchEntities`·화살 수·위치 효과는 아직 덤 틱 몸통에 없다(5단계).

## 남은 확인
- Paper 실제 jar 와 `tick`·`travel`·`aiStep` 횟수·차례를 견주는 일(러너).
- `jumpFromGround` 를 플레이어에게 직접 부르는 길(지금 `LivingEntity` 몸통 그대로).

## 5단계(행동 입구) 진행
- `hurt`: 객체가 재정의했으면 서버의 모든 피해 입구(`PlayerVitals#hurt`)가 무적·난이도 확인 전에 객체를 먼저 부른다. `super.hurt` 는 서버 피해를 한 번 돈다. 재정의가 `false` 를 돌려주고 `super` 를 안 부르면 피해도 넉백도 없다.
- `knockback(세기, dx, dz, 공격자, 까닭)`: 객체가 재정의했으면 서버 넉백이 객체를 부른다. `super.knockback` 은 객체 위에서 Paper 몸통(이벤트 포함)이 돈다.
- `die`·`isPushable`: 객체가 재정의했으면 서버의 죽음·밀림 판정이 객체를 부른다. `super.die` 는 서버 죽음 처리를 한 번 돈다.
- 밀기(`push`)는 서버가 플레이어를 클라이언트 속도로만 다뤄 아직 안 이었다.
- `isInvulnerableTo`·`canBeSeenAsEnemy`·`canBeSeenByAnyone`: 객체가 재정의했으면 서버 판정이 객체에게 묻는다.
