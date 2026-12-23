# 월드·청크의 남은 자리에서 배운 것 (2026-12-23)

설계는 `docs/compat/level-parts-2026-12-23.md`.

- **서버 스레드에서 기다리는 Bukkit 메서드를 의심할 것.** `CraftWorld.awaitFor(handle.…)` 는 region 스레드에서 끝나지 않은 Future 를 만나면 예외다.
  시험 스레드에서만 부르는 시험은 통과한다. 이런 메서드는 `scheduler(pos).execute(…)` 안에서도 불러 볼 것.
- **게임 이벤트 코덱은 등록표를 아는 ops 가 있어야 한다.** `NbtOps.INSTANCE` 로 바로 읽으면 "Can't access registry" 다. `registryAccess().createSerializationContext(ops)` 로 감싼다.
- **Paper 의 `ChunkAccess.getSkyLightSources()` 는 null 이다.** 하늘빛 시험을 바닐라 값으로 적으면 틀린다.
- **`FurnaceTestServer` 의 오버월드에는 떠돌이 상인 값이 없다.** 실제 서버는 켤 때 level.dat 에서 넣는다. 시험에서는 `World.wanderingTraderState(…)` 로 넣는다.
- 명세의 `class` 줄로 인터페이스를 적을 때 바닐라에서 몸통이 있는 메서드는 손 조각에 쓰고 `-> @hand pure` 로 적는다. 얇은 껍데기에서 `@Override` 를 쓰려면 `ref` 아래에 메서드 줄이 있어야 한다.
