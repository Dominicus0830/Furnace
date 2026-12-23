# 2026-12-23 프로파일러·서버 틱 shim (설계 profiler-and-server-tick-internals)

- `/debug`·`/perf` 와 `MinecraftServer` 의 프로파일러 메서드는 같은 상태를 본다. `startRecordingMetrics` 는 Paper(다음 틱부터)와 달리 바로 기록 중이 된다. 보고서 콜백에는 서버 압축 파일을 푼 임시 폴더를 준다(Paper 의 `PerfCommand` 가 압축한 뒤 지우므로 서버의 압축 파일은 남는다).
- 설계는 "Paper 의 목록 읽기는 실패를 경고만 해서 다음 쓰기가 깨진 파일을 덮는다"고 봤지만, 바이트코드의 `StoredUserList#load` 는 파싱 실패 때 파일을 `.backup` 으로 옮긴다. Paper 그대로 두었다.
- `ticksUntilAutosave` 는 서버의 저장 예약에서 떼어 냈다(Paper 처럼 6000 에서 틱마다 줄기만 하는 수).
- `DebugMobSpawningCommand#spawnMobs` 만 서버 자연 생성기로 이었다. `NaturalSpawner#spawnCategoryForPosition` 자체는 청크 시스템이 필요해 그대로 던진다.
