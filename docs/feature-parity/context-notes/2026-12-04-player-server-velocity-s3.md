# 플레이어 서버 속도 3단계: PlayerVelocityEvent·Bukkit getVelocity/setVelocity·플레이어 속도 필드 (2026-12-04)

## PlayerVelocityEvent (Paper ServerEntity.sendChanges·Player.attack 와 같은 자리)
- 틱 보내기(`Player.sendPendingKnockback`, 몹 틱 앞): hurtMarked 가 서 있으면 현재 서버 속도로 이벤트 → **취소면 표시를 내리지 않고 안 보냄**(다음 틱 다시) → 아니면 처리기가 바꾼 속도를 서버 속도로 넣고, 표시를 내리고, 그 속도로 한 번 보냄.
- 근접 즉시 보내기(`sendNowAndRevert`): 맞기 전 속도 저장 → hurt·넉백 → hurtMarked 면 이벤트 → **취소면 보내기·되돌림·표시 내리기 모두 안 함** → 아니면 보내고 표시 내리고 맞기 전 속도로 되돌림.
- 철퇴 즉시 보내기 두 곳은 이벤트 없음(바닐라·Paper 같음).
- 이벤트는 주인 region 스레드에서, 잠금 밖에서 낸다. 처리기가 플레이어의 `setVelocity` 를 불러도 같은 스레드라 바로 적용된다.
- API `PlayerVelocityEvent`(vx/vy/vz, 취소, `setVelocity`), 호환 계층 `org.bukkit.event.player.PlayerVelocityEvent`(Vector). 계약 문서 행: `docs/api/event-cancel-contract.md`.

## Bukkit Entity.getVelocity/setVelocity
- 모든 엔티티에 추가. `setVelocity` = Paper `CraftEntity#setVelocity`: 유한 검사 → `setDeltaMovement` + `hurtMarked = true`. 플레이어는 이것이 곧 다음 틱 머리의 PlayerVelocityEvent 길로 간다.
- 플레이어의 `getVelocity` 는 서버 물리 그림자(`PlayerMotion`)의 공개 사본이다(어느 스레드에서든 읽힘).

## 플레이어 속도·hurtMarked 필드 연결(NMS shim, 4단계의 플레이어 몫)
- `Entity.getDeltaMovement/setDeltaMovement/addDeltaMovement` 와 `hurtMarked` 필드를 접속한 플레이어·가짜 플레이어에도 연결(`ChunkInternalsImpl.playerField`). 쓰기는 `runOnOwnerOrNow` 로 주인 스레드 작업 순서에 넣는다 — 다른 region 에서 쓰면 최대 한 틱(50ms) 늦게 적용된다.
- 이로써 "플레이어 속도 필드는 아직 UnsupportedNmsCall" 이던 줄(shim)을 없앴다.
