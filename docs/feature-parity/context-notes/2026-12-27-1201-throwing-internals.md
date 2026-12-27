# 1.20.1 던지는 내부 메서드 채우기 (2026-12-27)

플러그인이 부르면 `UnsupportedNmsCall` 을 던지던 CraftBukkit·Paper 내부·바닐라 메서드를 줄인 기록이다. 세는 도구는 `tools/compat/throwing/run.sh`(결과는 `build/throwing/`,
바닐라 이름이 든 `throwing.tsv` 는 커밋·공유하지 않는다).

## 규칙으로 푼 것
- 몸통 복사 범위에 CraftBukkit 과 Paper 내부(`io/papermc`, `com/destroystokyo`, `ca/spottedleaf`)를 넣었다(`BodyCopies#copyScope`).
- Paper 내부 껍데기는 클래스 초기화 덫 대신 멤버마다 막는다(`FullShells#judgedPerMember`). 값 없는 필드는 플러그인 코드는 연결기(`NmsSymbols#linkJudged`), 리플렉션은
  `NmsReflect` 가 표지 예외로 바꾼다. **손으로 쓴 Paper 클래스에 껍데기 멤버가 섞인 경우(`MCUtil`)도 판정해야 한다** — 클래스 표지만 보면 값 없는 필드가 조용히 null 로 읽힌다.
- 서버와 이어질 필요가 없는 Paper 자료 구조 패키지는 바이트 그대로 싣는다(`WholeClasses.PACKAGES`). 되돌린 필드의 거울을 읽는 클래스가 든 패키지
  (`com/destroystokyo/paper/util/misc/`)는 안 된다.
- 열거형 정적 초기화에서 상수가 아닌 문장(번호 표 채우기 `for`)도 값 조각으로 옮긴다.

## 손으로 채운 것
- `CraftBlockEntityState(World, BlockEntity)` 와 종류별 Paper 생성자 43개: 블록 엔티티는 생성자 인자의 **맨 끝**(`adopt`)에서 한 번만 쓰는 자리에 두고 몸 생성자가 바로 비운다.
- `CraftInventorySmithing`: 그 전에는 대장장이 창의 `PrepareSmithingEvent#getInventory` 가 형 변환 오류였다.
- `ReloadableServerResources#listeners`: 서버 데이터를 그 자원 관리자의 팩 순서로 한 번 다시 읽는 차례 하나. Paper 처럼 `ServerResourcesReloadedEvent` 는 부르지 않는다.
- `WatchdogThread`: `tick()` 이 서버 감시자의 멈춘 시간을 지금부터 다시 세게 한다. WorldEdit 은 `instance`·`lastTick` 필드를 리플렉션으로 먼저 본다.

## 남은 것
청크·빛 엔진 객체를 플러그인이 새로 만드는 자리(`ServerChunkCache`·`ThreadedLevelLightEngine` 생성자, `ChunkStatus#generate`)는 아직 던진다.
