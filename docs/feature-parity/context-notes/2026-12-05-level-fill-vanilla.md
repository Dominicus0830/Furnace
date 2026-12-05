# 2026-12-05 레벨 줄 "바닐라 식으로 서버 채움" 첫 묶음

Paper 1.21.1 소스(paperweight 캐시의 sources.jar, 커밋 금지)로 줄마다 견줬다.
- `Level#getRainLevel(F)`·`getThunderLevel(F)`(any): 서버 `WorldClock.rainLevel(delta)`·`thunderLevel(delta)` 새로 채움(lerp 식·천둥×비 곱 그대로), 하늘빛 없는 차원은 0.
- `Level#isInWorldBounds`(pos), `LevelReader#getLightLevelDependentMagicValue`·`getPathfindingCostFromLightLevels`(pos, 서버 `BlockLevel` 기본 메서드 새로 채움), `Climate#quantizeCoord`·`unquantizeCoord`·`LightEngine#isEmptyShape`(pure).
- 서버 `DimensionType` 에 `ambientLight` 성분을 더했다(기본 생성자는 바닐라 내장 JSON 값: 네더 0.1, 그 밖 0.0, 플러그인 정의 타입은 `fromDefinition` 이 정의 값을 그대로). 서버가 읽는 차원 타입은 내장·플러그인 정의뿐이라 이 둘이 데이터 출처 전부다(데이터 팩 dimension_type JSON 은 서버 동작에 읽지 않음 — 별도 항목).
- 이미 5줄(isRaining·isThundering·blockEvent·HayBlock.fallOn·SlimeBlock.stepOn)은 Paper 소스와 같음을 확인했다.

## 2차 묶음
- `Level#getSunAngle`(any, `World.getSunAngle`), `MapColor#getColorFromPackedId`(pure, 서버 `MapColor.colorFromPackedId` 새로 채움 — blocks/mapcolors 표 + modifier 180·220·255·135, 정수 나눗셈). Paper 소스와 줄마다 견줌.
- 못 연 것(이유): `canSeeSkyFromBelowWater` — 서버 `seaLevel()` 이 63 고정(바닐라는 생성기 설정: 오버월드 63·네더 32·엔드 0)이라 먼저 월드 생성기에서 해수면을 읽게 해야 한다(다음 묶음). `nextSubTickCount`·`getSharedSpawnAngle`·`isDebug` — 칸 인자가 없어 check=pos 로 못 잇고 서버 월드에 대응 값이 없다.
