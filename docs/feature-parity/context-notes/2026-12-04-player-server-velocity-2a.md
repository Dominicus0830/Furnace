# 플레이어 서버 속도 2a — 한 틱 순서와 바닐라 대조 (2026-12-04)

설계: 공유 폴더 `furnace/designs/player-server-velocity-2026-12-04.md`(2판), 검토 승인 조건 "틱 순서를 문서·PR 에 적기".

## 한 틱 순서
바닐라(Paper 1.21.1 `MinecraftServer.tickChildren`): 틱 사이 받은 패킷 처리 → `ServerLevel.tick`(→ `ServerEntity.sendChanges` 속도 보내기 → 몹 틱) → `ServerGamePacketListenerImpl.tick`(→ `player.doTick()` = 플레이어 travel → `absMoveTo(firstGood…)` 자리 되돌림). travel 은 몹 틱 **뒤**다.

Furnace region 틱(`Region.tick`) 지금: 레벨 틱(블록·몹) → 플레이어 루프 { 이동 패킷 적용(`processMoves`, 점프·충돌 뒤 속도) → … → `sendPendingKnockback` → **`motion().tick`(서버 travel)** }.
travel 이 몹 틱 뒤인 점은 바닐라와 같다. 속도 보내기(`sendPendingKnockback`)가 몹 틱 앞이 아니라 뒤인 점은 2b 에서 옮긴다(설계 2-0).

## 이 PR(2a)이 하는 것
- `PlayerMotion`: 속도·충돌·받침 블록·땅 상태. 서버 move 는 그림자 자리에서만 일어나 플레이어 자리를 옮기지 않는다(바닐라 `absMoveTo(firstGood)` 와 같은 결과). 쓰기는 주인 region 스레드, 값은 잠금 안.
- 틱: baseTick 유체 밀기(물 0.014·용암 0.007/0.0023…, `isPushedByFluid = !flying`) → aiStep(0.003 미만 0) → `Player.travel`(수영 y 보정·비행 y×0.6) → 몹과 같은 `Travel.travel`.
- 이동 패킷: ① 서버 땅 + 패킷 공중 + 위로면 `jumpFromGround`(y = 점프 힘, 달리기면 가로 0.2; Paper 0.25초 거름은 기본 꺼짐) ② `move(PLAYER)` 가 속도에 남기는 것(충돌 축 0·슬라임/침대 튐·블록 속도 계수) ③ `onGround = packet.isOnGround()`.
- 중복 계산 없음: `ServerPlayer.checkFallDamage` 는 비어 있다(낙하 피해는 클라이언트 이동의 `doCheckFallDamage`). 서버 move 는 낙하 피해·통계·불·블록 안 효과를 하지 않는다(아래 "다음").

## 바닐라 대조로 확인한 것
- 서 있는 플레이어: 첫 틱 `move(0)` 이라 땅 표시가 꺼지고, 둘째 틱부터 `move(−0.0784)` 가 막혀 땅 켜짐·y 속도 0 뒤 같은 한 걸음(−0.0784)이 다시 쓰인다. 마찰 곱은 `0.98F`(float 리터럴).
- 시험 `PlayerMotionTest`(손계산), `PlayerMoveValidatorTest` 통과.

## 이 PR 이 하지 않는 것 (다음 PR, "나중에"가 아니라 같은 설계의 다음 단계)
- 속도를 읽는 쪽(`knownMovement`/`serverMovement` 사용처, 넉백 기준, `addDeltaMovement`)은 아직 옛 근사 — 2b 에서 한꺼번에 그림자로 바꾼다. 이 PR 은 속도를 만들기만 하고 눈에 보이는 동작은 바뀌지 않는다.
- 서버 move 의 블록 안 효과(거품 기둥·꿀·거미줄·가루눈·달콤한 열매 `makeStuckInBlock`, `stepOn`)·`checkMovementStatistics`·불 틱: 지금의 `checkInsideBlocksPlayer(p,0,0,true)`+`PlayerFire.afterMove` 근사를 대체하는 별도 커밋.
- 겉날개 합치기(`ElytraFlight` 속도 → 공유 travel): 별도 커밋. 겉날개 비행 중 그림자는 `flyV*` 를 이어받는다.
- `PlayerJumpEvent`(API·호환 계층): 3단계.
- 가정: 플레이어 무중력(Paper `setGravity`)은 서버에 없어 거짓, 관전자는 `noPhysics`. 죽은 플레이어도 aiStep 을 돈다는 바닐라 가정은 실서버 대조가 남았다.

## 검토 반영 메모 (PR 716)
- 이동을 거절하면 바닐라는 `onGround` 가 move 의 충돌 결과로 남고 Paper(SPIGOT-5810 줄)는 move 직후 패킷 값으로 덮는다. 지금은 받아들일 때만 패킷 값을 쓴다(바닐라 쪽, 서버 물리는 바닐라가 기준). 2b 에서 이 선택을 따른다.
- `drainPending` 길(region 이 아직 검증하지 않는 접속 직후)에서는 점프·충돌 속도를 계산하지 않는다(패킷 땅 값만 반영).
- 다음 커밋 목록에 `stepOn`(마그마 등)과 baseTick 물 닿음의 `resetFallDistance`·`clearFire` 포함.
- 잠금: 작업 상태는 주인 스레드만, 읽는 쪽 volatile 스냅샷, 타 스레드 쓰기는 주인 작업으로(vitals→motion 교착 없음).
- 사다리 한계 ±0.15F·웅크림·가루눈 오르기는 몹 결과를 바꿔 충돌 장면 금 파일 2개를 갱신했다.
