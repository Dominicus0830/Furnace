# 2026-12-05 레벨 줄 "바닐라 식으로 서버 채움" 첫 묶음

Paper 1.21.1 소스(paperweight 캐시의 sources.jar, 커밋 금지)로 줄마다 견줬다.
- `Level#getRainLevel(F)`·`getThunderLevel(F)`(any): 서버 `WorldClock.rainLevel(delta)`·`thunderLevel(delta)` 새로 채움(lerp 식·천둥×비 곱 그대로), 하늘빛 없는 차원은 0.
- `Level#isInWorldBounds`(pos), `LevelReader#getLightLevelDependentMagicValue`·`getPathfindingCostFromLightLevels`(pos, 서버 `BlockLevel` 기본 메서드 새로 채움), `Climate#quantizeCoord`·`unquantizeCoord`·`LightEngine#isEmptyShape`(pure).
- **한계:** 서버 `DimensionType` 은 `ambient_light` 를 들지 않아 `ambientLight()` 를 typeKey 로 정했다(네더 0.1, 그 밖 0). 플러그인이 정의한 차원 타입의 ambientLight 는 이 값에 안 닿는다 — 기존 몹 밝기 코드("오버월드 ambientLight 0")와 같은 가정. 차원 타입에 성분을 더하는 일은 따로.
- 이미 5줄(isRaining·isThundering·blockEvent·HayBlock.fallOn·SlimeBlock.stepOn)은 Paper 소스와 같음을 확인했다.
