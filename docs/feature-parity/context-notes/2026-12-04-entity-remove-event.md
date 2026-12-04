# EntityRemoveEvent(Paper 1.21.1) — 2026-12-04

## 무엇을 맞췄나
- Paper `Entity#setRemoved(reason, cause)` 는 지우기 **직전**에 `CraftEventFactory.callEntityRemoveEvent` 를 부른다. 원인이 null 이거나 ServerPlayer 면 안 낸다. 이미 지워진 엔티티라도 원인이 있으면 낸다(Paper 그대로).
- 서버 `Entity`: `discard()`(원인 없음, 이벤트 없음)·`discard(Cause)`=`remove(DISCARDED, cause)`·`kill()`=`remove(KILLED, DEATH)`·`remove(reason)`=`remove(reason, null)`.
  하위 클래스 재정의는 `remove(RemovalReason, Cause)` 하나로 옮겼다(ChestBoat·LivingEntity·AbstractMinecartContainer·Boat·Slime·FishingHook).
- 원인 지점 ~110곳을 Paper 패치의 원인과 같게 붙였다(예: 아이템 수명 DESPAWN, 줍기 PICKUP, 합치기 MERGE, 화살·탄환 HIT, 세상 밖 OUT_OF_WORLD, 청크 내리기 UNLOAD, 접속 끊김 탈것 PLAYER_QUIT, 플러그인 remove PLUGIN,
  셜커 탄환 맞음 HIT·맞아 부서짐 DEATH, 엔드 수정 폭발 피해면 DEATH 아니면 EXPLODE, 엔더의 눈 남으면 DROP 아니면 DESPAWN).
- Paper 도 원인을 안 넘기는 곳(생성 실패한 스폰·`ItemEntity.setItem` 등)은 null 그대로 — 이벤트 없음.

## 함정
- 산 엔티티의 `onBelowWorld` 는 지우지 않고 피해(fell_out_of_world 4)를 준다. OUT_OF_WORLD 이벤트는 죽지 않는 엔티티(아이템 등) 만 바로 받는다.
- 월드 밖(detached) 엔티티의 원인 있는 `remove/discard` 는 지움 표시만 하고 이벤트는 아직 안 낸다(Paper 는 월드 밖에서도 낸다) — 월드 밖 엔티티 작업에서 잇는다.

## 시험
- `EntityRemoveEventTest`(서버), `EventBridgeTest`(호환 다리).
