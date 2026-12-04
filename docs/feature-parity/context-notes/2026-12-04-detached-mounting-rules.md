# 월드 밖 탑승의 규칙 판정 · 월드 밖↔월드 안 탑승 (2026-12-04)

앞선 `2026-12-04-detached-mounting.md` 의 남은 빈칸 두 개를 채우거나 근거를 남긴다.

## 강제 없는 startRiding (채움)
Paper `startRiding(entity, force)`: 같은 탈것·`couldAcceptPassenger`·순환은 force 와 무관하게 거절, force 가 아니면 `canRide(승객)`(웅크리지 않음·`boardingCooldown<=0`)과 `entity.canAddPassenger(승객)`(종류별: 보트 둘·수레 하나·낙타 셋·스트라이더 하나…)을 더 본다.
- 이 규칙은 서버 엔티티 종류 코드에 있고 탈것의 지금 승객 수에 달려 있어서, 월드 밖에서 서로 태운 연결을 **서버 샌드박스 세션에도 거울처럼** 둔다(`DetachedEntityData#ride/dismount/eject` → `Entity#mountInSandbox` 등, 이벤트 없음). shim 의 연결 표와 같이 바뀌고(전역 잠금 `LINKS` 안), 규칙 거절(false)이면 둘 다 안 바뀐다. 넣을 때는 서버가 묶음 명세로 새로 태우는 기존 길 그대로다.
- 내릴 때 승객의 `boardingCooldown = 60` 도 샌드박스가 센다. 월드 밖 엔티티는 틱이 없어 이 기다림이 풀리지 않는다 — Paper 도 같다(`baseTick` 이 줄인다). 강제 태우기(Bukkit `addPassenger`)에는 영향 없다.
- loadEntityRecursive 로 태운 묶음도 같은 길(강제)을 타서 세션이 같은 연결을 갖는다.
- 저장의 `Passengers` 는 이제 서버 세션이 거울 연결로 직접 쓴다(shim 이 따로 만들지 않는다). 탄 엔티티 자신의 `save` 는 Paper 처럼 거짓, `saveAsPassenger` 는 승객까지.
- Paper `setRemoved`: 지움 이유가 destroy 면 `stopRiding`(탄 탈것에서 내림), 청크 언로드가 아니면 승객을 모두 내린다 — 월드 밖 엔티티를 지울 때도 같게 한다(`Detached#onRemoved`).

## 월드 밖 ↔ 월드 안 탑승 (Paper 도 뜻이 정해져 있지 않아 그대로 둠)
Bukkit `addPassenger` 는 `startRiding(v, true)` 라 월드 밖 승객이 월드의 탈것에 타면 Paper 는 막지 않는다. 그러나 탈것의 `passengers` 에 월드에 들어 있지 않은(틱·저장·청크 소유가 없는) 엔티티가 끼어 이후 `positionRider`·저장·언로드가 모두 그 엔티티를 월드 엔티티로 다루게 된다 — 결과를 관측해 검증할 수 있는 동작이 아니다(승객은 어디에도 틱하지 않고 탈것 저장에만 끼는 식으로 갈린다). 반대(월드 승객 + 월드 밖 탈것)도 같다. 그래서 `UnsupportedNmsCall`/`UnsupportedFeature` 로 분명히 던지고, 필요한 플러그인이 나오면 그 모양(예: 넣을 때 월드 탈것에 태워 넣기)을 따로 정한다.

## 남은 차이
- 내릴 때 살아 있는 승객을 내릴 자리로 옮기는 `LivingEntity` 의 dismount 위치 보정은 월드 밖에서 하지 않는다(연결만 끊는다) — 앞선 동작과 같다.
