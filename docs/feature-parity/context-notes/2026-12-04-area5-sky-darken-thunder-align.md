# 2026-12-04 영역5: 하늘 어둠·천둥·밝기·저장 표시를 바닐라대로 (서버 쪽 손 수정)

Paper 1.21.1 바이트코드(`Level`, `LevelReader`, `LevelAccessor`, `ServerLevel.tick`)와 대조해 서버가 달랐던 곳을 맞췄다.

- **skyDarken 은 저장 칸**: 바닐라 `updateSkyBrightness` 는 `ServerLevel.tick` 에서 날씨 진행(`advanceWeatherCycle`)·밤 건너뛰기 뒤, `tickTime` 앞에서 한 번 계산해 `skyDarken` 에 저장하고 `getSkyDarken`·`isDay`·`isNight`·`getMaxLocalRawBrightness` 가 그 값을 읽는다(첫 틱 전은 0). 서버는 부를 때마다 계산해 시간이 한 틱 앞섰다.
  → `World.skyDarken`(volatile) + `World.updateSkyBrightness(clock)`, `ServerCore.tick` 이 `tickSleep` 뒤 `advanceGameTime` 앞에서 차원마다 갱신. `ChunkLevel.skyDarken()` 은 `LevelServices.skyDarken()`(차원 래퍼가 `World` 칸을 돌려줌)을 읽고, 저장 칸이 없는 서비스(시험용 가짜 등)는 옛 계산으로 돌아간다. 식은 `getRainLevel(1.0F)`·`getThunderLevel(1.0F)`(= 천둥 × 비) 그대로(`BlockLevel.skyDarkenOf`).
- **isDay/isNight**: 바닐라는 `!hasFixedTime`(고정 시각 없음)이고 `isNight = !hasFixedTime && !isDay`. 서버는 `hasSkyLight` 로 판정해 데이터팩 차원(하늘빛 있고 고정 시각 있는 차원 또는 그 반대)에서 달랐다.
- **비·천둥 임계**: `getRainLevel(1.0F)` 는 `Mth.lerp(1, o, c)`(float 오차 포함)이고 비교는 double(`> 0.2`, `> 0.9`). 서버는 float 직접 비교(`> 0.2f`)였다. 천둥은 `getThunderLevel(1.0F) = lerp(...) × getRainLevel(1.0F)` 이고 `hasSkyLight && !hasCeiling` 일 때만 — 서버는 천둥 세기만 보고 천장 조건이 없어 맑아지는 틱에 4틱 늦게 꺼졌다. `WorldClock.rainLevelLerp/thunderLevelLerp/isRaining/isThundering`.
- **getMaxLocalRawBrightness(pos)**: 가로 ±3천만 밖은 15, 안은 `getRawBrightness`(바닐라 본문).
- **blockEntityChanged**: 바닐라 `LevelChunk.setUnsaved(true)`(청크 자체를 dirty 로). 서버는 region 저장 목록에만 올려 dirty 가 아닌 청크는 저장 때 건너뛰었다 → 블록 엔티티 내용만 바뀌면 저장되지 않을 수 있던 실제 버그. `col.markDirty()` 추가.
- **levelEvent(type,pos,data)**: 바닐라 `levelEvent(null, ...)` 오버로드(`BlockLevel.levelEvent(int, Pos, int)`). 옛 짝 `globalLevelEvent` 는 다른 메서드라서 쓰지 않는다.
- 이식 줄: `Level#getSkyDarken/isDay/isNight`(any, `World` + `@PortAnyThread`), `Level#blockEntityChanged`, `LevelReader#getMaxLocalRawBrightness`, `LevelAccessor#levelEvent`.

## 남은 틈
- `Level#isRaining`·`isThundering` 이식 줄은 아직 없다: 천둥 계산이 차원 래퍼(하늘빛·천장)와 시계에 걸쳐 있고 `World` 에 값이 없다.
- `getRawBrightness` 는 빛 칸이 없는 청크에서 `15 - skyDarken`(TODO(빛)) — 바닐라는 빛 엔진 값. 빛 엔진 쪽 작업과 함께.
- `DimensionSpawners`(포위)는 아직 자체 계산(`BlockLevel.skyDarken(...)`)을 쓴다 — 저장 칸으로 바꾸는 것은 다음 PR.
