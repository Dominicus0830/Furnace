# `World#getWorldFolder` 와 네더·엔드 폴더 (2026-12-22)

- Paper 1.21.1 `getWorldFolder` 는 차원 폴더가 아니라 level.dat 이 있는 월드 폴더다(`world_nether`, 추가 네더 월드 `<이름>`). 플러그인은 거기에 `DIM-1`·`DIM1` 을 붙여 청크를 찾는다(BlueMap, Chunky, FAWE `getStoragePath`, BentoBox 소스에서 확인).
- Furnace 는 추가 월드에도 `<이름>/DIM-1` 을 주고 있었다 → `<이름>` 으로 고침. API `World#folder()`(차원 폴더)·`levelFolder()` 는 그대로다.
- 기본 네더·엔드·데이터 팩 차원은 주 월드 폴더를 같이 써서 `world/DIM-1` 을 계속 준다. `world` 를 주면 안 된다: `region/` 이 오버월드 청크라, 네더를 정리하는 플러그인(dynmap 식 `폴더/region`)이 오버월드를 읽거나 지운다.
- BlueMap 5.14 재현(빈 폴더에서 새 서버): `world/DIM-1` 이 아직 없으면 혼합 서버용 보정(`Files.exists`)이 안 걸려 id 가 `dim_1`·`dim1` 이 되고, 설정의 `world: "world/DIM-1"` 이 틀려 지도가 "does not exist" 로 안 뜬다. 설정은 `maps` 폴더가 없을 때만 만들므로 계속 틀린 채 남는다.
  바닐라 `ServerChunkCache` 생성자는 차원의 `data` 폴더를 만든다 → `WorldManager.build` 도 만든다. 고친 뒤 id 는 `world`·`world_the_nether`·`world_the_end` 이고 세 지도가 모두 올라온다. Paper 와 다른 것은 네더 id(`world_nether`)다.
- `--universe` 에 절대 경로를 주면 BlueMap 의 보정(`Path.subpath`)이 앞의 `/` 를 잃는다(BlueMap 코드에서 읽음, 돌려 보지는 못함). 기본값 `.` 에서는 문제없다.
- 남은 결정: `docs/user-todo/entries/2026-12-22-nether-end-folder-layout.md`.
