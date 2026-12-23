# 밤 땅 위에서 괴물이 안 생기던 문제 (2026-12-23)

- 렉 장면(자연 스폰·몹 생성기)을 재다가 찾았다: 600틱 동안 생성기 40개, 밤의 평지 모두 몹 0마리.
- 바닐라 1.21.1 바이트코드: `Monster.getWalkTargetValue = −getPathfindingCostFromLightLevels(pos)`, `getPathfindingCostFromLightLevels = 밝기 곡선 − 0.5`. `PathfinderMob.checkSpawnRules` 는 이 값이 0 이상일 때 참이라 밝기 11 까지 자리를 받아들인다(그 앞의 `isDarkEnoughToSpawn` 이 더 좁게 거른다).
- Furnace 의 `Monster`·`Turtle`·`Guardian` 은 식을 베껴 쓰면서 `− 0.5` 를 빠뜨렸다. 괴물은 밝기가 정확히 0 인 곳(빛 없는 동굴)에서만 생기고, 하늘빛이 드는 밤의 땅 위(밝기 4)에서는 저절로도 생성기로도 생기지 않았다.
- `Mob.getLightLevelDependentMagicValue` 는 차원의 기본 밝기(네더 0.1)를 빠뜨렸다.
- 고친 방법: 모두 `BlockLevel.getPathfindingCostFromLightLevels`·`getLightLevelDependentMagicValue` 하나를 부른다. 식을 다시 베껴 쓰지 말 것.
- 못 잡았던 까닭: 스폰 시험의 어두운 레벨이 밝기 0 이었다. `NaturalSpawnerTest.walkTargetValueFollowsVanillaLightCurve` 가 0~15 를 모두 본다.
- 실제 서버 비교(평지, 한밤, 크리에이티브 봇 한 명, 48초 뒤 좀비·스켈레톤·크리퍼·거미 합): 바닐라 1.21.1 64마리, 고치기 전 Furnace 0마리, 고친 뒤 67마리. 동굴 거미 생성기: 바닐라 2, 고치기 전 0, 고친 뒤 3.
