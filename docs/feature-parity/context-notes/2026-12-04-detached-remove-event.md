# 월드 밖 NMS 엔티티의 EntityRemoveEvent (2026-12-04)

영역 2 의 PR 685(서버 `EntityRemoveEvent`) 위에 월드 밖 엔티티를 잇는다. Paper 근거: `Entity#setRemoved(reason, cause)` 는 지우기 **직전**에 `CraftEventFactory.callEntityRemoveEvent`(원인이 null 이거나 플레이어면 안 냄, 이미 지워졌어도 원인이 있으면 냄)를 부르고, `CraftEntity#remove` 는 `discard(generation ? null : PLUGIN)`.

## 구현
- shim `Entity#remove(reason, cause)` 의 월드 밖 분기: 원인이 있으면 Bukkit `EntityRemoveEvent(getBukkitEntity(), cause)` 를 내고(잠금 밖 — 처리기는 플러그인 코드) 지운 것으로 표시한다. `discard()`(원인 없음)는 이벤트 없음.
- `CraftEntity#remove`: 월드 밖(`DetachedEntityHandle#stillDetached`)이면 Paper 와 같게 `getHandle().discard(generation ? null : PLUGIN)`. 월드 안은 지금처럼 서버 길(서버가 PLUGIN 으로 이벤트).
- 탈것·승객 내리기(`stopRiding`)는 탑승 묶음에서 잇는다.

## 남은 빈칸
`EntityPotionEffectEvent`(영역 2 의 PR 678 원인 오버로드 병합 뒤 월드 밖 엔티티의 기록 프록시 쓰기에 잇는다).
