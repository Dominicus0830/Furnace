# `World#getWorldFolder` 와 네더·엔드 폴더 (2026-12-22)

- Paper 1.21.1 `getWorldFolder` 는 차원 폴더가 아니라 level.dat 이 있는 월드 폴더다(`world_nether`, 추가 네더 월드 `<이름>`). 플러그인은 거기에 `DIM-1`·`DIM1` 을 붙여 청크를 찾는다(BlueMap, Chunky, FAWE `getStoragePath`, BentoBox 소스에서 확인).
- Furnace 는 추가 월드에도 `<이름>/DIM-1` 을 주고 있었다 → `<이름>` 으로 고침. API `World#folder()`(차원 폴더)·`levelFolder()` 는 그대로다.
- 네더 폴더를 옮기지 못한 서버(KEPT)만 `world/DIM-1` 을 준다. `world` 를 주면 안 된다: `region/` 이 오버월드 청크라, 네더를 정리하는 플러그인(dynmap 식 `폴더/region`)이 오버월드를 읽거나 지운다.
- BlueMap 5.14 재현(빈 폴더에서 새 서버): `world/DIM-1` 이 아직 없으면 혼합 서버용 보정(`Files.exists`)이 안 걸려 id 가 `dim_1`·`dim1` 이 되고, 설정의 `world: "world/DIM-1"` 이 틀려 지도가 "does not exist" 로 안 뜬다. 설정은 `maps` 폴더가 없을 때만 만들므로 계속 틀린 채 남는다.
  바닐라 `ServerChunkCache` 생성자는 차원의 `data` 폴더를 만든다 → `WorldManager.build` 도 만든다. 고친 뒤 id 는 `world`·`world_the_nether`·`world_the_end` 이고 세 지도가 모두 올라온다. Paper 와 다른 것은 네더 id(`world_nether`)다.
- `--universe` 에 절대 경로를 주면 BlueMap 의 보정(`Path.subpath`)이 앞의 `/` 를 잃는다(BlueMap 코드에서 읽음, 돌려 보지는 못함). 기본값 `.` 에서는 문제없다.

## 저장 위치를 Paper 배치로 (도미니코 결정, 12-22)
- `BukkitWorldImport.place` 가 기동 때 차원마다 자리를 정한다. 결과 NONE·IMPORTED·MOVED·KEPT. 그 자리가 `World.levelRoot()` 이고 `worldDir()` 는 여전히 주 월드 폴더(플레이어 데이터 등)다.
- 옮기기는 `ATOMIC_MOVE` 한 번이다. 복사로 대신하지 않는다(다른 디스크면 KEPT). 컨테이너가 `world` 만 볼륨으로 이어 둔 경우 새 자리로 복사하면 컨테이너와 함께 사라지기 때문이다.
- 두 자리에 다 청크가 있으면: Furnace 가 연 적 있는 월드(level.dat `ServerBrands`)는 주 월드 폴더 안의 것이 이긴다(옛 Furnace 로 되돌렸다 온 경우, 옛 백업을 되돌린 경우, 옛 가져오기의 원본이 남은 경우 모두 그쪽이 최신). 처음 넘어온 Paper 서버는 Paper 폴더가 이긴다. 진 쪽은 월드 폴더 밖 `<이름>.replaced-<시각>` 으로 치운다. 월드 폴더 안에 두면 백업이 틱을 붙잡은 채 통째로 복사한다.
- 치울 때는 `level.dat` 까지 폴더째 옮긴다. 남겨 두면 다음 기동이 옛 드래곤 전투·규칙을 가져온다.
- 차원 폴더의 `level.dat` 은 주 파일의 사본이다(`DimensionLevelDat`, 표시 `furnace:derived`). BlueMap 이 폴더마다 하나를 바란다. Paper 가 저장하면 모르는 칸을 버린다고 보고(가정 — Paper 로 직접 확인하지 않음) 표시가 없으면 Paper 가 쓴 것으로 여겨 상태를 가져온다. 보더·월드 PDC 는 Furnace 가 읽지 않지만 사본에 지켜 둔다.
- 확인: 옛 판으로 네더·엔드에 블록을 놓은 서버 → 새 판에서 그대로, 옛 판으로 되돌려 고친 것도 새 판에서 그대로, 백업 zip 에 `world_nether/` 포함, 새 서버의 BlueMap id 는 `world`·`world_nether`·`world_the_end`.
