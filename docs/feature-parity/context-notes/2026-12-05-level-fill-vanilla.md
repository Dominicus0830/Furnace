# 2026-12-05 레벨 줄 "바닐라 식으로 서버 채움" 첫 묶음

Paper 1.21.1 소스(paperweight 캐시의 sources.jar, 커밋 금지)로 줄마다 견줬다.
- `Level#getRainLevel(F)`·`getThunderLevel(F)`(any): 서버 `WorldClock.rainLevel(delta)`·`thunderLevel(delta)` 새로 채움(lerp 식·천둥×비 곱 그대로), 하늘빛 없는 차원은 0.
- `Level#isInWorldBounds`(pos), `LevelReader#getLightLevelDependentMagicValue`·`getPathfindingCostFromLightLevels`(pos, 서버 `BlockLevel` 기본 메서드 새로 채움), `Climate#quantizeCoord`·`unquantizeCoord`·`LightEngine#isEmptyShape`(pure).
- 서버 `DimensionType` 에 `ambientLight` 성분을 더했다(기본 생성자는 바닐라 내장 JSON 값: 네더 0.1, 그 밖 0.0, 플러그인 정의 타입은 `fromDefinition` 이 정의 값을 그대로). 서버가 읽는 차원 타입은 내장·플러그인 정의뿐이라 이 둘이 데이터 출처 전부다(데이터 팩 dimension_type JSON 은 서버 동작에 읽지 않음 — 별도 항목).
- 이미 5줄(isRaining·isThundering·blockEvent·HayBlock.fallOn·SlimeBlock.stepOn)은 Paper 소스와 같음을 확인했다.

## 3차(canSeeSkyFromBelowWater)
- Paper 1.21.1 `Level.getSeaLevel()` 은 63 고정(생성기 해수면은 1.21.2+) — 서버 `ChunkLevel.seaLevel()` 63 이 맞다(앞 노트의 "생성기에서 읽게" 는 틀렸다, 바로잡음). `ChunkLevel.canSeeSkyFromBelowWater` 새로 채움: 바다 높이 위는 canSeeSky, 아래는 바다 높이 칸이 보이고 사이 칸에 `lightBlock>0 && !liquid()` 블록이 없을 때. `liquid()` 속성 블록은 물·용암·거품 기둥(Paper `Blocks.java` 의 `.liquid()` 세 곳).
- `setRainLevel`·`setThunderLevel` 은 열지 않았다: 바닐라는 레벨마다 값을 따로 들지만 서버 날씨 시계는 차원이 공유해 한 레벨만 바꿀 수 없다(정직하게 못 함).

## 2차 묶음
- `Level#getSunAngle`(any, `World.getSunAngle`), `MapColor#getColorFromPackedId`(pure, 서버 `MapColor.colorFromPackedId` 새로 채움 — blocks/mapcolors 표 + modifier 180·220·255·135, 정수 나눗셈). Paper 소스와 줄마다 견줌.
- 못 연 것(이유): `nextSubTickCount`·`getSharedSpawnAngle`·`isDebug` — 칸 인자가 없어 check=pos 로 못 잇고 서버 월드에 대응 값이 없다.
