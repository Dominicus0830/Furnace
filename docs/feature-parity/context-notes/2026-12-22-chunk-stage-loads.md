# 단계까지만 불러오는 청크 (moonrise ChunkSystem · getChunkFuture) — 2026-12-22

[4차 플러그인 비교](2026-12-22-plugin-compare-4.md)에서 "설계 필요"로 남긴 squaremap 지도 그리기의 원인과 고친 방식.

## 원인

- squaremap 은 청크마다 `ChunkSystem.scheduleChunkLoad(level, x, z, ChunkStatus.EMPTY, true, NORMAL, 콜백)` 을 부른다. 이 클래스가 전체 껍데기 모양만 있어 모든 청크 렌더가 실패했다.
- 바닐라·Paper 의 EMPTY 단계는 "디스크에 있는 것만 읽는다"이다(Paper 1.21.1-133 바이트코드로 확인): 만들지 않고, 월드에 올리지 않고, 불러오기 이벤트가 없다. 다 만든 청크는 `ImposterProtoChunk`, 없는 자리는 빈 `ProtoChunk`, 이미 올라와 있으면 그 `LevelChunk` 가 온다.
- 우리 `getChunkFuture(…, EMPTY, true)` 는 FULL 까지 만들고 있었다. 같은 뿌리라 함께 고쳤다.

## 구조 (플러그인 이름을 보지 않는다)

- 서버: `World#readStoredViewAsync` → `AnvilWorldSource#readStoredColumnAsync`. region·티켓·이벤트·엔티티 없이 저장된 청크를 풀어 `ChunkReadView` 로 준다. 로드 여부는 주인 region 의 작업 안에서 본다 — 내리는 중인 청크의 저장이 먼저 줄에 서므로 옛 내용을 읽지 않는다.
- 통로: `ChunkInternals#storedChunk`.
- 호환: `NmsChunkLoads` 한 곳이 단계 규칙을 갖고 `ChunkSystem`·`ServerChunkCache#getChunkFuture` 가 함께 쓴다. 월드에 없는 `LevelChunk` 는 고정된 읽기 보기(`furnaceFixedView`)에서 값을 읽고, 쓰기는 그 객체에만 남는다.
- 끝나는 스레드: 올라온 청크는 그 주인 region 스레드, 올리지 않은 청크는 전역 스레드(Paper 의 주 스레드 자리).

## 실측 (squaremap 1.3.2, 같은 월드를 두 서버에 복사)

Paper 로 만든 시드 12345 일반 지형, 다 만든 청크 약 980개, 접속자 없음, `fullrender`.

| | Paper 1.21.1-133 | Furnace |
|---|---|---|
| 칠한 점 (축척 3, 그림 4장) | 250,368 | 250,368 |
| 서로 다른 점 | — | 3 |
| 서버를 켠 뒤 첫 렌더 (두 번) | 4.33초 · 4.98초 | 1.72초 · 2.52초 |
| 같은 서버에서 이어서 한 번 더 | 1.21초 | 1.57초 |

- 다른 3점은 한 자리(x 286~287, z 69~70)이고 두 서버 모두 다시 그려도 그대로다. 그 청크의 블록은 두 월드가 같다. 만들어진 땅의 끝이라 이웃 청크의 바이옴을 생성기에 묻는 곳이며, 바이옴 경계의 동률 처리 차이로 본다(가정 — 값까지 맞대지는 않았다).
- 시간은 클라우드 4코어 컨테이너에서 잰 참고값이다.

## 남은 차이

- EMPTY 와 FULL 사이 단계를 만들면서 달라고 하면 다 만든 청크를 준다(서버가 중간 단계를 내주지 않는다).
- 바닐라가 남긴 생성 중 청크는 저장돼 있어도 단계 EMPTY 인 빈 청크로 준다.
- 올리지 않은 저장 청크에서 블록 엔티티 NBT·구조물을 읽는 길은 아직 없다(예외가 난다).
- 저장 청크에 쓴 것은 월드로 가지 않는다(Paper 는 그 청크가 이어서 올라가면 남는다).
- 우선순위는 값만 검사하고 순서에는 쓰지 않는다.
- `ChunkSystem` 의 `onChunk*` 훅과 플레이어 시야 등록 메서드는 넣지 않았다(서버 안쪽이 부르는 자리다).
- 따로 볼 것: 새 서버에서 플러그인이 켜진 직후 squaremap 이 `web/tiles/settings.json` 을 쓰다 `NoSuchFileException` 을 한 번 남긴다. `GlobalRegionScheduler` 작업이 월드 준비보다 먼저 돌아 폴더가 아직 없기 때문으로 보이며(가정), 곧 다시 써서 파일은 생긴다. Paper 에서는 안 나왔다.
