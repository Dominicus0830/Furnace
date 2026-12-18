# 몹 목표 API(`Bukkit.getMobGoals()`) — Paper 와 다른 점 (2026-12-18)

Paper 의 `MobGoals`(목표 넣기·빼기·찾기·돌고 있는 목표 보기)를 붙였다. 몸통은 Paper 1.21.1 바이트코드 그대로(`PaperMobGoals`·`PaperCustomGoal`·
`PaperVanillaGoal`·`MobGoalHelper`)이고 NMS 몹·선택기 보기 위에서 돈다. 바닐라 목표 이름표는 Paper 와 같다(예: 닭 → `float`·`panic`·`breed`·`tempt`·
`follow_parent`…, 스켈레톤 근접 공격 → `abstract_skeleton_melee`, `NearestAttackableTargetGoal` → `nearest_attackable`).

## Paper 와 다른 점 (알고만 있으면 됨)
1. **깃발 없는 목표끼리 서로 막지 않는다(전부터의 G4 결정 그대로).** Paper 는 깃발 없는 목표(바닐라 `FollowParentGoal`·`OpenDoorGoal`, 종류 없이 넣은 플러그인 목표)에
   `UNKNOWN_BEHAVIOR` 칸을 줘 한 번에 하나만 돌게 한다. Furnace 는 바닐라처럼 같이 돈다. 목록 보기(`getAllGoals(mob, UNKNOWN_BEHAVIOR)`)는 Paper 와 같다.
2. **꺼진 플러그인의 목표는 스스로 빠진다.** Paper 는 플러그인이 꺼져도 그 목표를 계속 부른다(꺼진 클래스로더의 코드를 부르게 됨).
3. **스레드:** 몹을 가진 region 스레드에서는 바로 된다. 비동기 스레드는 그 몹의 주인 스레드를 기다리고, 다른 region·전역 스레드에서 남의 몹을 부르면
   `ThreadOwnershipException`(다른 NMS 목표 조작과 같은 규칙).
4. **Furnace API 로 넣은 목표**(`MobAi.addGoal`)는 Paper 쪽에서 그 이름표(`이름공간:이름`)와 엔티티 클래스 `Mob` 으로 보인다(Paper 에는 없는 경우).

**추천:** 그대로 둠.
