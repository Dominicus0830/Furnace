# 단계별 청크 목록·가까운 플레이어·자연 스폰 셈 (2026-12-23)

Paper 는 주 스레드가 틱마다 고치는 표를 월드마다 하나씩 든다. Furnace 는 같은 값을 region 마다 나눠 들어 월드 하나짜리 표가 없다.
그래서 플러그인이 물을 때 만들어 준다(`NmsSpawning`). 몸통은 Paper 것을 그대로 쓰고, 표를 채우는 길만 손으로 이었다.

| 물음 | 주는 값 | Paper 와 다른 점 |
|---|---|---|
| `ServerLevel.moonrise$getLoadedChunks`·`getTickingChunks`·`getEntityTickingChunks` | 그 단계 이상인 청크의 새 목록 | 넣고 빼도 서버는 안 바뀐다 |
| `LevelChunk.moonrise$getChunkAndHolder` | 청크마다 하나인 짝 | 없음 |
| `ServerLevel.moonrise$getNearbyPlayers` | 청크마다 둘레 플레이어를 적은 표 | 틱마다 처음 물을 때 새로 만든다 |
| `ServerChunkCache.getLastSpawnState`·`ChunkMap.getMobCountNear` | 월드 전체의 몹을 Paper 규칙으로 센 것 | 같음. 물은 틱에만 센다(묻지 않으면 비용이 없다) |
| `LevelChunkSection.moonrise$getTickingBlockList` | 무작위 틱을 받는 칸 | 부를 때 훑어 만들어 순서가 칸 번호 순이다 |
| `Level.ticksPerSpawnCategory` | 종류마다의 스폰 간격 | 넣으면 월드 설정도 바뀐다 |
| `Level.timings` | 아무 일도 안 하는 시간 측정 칸 | 시간 측정을 켤 수 없다(Paper 기본값과 같은 꺼짐) |

- 월드 전체를 훑는 물음은 region 을 빌려 읽는다. 바쁜 region 은 틱이 끝나기를 기다리므로 틱마다 부르면 느리다.
- 서버의 자연 스폰은 이 셈을 쓰지 않는다. region 마다 자기 셈으로 돈다.
- `NaturalSpawner.spawnForChunk`·`ServerLevel.tickChunk` 는 부른 자리에서 Paper 몸통이 그대로 돈다. 서버도 그 청크를 따로 틱하므로 부르면 두 번 도는 셈이다(Paper 에서 플러그인이 부를 때와 같다).
- 플레이어마다의 스폰 반경 이벤트는 듣는 플러그인이 있을 때만 부른다. 없으면 `playerNaturallySpawnedEvent` 는 null 이고 반경은 월드 설정 값이다.
