# 디스크 저장소: 지역 파일·저장소 클래스 (2026-12-22)

플러그인이 월드 저장 파일(`region/`·`poi/`·`entities/` 의 `.mca`)을 NMS 로 직접 읽고 쓰는 길을 Paper 몸통으로 연다.

## 문제

- 지금까지 `RegionFile` 만 손으로 짠 것이 있었고, 그 위의 `RegionFileStorage`·`IOWorker`·`SimpleRegionStorage`·`ChunkStorage`·`SectionStorage` 는 밑의 필드가 없어 던졌다.
- 그냥 Paper 몸통을 붙이면 서버 월드의 저장소(`ChunkMap`·`PoiManager` 가 쥔 것)가 서버와 **같은 파일을 따로 연다.** 두 쪽이 서로의 섹터 표를 모르고 쓰면 청크가 서로 덮여 월드가 깨진다.

## 정한 것

| 누가 만든 저장소인가 | 동작 |
|---|---|
| 플러그인이 자기 폴더로 만든 것(캐시·백업·변환 도구) | Paper 몸통 그대로. 지역 파일도 Paper `RegionFile` 이 직접 연다 |
| 서버 월드의 것(`chunkMap`·`getPoiManager()`) | `RegionFileStorage` 하나를 서버 저장에 묶는다(`NmsLevelStorages`). 지역 파일을 찾는 메서드 둘과 내려 쓰기만 서버로 가고, 거기서 나온 `RegionFile` 은 서버 파일을 보는 보기다. 좌표 검사·다시 쓰기 같은 나머지는 Paper 몸통이 그 보기를 부른다 |
| 따로 떨어진 레벨(`new ServerLevel(…)`, `//regen` 꼴) | 플러그인이 준 저장 폴더의 저장소. 레벨을 닫을 때 같이 닫는다 |
| 폴더가 없는 시험용 월드 | 저장소 없음(null) |

- 읽기·쓰기는 그 파일의 서버 IO 차례(레인)에 선다: 앞서 넣은 서버 저장 뒤에 읽고, 쓴 뒤의 서버 저장은 이 값 위에 덮는다. 관심 지점·엔티티 저장소는 서버의 "읽고 덧붙이기"와 같은 잠금을 쥔다.
- 지우기(`write(위치, null)`·`clear`)를 서버 `RegionFile` 에 새로 넣었다. 순서는 바닐라와 같다: 머리표 비우기 → 외부 파일(`.mcc`) 삭제 → 섹터 놓기.
- 플러그인 저장 백엔드(`ChunkStorage` API)에는 `delete` 를 더했다. 구현하지 않은 백엔드는 "지우기를 모른다"는 예외로 실패를 알리고 값은 남는다.
- 막는 메서드는 Paper 처럼 부른 스레드에서 디스크를 기다린다. IO 차례는 플러그인 코드를 돌리지 않으므로 어느 스레드에서 불러도 서로 기다리며 멈추지 않는다.

## Paper 와 다른 점

- 서버 월드의 `RegionFile#close` 는 내려 쓰기까지만 한다. Paper 에서는 서버가 쓰는 파일이 닫혀 다음 저장이 실패한다.
- `RegionFileStorage.regionCache` 는 서버 월드의 저장소에서 비어 있다(열린 파일은 서버가 쥔다).
- 옛 넘친 청크 곁 파일(`.oversized.nbt`)은 서버가 만들지 않아 서버 월드에서는 늘 없음이다.
- `RegionFileVersion.configure` 는 플러그인이 여는 파일의 기본 압축만 바꾼다. 서버 저장의 압축은 `server.properties` 가 정한다.

## 아직 막힌 것

- `ChunkStorage#upgradeChunkTag`·`SimpleRegionStorage#upgradeChunkTag`: Paper 의 데이터 변환 표(dataconverter)가 없다.
- `PoiManager#get`·`getOrLoad`·`getOrCreate`: 구역 객체를 돌려주려면 Paper 의 청크 일정 관리자(`ChunkTaskScheduler`)가 필요하다.

시험: `RegionStorageShellTest`(전체 껍데기 — 서버 anvil 구현과 서로 읽고 쓰기, 서버 월드 저장소, 월드를 내린 뒤의 파일), 서버 `RegionFileTest`·`WorldStorageBackendTest`.
