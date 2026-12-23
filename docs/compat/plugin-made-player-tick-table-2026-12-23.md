# tickDriven: Region 플레이어 고리의 줄마다 누가 하나 (4단계 초안, 2026-12-23)

`plugin-made-player-2026-12-23.md` 3장의 표. "몸통" = 객체의 `ServerPlayer#tick`(재정의가 없으면 shim 의 기본 몸통). 코드를 보고 적은 초안이며 Paper 실제 호출과는 아직 견주지 않았다.

| 고리의 줄 | 누가 | 까닭 |
|---|---|---|
| 끊김 처리(`isDisconnected`) | 서버 | 목록·추적·청크 정리 |
| `tickDropSpam` | 안 함 | 패킷이 없다 |
| 방치 쫓아내기 | 안 함(3단계에서 끔) | Paper 는 가짜 플레이어에게 돌지 않는다 |
| `tickCooldowns`·`tickAttackStrength`·`tickSwing` | 몸통 | `doTick` 쪽(플러그인이 부를 때만) |
| `tickRiding`·`tickCamera` | 서버 | 탄 자리·관전 시점은 서버가 가진다 |
| `processMoves`·`checkInsideBlocks`·`PlayerFire.afterMove`(클라이언트 move) | 안 함 | 이동 패킷이 없다 |
| `drainPending`·`PlayerMoveValidator.tick` | 안 함 | 패킷·이동 검사 |
| `currentLevel`·`ownerRegion`·`drainOwnerTasks`·월드 텔레포트 | 서버 | 스레드 소유 |
| `PlayerSleeping.tick`·`tickVitals`·`PlayerShoulders`·`PlayerPose`·`ElytraFlight` | 몸통 | 두 번 돌면 안 된다 |
| `motion().tick`·서버 move 순회·`tickBodyRotation` | 몸통 | 객체의 `aiStep`·`travel` |
| `checkInsidePortals`·`handlePlayerPortal` | 서버 | 차원 이동은 region 을 바꾼다(Paper 는 `doTick` 쪽 — 견줄 것) |
| 지도·마법·아이템 동작·XP 지연·`Consuming`·급류 | 몸통 | 인벤토리 틱 |
| `tickArrowCount`·`syncLivingFlags`·`PlayerLocationEffects` | 몸통(플래그 방송은 서버) | |
| `syncEquipment`·`broadcastInventory` | 서버 | 보임 |
| `pushEntities`·`touchEntities` | 몸통 | `aiStep` 끝(줍기 포함) — 5단계에서 잇는다 |
| `tickBreaking` | 안 함 | 캐기는 패킷이 시작한다(플러그인이 부르는 길은 5단계) |
| 다른 region 넘기기·청크 구독·보내기·승객 | 서버 | |

## 남은 확인
- 월드 밖 `tickDetached` 의 카운터(`tick`·`doTick`·`aiStep`)와 접속 뒤 몸통(`furnacePlayerTick`)이 겹치지 않는지.
- 서버 `Region` 이 부를 다리: `DrivenPlayer` 에 호환 계층이 거는 `Runnable body`(없으면 보통 플레이어 틱).
