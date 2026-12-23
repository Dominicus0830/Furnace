# 프로파일러 명령·접속자 목록·자동 저장 설계 (2026-12-23)

대상: 분류표 묶음 E(8) · K(3) · L(1). 모두 12개, `PlayerList#tick` 은 연결 처리기 설계 8장에 있다.

## 1. 프로파일러 (묶음 E)

서버에는 `/debug`·`/perf` 가 이미 있고 틱 프로파일과 보고서 파일을 만든다. 여기서 할 일은 `MinecraftServer` 의 메서드를 그 기록기로 잇는 것이다.

| Paper 멤버 | 잇는 곳 |
|---|---|
| `isTimeProfilerRunning` `startTimeProfiler` `stopTimeProfiler` | 서버 `/debug start·stop` 의 상태. 명령과 플러그인이 **같은 상태**를 본다(명령으로 켠 것을 플러그인이 끌 수 있다) |
| `isRecordingMetrics` `startRecordingMetrics` `stopRecordingMetrics` `finishRecordingMetrics` `cancelRecordingMetrics` | 서버 `PerfRecorder` |

- 필드 `debugCommandProfiler`·`debugCommandProfilerDelayStart` 는 잇지 않는다. `DebugCommand#start·stop` 이 막힌 까닭은 필드가 아니라 `startTimeProfiler`·`stopTimeProfiler` 두 메서드이므로
  이 둘을 손으로 쓰면 풀린다. `delayStart` 는 "다음 틱부터 재기"다. 서버도 다음 전역 틱부터 재는지 확인한다.
- `stopTimeProfiler()` 가 주는 `ProfileResults`: `getNanoDuration` 과 `getTickDuration` 은 서버 값. `getTimes(경로)` 는 서버가 구역별로 재지 않으므로 빈 목록, `saveResults(경로)` 는 `false`.
  Paper 의 이 프로파일러도 `getTimes` 는 빈 목록이고 `saveResults` 는 거짓이다(바이트코드로 확인). 켜져 있지 않을 때 `stopTimeProfiler()` 는 `EmptyProfileResults.EMPTY` 다.
- `startRecordingMetrics(끝난 뒤, 보고서 뒤)`: 콜백 둘. 서버 기록기의 콜백으로 바꾼다. `ProfileResults` 는 위와 같은 보기, 보고서 경로는 서버가 쓴 폴더다. 필드 `onMetricsRecordingStopped`·`…Finished`
  는 그 콜백을 담는 자리로 둔다.
- `PerfCommand#saveResults`: `serverId` 가 막는다. Paper 의 `serverId` 는 비어 있을 수 있는 문자열이고 충돌 보고서에만 쓰인다. null 로 둔다. 그 밖은 압축 파일 만들기라 Paper 몸통이 돈다.
  압축할 폴더가 서버의 보고서 폴더(`debug/profiling`)인지 맞춘다.
- `DebugMobSpawningCommand#spawnMobs`: `NaturalSpawner.spawnCategoryForPosition(종류, 월드, 자리)` 을 부른다. 막는 것은 청크 시스템의 가까운 플레이어 표다. Paper 몸통을 풀지 말고
  **서버의 자연 생성기에 "이 자리에서 한 번" 다리**를 놓는다. 난수 순서가 서버 것과 같아야 하기 때문이다. 자리의 지역 스레드에서 돈다.
- `register` 셋은 위가 되면 풀린다. `/debugmobspawning` 은 개발판에서만 등록되므로 서버 명령으로는 올리지 않는다.
- 비용: 꺼져 있을 때 틱에 더해지는 일은 없어야 한다. 지금 기록기의 `volatile` 읽기 하나로 충분하다.

## 2. 접속자 목록 (묶음 K 의 둘)

- `reloadTagData()`: Paper 몸통은 `ClientboundUpdateTagsPacket(serializeTagsToNetwork(registries))` 하나를 모두에게 보내는 것뿐이다(레시피·발전 과제는 보내지 않는다).
  막는 것은 `PlayerList.registries`(`LayeredRegistryAccess`)다. 전체를 만들지 않고, 서버가 데이터 팩을 다시 읽은 뒤 보내는 **태그 패킷만** 모두에게 보내는 다리를 놓는다.
  서버의 다시 읽기가 태그·레시피·발전 과제를 한꺼번에 보내면 태그 부분을 떼어 낸다.
- `loadAndSaveFiles()`: **`PlayerList` 에서는 Paper 도 추상**이고 몸통은 전용 서버 목록(`DedicatedPlayerList`)에 있다. 순서(바이트코드): 밴 읽기 → 밴 쓰기 → IP 밴 읽기 → IP 밴 쓰기 →
  운영자 읽기 → 허용 목록 읽기 → 운영자 쓰기 → 허용 목록 파일이 **없을 때만** 허용 목록 쓰기. shim 의 `PlayerList` 는 그 자체가 서버 목록이라 추상으로 둘 수 없으니 이 순서를 손으로 쓴다.
  **읽기가 실패하면 그 목록은 쓰지 않는다.** Paper 의 읽기는 실패를 경고만 하고 넘어가므로 다음 쓰기가 깨진 파일을 덮을 수 있다. 자료를 지키는 쪽을 고르고 차이를 적는다.

## 3. 자동 저장 당기기 (묶음 L)

바닐라 `onTickRateChanged()`: 틱 속도가 바뀌면 `새 간격 = computeNextAutosaveInterval()` 을 구하고, 지금 남은 틱(`ticksUntilAutosave`)보다 작으면 그것으로 줄인다.
간격은 "300초 어치의 틱"(가속 중이면 실제로 잰 틱 속도, 아니면 정한 틱 속도 × 300)이고 최소 100틱이다.

- 바이트코드로 확인: Paper 의 `tickServer` 는 `ticksUntilAutosave` 를 1 줄이기만 하고 **저장에는 쓰지 않는다.** 저장은 `autosavePeriod > 0 && tickCount % autosavePeriod == 0` 이 정한다.
  그래서 Paper 에서 `onTickRateChanged()` 의 눈에 보이는 결과는 필드 값 하나뿐이고, `/tick rate` 를 바꿔도 저장 시각은 그대로다.
- 따라서 서버에 새 동작을 넣지 않는다. shim 필드 `ticksUntilAutosave` 가 서버의 저장 예약으로 이어져 있으면 이 메서드가 저장을 앞당겨 Paper 와 달라진다. 필드를 서버 예약에서 떼어 내
  Paper 처럼 "틱마다 1씩 주는 수"로만 비추고(기준 틱과 값을 적어 두고 읽을 때 뺀다. 틱마다 하는 일은 없다), 이 메서드는 위 식을 그 수에 쓴다.

## 4. 시험

1. 플러그인이 `startTimeProfiler` → 명령 `/debug stop` 이 정상 결과를 준다. 그 반대도.
2. `startRecordingMetrics` 의 콜백 둘이 한 번씩, 순서대로 온다. 이미 기록 중이면 Paper 처럼 무시하거나 새로 시작하는지 바이트코드대로.
3. `reloadTagData` 뒤 접속한 봇이 받은 패킷 종류와 순서.
4. `loadAndSaveFiles`: 깨진 `ops.json` 이 그대로 남는다.
5. `/tick rate` 를 바꾼 뒤 저장 횟수가 Paper 와 같다.
