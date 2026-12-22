# 플러그인이 직접 만든 청크 (2026-12-22)

플러그인은 월드와 따로 `new ProtoChunk(…)` 로 청크를 만들어 지형을 계산하거나 되살린다. 지금까지는 청크 shim 이 늘 서버 청크의 보기라 이 생성자가 던졌다.

## 세 가지 청크
| | 만든 쪽 | 블록·바이옴 | 단계·엔티티·동굴 자국·예약 틱 |
|---|---|---|---|
| 서버 청크의 보기(`LevelChunk`·`ImposterProtoChunk`) | 서버 | 서버 값 | 서버 값 |
| 생성 단계의 청크(`NmsStageChunk`) | 서버 생성기 | 서버 생성 중 값 | 서버가 쥔다. 읽고 쓰면 `UnsupportedNmsCall`(조용히 잃지 않게) |
| 따로 만든 청크 | 플러그인 | 자기 섹션 | 자기 필드. 몸통은 Paper |

손 조각 `ChunkAccess` 는 서버 월드가 없으면(`furnaceLoose()`) 자기 필드를 쓴다. 필드 이름과 형은 Paper 와 같아서 나머지 메서드는 Paper 몸통이 그대로 읽는다.
서버 것이 아닌 하이트맵은 `Heightmap` 이 칸 256개를 스스로 들고 바닐라처럼 고친다.

## 빛
`starlight$get…Nibbles` 는 서버 청크에서는 **그때의 사본**이다. 갈아 끼우기(`starlight$set…`)는 서버 청크에서 `UnsupportedNmsCall` 이다. 서버 빛은 서버 빛 엔진만 고친다.
따로 만든 청크에서는 Paper 처럼 넘긴 배열을 그대로 쥔다.

## 청크 단계표
`ChunkStatus` 는 하이트맵 묶음·청크 종류와 Paper 가 단계마다 적는 값까지 갖는다. `ChunkStep` 은 거리마다 필요한 단계를 답한다. 단계의 일(`ChunkStep#apply`) 가운데
빛과 스폰은 Paper 몸통이고, 서버 월드의 생성기·구조물 색인을 바꾸는 단계는 서버 생성기만 하므로 던진다.

## Paper 와 다른 것
- 따로 만든 청크는 서버 월드에 넣을 수 없다(이식한 서버 코드에 넘기면 `UnsupportedNmsCall`). 내용을 월드에 옮기려면 섹션을 서버 청크의 섹션 배열에 넣는다.
- `LevelChunkSection(Registry, Level, ChunkPos, int)` 은 광석 숨기기용 값을 팔레트에 미리 넣지 않는다. 이 서버는 패킷을 만들 때 숨긴다.
  `PalettedContainer` 에 값을 직접 넘기는 생성자는 Paper 처럼 미리 넣는다.

확인: `PluginChunkShellTest`.
