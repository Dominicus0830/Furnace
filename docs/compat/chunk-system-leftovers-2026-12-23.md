# 청크 시스템의 남은 자리 (2026-12-23)

| 플러그인이 하는 일 | 되는 것 | 알아 둘 점 |
|---|---|---|
| `Level.addBlockEntityTicker`, `Level.blockEntityTickers` | 넣은 것을 서버가 그 자리 region 의 블록 엔티티들 뒤에 틱마다 부른다. 목록은 물을 때마다 모든 region 것을 이은 사본이다 | 플러그인이 넣은 것만 뺄 수 있고, 서버 블록 엔티티를 빼는 것은 거절한다. 틱에서 예외를 던지면 목록에서 빠진다. 올라오지 않은 청크에는 못 넣는다 |
| `ChunkAccess.persistentDataContainer` | Bukkit `Chunk.getPersistentDataContainer` 와 같은 값 | 플러그인이 만든 청크는 자기 것을 든다 |
| `ChunkSerializer.write`·`read` | 월드의 청크를 저장 꼴로 쓰고, 저장 꼴을 떨어진 청크로 읽는다 | 더 새 판의 청크면 Paper 는 서버를 끄고, 여기서는 예외를 준다 |
| `ServerChunkCache.onLightUpdate`, `ChunkHolder.sectionLightChanged` | 그 구역의 빛을 틱 끝에 다시 보낸다 | 바닐라처럼 그 청크가 시야 끝인 사람에게만 간다 |
| `ServerLevel.structureCheck` | 구조물 관리자가 쓰는 그 객체 | 답은 서버의 시작점 표와 생성기에서 나온다 |
| `GameEventDispatcher.post`, `CraftGameEvent` | `GenericGameEvent` 를 부르고 듣는 이들에게 알린다 | `org.bukkit.GameEvent` 의 상수도 이제 Paper 처럼 `CraftGameEvent` 다 |
| `StarLightEngine` 의 정적 도우미, 빛 저장 | 플러그인이 든 청크의 빛 배열을 만들고 저장 꼴로 쓴다 | 서버 청크의 빛은 서버가 계산한다 |
| `ServerLevel.getWireHandler` | 대체 레드스톤 계산기를 이 레벨에 대고 부를 수 있다 | 서버 레드스톤은 이것을 쓰지 않는다 |
| `MapItemSavedData.HoldingPlayer` 의 다시 보내기 표시 | 그 사람에게만 색·표식을 다시 보낸다 | 무엇을 보냈는지는 서버가 센다 |
| `WorldBorder.Settings` | 저장 꼴로 쓰고 읽기 | |

## 서버가 맡아서 막아 둔 것

월드 한 틱(`ServerLevel.tick`, `tickBlockEntities`, `runBlockEvents`, `tickCustomSpawners`, 날씨·시간 진행), 청크를 올리고 내릴 때의 콜백, 추적 표에 엔티티를 직접 넣고 빼기,
청크·구역 파일의 입출력 조종기, 플레이어별 청크 전송기. region 마다 따로 도는 서버에서 플러그인이 부르면 같은 일을 두 번 하거나 다른 스레드의 상태를 건드린다.
플러그인 100개의 요구 표에서 부르는 곳이 없다.
