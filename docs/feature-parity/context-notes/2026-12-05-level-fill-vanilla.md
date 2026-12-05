# 2026-12-05 레벨 줄 "바닐라 식으로 서버 채움" 첫 묶음

Paper 1.21.1 소스(paperweight 캐시의 sources.jar, 커밋 금지)로 줄마다 견줬다.
- `Level#getRainLevel(F)`·`getThunderLevel(F)`(any): 서버 `WorldClock.rainLevel(delta)`·`thunderLevel(delta)` 새로 채움(lerp 식·천둥×비 곱 그대로), 하늘빛 없는 차원은 0.
- `Level#isInWorldBounds`(pos), `LevelReader#getLightLevelDependentMagicValue`·`getPathfindingCostFromLightLevels`(pos, 서버 `BlockLevel` 기본 메서드 새로 채움), `Climate#quantizeCoord`·`unquantizeCoord`·`LightEngine#isEmptyShape`(pure).
- 서버 `DimensionType` 에 `ambientLight` 성분을 더했다(기본 생성자는 바닐라 내장 JSON 값: 네더 0.1, 그 밖 0.0, 플러그인 정의 타입은 `fromDefinition` 이 정의 값을 그대로). 서버가 읽는 차원 타입은 내장·플러그인 정의뿐이라 이 둘이 데이터 출처 전부다(데이터 팩 dimension_type JSON 은 서버 동작에 읽지 않음 — 별도 항목).
- 이미 5줄(isRaining·isThundering·blockEvent·HayBlock.fallOn·SlimeBlock.stepOn)은 Paper 소스와 같음을 확인했다.
