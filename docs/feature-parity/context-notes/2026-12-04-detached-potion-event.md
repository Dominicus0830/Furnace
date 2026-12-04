# 월드 밖 NMS 엔티티의 EntityPotionEffectEvent (2026-12-04)

Paper `LivingEntity#addEffect`·`removeEffect`·`removeAllEffects` 는 월드 검사 없이 부른 때 `EntityPotionEffectEvent` 를 낸다(월드 밖 엔티티도). 영역 2 의 PR 678(원인 오버로드 + 서버 이벤트) 위에 잇는다. 설계 문제는 **넣을 때 같은 호출을 새 엔티티에 재생하면 이벤트가 두 번 나고, 부른 때 취소된 효과가 넣을 때 걸린다**는 것이었다.

## 구조
- 서버 샌드박스 세션에 처리기를 단다: `DetachedEntityData#potionHook(PotionHook)`. `SandboxLevel#events` 가 효과 이벤트만 받는 `GameEvents`(그 `potionEffect` 가 처리기를 부름)를 갖는다 — 서버 `LivingEntity` 의 효과 규칙(override 계산·숨은 효과·취소)을 그대로 쓴다(규칙을 호환 계층에 다시 쓰지 않는다).
- 처리기(shim `Entity.Detached#potionDecision`): Bukkit `EntityPotionEffectEvent(그 Bukkit 엔티티, 옛·새 효과, 원인, 동작, override)` 를 내고 -1(취소)/1·0(덮기) 을 돌려준다. 세션의 호출 안(그 스레드·세션 잠금 안)에서 불린다.
- **결정 재생**: 처리기가 정한 결정을 `EntityOp.StateCall#potionDecisions` 에 차례로 남긴다. 다시 재생할 때(샌드박스를 처음부터 다시 열 때·월드에 넣을 때)는 `LivingEntity.withPotionReplay(결정, …)` 가 이벤트를 내지 않고 그 결정을 차례로 쓴다(`LivingEntity#potionDecision`). 그래서 이벤트는 부른 때 한 번만 나고, 취소한 효과는 넣은 엔티티에도 없다(숨은 효과가 남는 경우도 같다).
- 결정 대기열이 비면(그 호출이 이벤트를 안 냈다) 그 뒤의 변경은 이벤트 없이 바닐라 규칙대로다.

## 시험
`NmsDetachedBukkitEntityTest#potionEffectEventsFireWhenCalledAndAreNotRefiredWhenAdded`(부른 때 이벤트·취소·넣을 때 재발 없음·넣은 엔티티에 취소한 효과 없음).

## 남은 빈칸
만료(EXPIRATION)처럼 틱이 낼 이벤트는 월드 밖 엔티티가 틱하지 않으니 없다(Paper 도 월드 밖은 틱하지 않는다).
