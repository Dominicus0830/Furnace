# 월드별·플레이어별 거리

보이는 거리(시야, `view-distance`)와 시뮬레이션 거리(`simulation-distance`)는 서버 전체 → 월드 → 플레이어 순서로 정한다. 좁은 쪽에서 정한 값이 이긴다.
규칙은 Paper 1.21.1(Moonrise `RegionizedPlayerChunkLoader`)과 같고, 다른 곳은 맨 아래 표에 있다.

## 바로 써 보기

`server.properties` — 서버 전체:

```properties
view-distance=8
simulation-distance=5
```

`furnace.yml` — 월드별. `/furnace settings` 로 바꾸거나 파일을 고치고 다시 읽으면 서버를 끄지 않아도 바로 듣는다:

```yaml
view:
  view-distance: 8        # 따로 정하지 않은 모든 월드. -1 이면 server.properties 값
worlds:
  world_nether:
    view:
      view-distance: 6
      simulation-distance: 4
```

`furnace.properties` 에 적어 둔 월드별 키도 계속 읽는다(다시 켜면 적용, 같은 월드가 양쪽에 있으면 `furnace.yml` 이 이긴다). 뒤에 월드 이름을 붙인다:

```properties
view-distance.world=10
simulation-distance.world=6
view-distance.world_nether=6
simulation-distance.world_nether=4
view-distance.world_the_end=12
```

- 월드 이름은 `level-name`(보통 `world`), `world_nether`, `world_the_end`, 플러그인이 만든 월드의 폴더 이름이다.
- 이름 자리에 `default` 를 쓰면 따로 정하지 않은 모든 월드에 듣는다(`view-distance.default=8`). 비우면 `server.properties` 값이다.
- 값은 2~32 청크.
- Paper 에서 옮길 때는 `spigot.yml` 의 `world-settings.<월드>.view-distance`·`simulation-distance` 를 설정 가져오기가 위 키로 바꿔 준다.

플레이어별은 플러그인으로 정한다(Paper 와 같은 메서드):

```java
player.setViewDistance(16);        // 이 플레이어 둘레만 16청크까지 불러와 보낸다
player.setSimulationDistance(3);   // 이 플레이어 둘레는 3청크까지만 틱한다
player.setViewDistance(-2);        // 월드 값으로 되돌리기(Paper 처럼 -1 은 "불러오는 거리 0"이라 -2 이하를 쓴다)
world.setViewDistance(6);          // 이 월드만
```

클라이언트의 렌더 거리보다 멀리 보내지는 않는다. 16청크를 보려면 플레이어도 비디오 설정의 렌더 거리를 16 이상으로 둬야 한다.

## 공식

| 값 | 계산 |
|---|---|
| tick(엔티티가 틱하는 거리. 블록 틱은 +1) | min(플레이어 tick 없으면 월드 시뮬레이션 거리, 플레이어 load 없으면 월드 시야 + 1) |
| load | max(tick + 1, 플레이어 load(= 플레이어 시야 + 1), 없으면 월드 시야 + 1) |
| 붙잡는 청크 | 플레이어에서 load + 1 정사각. 이 밖은 유예 뒤 저장하고 내린다 |
| 보내는 거리 | min(load − 1, 플레이어 send, 없으면 월드 send), 그리고 클라이언트 렌더 거리 이하, 2 이상 |

그래서 플레이어 시야를 시뮬레이션 거리보다 작게 정하면 틱 거리도 불러오는 거리까지 줄어든다(Paper 와 같다). 예: 시뮬레이션 6, `setViewDistance(4)` 면 틱 5, 불러오기 6.
여러 플레이어의 범위가 겹치는 곳은 넓은 쪽을 따른다.

| API (Furnace / Bukkit) | 뜻 |
|---|---|
| `Player#setViewDistance(v)` | 이 플레이어의 불러오는 거리 v + 1(Paper 와 같다 — 검사 없음, −2 이하면 정하지 않음) |
| `Player#setSendViewDistance(v)` | 보내는 거리만 v(음수면 정하지 않음). 불러오고 틱하는 범위는 그대로 |
| `Player#setSimulationDistance(v)` | 이 플레이어 둘레의 틱 거리 v(음수면 정하지 않음) |
| `Player#viewDistance()` / `getViewDistance` | Paper 1.21.1 그대로 load − 2(기본은 월드 시야 − 1, `setViewDistance(v)` 뒤에는 v 또는 v − 1) |
| `Player#sendViewDistance()` / `getSendViewDistance` | 지금 실제로 보내는 거리 |
| `Player#simulationDistance()` / `getSimulationDistance` | tick |
| `Player#clientViewDistance()` / `getClientViewDistance` | 클라이언트가 알린 렌더 거리(2~32, 아직 모르면 32) |
| `World#setViewDistance`·`setSimulationDistance`·`setSendViewDistance` | 그 월드만. Bukkit 은 2~32 밖이면 Paper 와 같은 `IllegalArgumentException` |
| `Furnace#setViewDistance`·`setSimulationDistance` | 서버 전체. 월드별로 정한 값도 덮는다(Paper `PlayerList#setViewDistance`) |

플러그인으로 정한 월드 값은 서버를 끄면 사라지고 설정 파일 값으로 돌아간다. 플레이어 값은 월드를 옮기거나 되살아나도 남고 접속을 끊으면 사라진다.
값이 바뀌면 달라진 것만 `set_chunk_cache_radius`·`set_simulation_distance` 로 알리고, 다음 틱부터 청크를 더 보내거나 내린다.

## Paper 1.21.1 과 다른 곳

| 상황 | Paper | Furnace |
|---|---|---|
| 클라이언트 렌더 거리가 서버보다 작을 때 | 기본 설정에서 렌더 거리 + 1 까지 보낸다 | 바닐라처럼 렌더 거리까지 |
| `World#setSendViewDistance` | 기본 설정(`auto-config-send-distance: true`)에서는 플레이어에게 듣지 않는다 | 그 월드 플레이어에게 듣는다 |
| 서버·월드의 시뮬레이션 거리가 시야보다 클 때(예: 시야 6, 시뮬레이션 10) | 시야 + 2 까지 불러와 시야 + 1 을 보낸다. `World#getViewDistance` 7 | 바닐라처럼 시야까지만(6). 클라이언트에 알리는 시뮬레이션 거리도 바닐라처럼 설정값 그대로. 플레이어에게 직접 정한 틱 거리는 Paper 처럼 불러오는 거리를 늘린다 |
