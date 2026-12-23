# 이웃 갱신기·월드 경계·지도·구조물 묶음 (2026-12-22)

## 이웃 블록 갱신기 (`Level.neighborUpdater`)

- `NmsNeighborUpdater` 하나가 바닐라 `NeighborUpdater` 의 네 메서드를 서버의 같은 메서드로 넘긴다. 연쇄 갱신의 순서와 한도는 서버의 갱신기가 정한다.
- 그 칸을 가진 region 스레드에서만 부를 수 있다. 다른 스레드에서 부르면 이미 있는 블록 쓰기와 같은 오류가 난다.

## 월드 경계

- `CraftWorldBorder` 와 `Level.getWorldBorder()` 가 같은 NMS 객체를 쥔다(Paper 와 같다). 전에는 부를 때마다 새로 만들었다.
- `BorderChangeListener` 는 서버 경계가 바뀔 때 불린다. 명령으로 바꾸든 플러그인이 바꾸든 같다.

## 지도 (`MapItemSavedData`)

- `carriedBy`·`carriedByPlayers`·`getHoldingPlayer` 는 서버가 지도마다 적는 드는 사람 목록을 비춘다.
- 목록에 없는 사람을 `getHoldingPlayer` 로 물으면 바닐라처럼 새로 적는다.

## 구조물 묶음과 배치 상태

- `worldgen/structure_set` 등록표를 서버가 쓰는 데이터에서 읽는다. 데이터 팩이 바꾼 묶음도 들어간다.
  다른 묶음을 가리키는 배치 조건(exclusion zone)이 있으면 가리키는 묶음을 먼저 읽는다.
- `ServerChunkCache.getGeneratorState()` 는 월드마다 처음 물을 때 Paper 의 `ChunkGeneratorStructureState` 를 만든다. 요새 자리 계산이 무거워 월드를 켤 때 만들지 않는다.
- 시험은 씨앗 0 오버월드에서 묶음마다 100×100 청크를 서버 생성기와 견준다. 요새 고리는 자리 전부를 견준다.
- 플러그인이 묶음 등록표를 바꾸는 것은 서버 생성에 반영되지 않는다. 서버는 자기 데이터로 만든다.

## Paper 내부 인터페이스 되돌리기

전체 껍데기는 `ca/spottedleaf` 인터페이스를 상속 목록에서 뺐다. 그런데 옮겨 온 Paper 몸통 가운데 그 인터페이스로 바꿔 부르는 것이 있었다.
이런 몸통은 채워진 것으로 세어졌지만 부르면 `IncompatibleClassChangeError` 나 `ClassCastException` 이 났다(예: `ServerChunkCache.isPositionTicking`, `EntityGetter.getEntityCollisions`, `Entity.shouldBeSaved`).
생성기가 산출물을 훑어, 실제로 쓰이는 인터페이스만 Paper 가 적은 클래스에 되돌린다(`InternalInterfaces`).
