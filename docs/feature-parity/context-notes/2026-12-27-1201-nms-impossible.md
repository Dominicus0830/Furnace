# 1.20.1 에서 채울 수 없는 내부 메서드 (2026-12-27)

플러그인이 이 메서드를 부르면 **늘 `UnsupportedNmsCall` 예외**가 나고 이름이 콘솔에 남는다. 갈래(하면 안 되는 것·안 해도 되는 것)별 개수와 전체 분류는 `2026-12-27-1201-throwing-recheck.md` 에 있다. 빈 값이나 거짓 값을 조용히 돌려주는 곳은 없다. 최신 수는 `tools/compat/throwing/run.sh` 로 센다.

## 1. Paper 청크 엔진의 안쪽 (가장 많음)
Furnace 는 청크를 읽고 만들고 내리는 일을 구역마다 따로 하는 자기 엔진으로 한다. Paper 엔진의 상태(청크마다 하나인 관리 객체, 작업 줄, 단계 올리기)가 아예 없으므로 그 상태를 바꾸는 메서드는 줄 답이 없다. 억지로 흉내 내면 같은 청크를 두 엔진이 관리해 저장이 겹친다.

| 클래스(`io/papermc/paper/chunk/system` 아래) | 까닭 | 대신 쓸 것 |
|---|---|---|
| `NewChunkHolder`, `ChunkHolderManager` 의 상태 바꾸기, `ChunkLoadTask`·`GenericDataLoadTask`·`ChunkUpgradeGenericStatusTask`·`ChunkFullTask`·`ChunkLightTask` | 엔진만 만들고 부르는 작업 객체. 플러그인이 보기를 얻을 길이 없다 | `ChunkTaskScheduler.scheduleChunkLoad`, `World#getChunkAtAsync`, 티켓(`ServerChunkCache.addRegionTicket`, `ChunkHolderManager.addTicketAtLevel` 가운데 잠금 인자가 없는 것) |
| `ChunkTaskScheduler` 의 생성자·`halt`·안쪽 `schedule` | 엔진을 만들거나 끄는 일 | 위와 같음 |
| `LightQueue`, `StarLightInterface.blockChange`·`sectionChange` | 빛 줄이 구역마다 따로 있다 | `ThreadedLevelLightEngine.checkBlock`·`relight` |
| `RegionizedPlayerChunkLoader$PlayerChunkLoaderData`, `addPlayer`·`removePlayer` | 플레이어에게 청크를 보내는 순서는 Furnace 의 네트워크 쪽이 정한다. 둘째로 등록하면 청크가 두 번 간다 | `Player#setViewDistance`·`setSendViewDistance`·`setSimulationDistance` |
| `EntityLookup` 의 안쪽 등록 메서드, `ChunkEntitySlices.unload`·`updateStatus` | 엔티티 명단의 주인은 구역이다 | `Level#addFreshEntity`, `Entity#discard`, `getEntities` |
| `RegionFileIOThread.getControllerFor`, `CancellableRead` 생성자 | 파일을 다루는 줄이 다르다 | `RegionFileIOThread.loadDataAsync`·`scheduleSave` (됨) |
| `ChunkSystem.onChunk…`, `LevelChunk` 의 불림·내려감·이웃 알림 | 엔진이 플러그인에게 알리는 쪽이지 플러그인이 부르는 쪽이 아니다 | `ChunkLoadEvent`·`ChunkUnloadEvent` |

## 2. 서버를 켜고 끄고 돌리는 부분
`MinecraftServer`·`DedicatedServer` 의 생성자, `initServer`, `runServer`, `tickServer`, `stopServer`, `spin`, `loadLevel`, `Main.main`, `ServerWatchdog`, `GameTestServer`, `PlayerList` 생성자, `ServerConnectionListener`, 접속·악수 받는 클래스, `ServerLevel.tick`, `Level.tickBlockEntities`, `ServerChunkCache.tick`, `ReloadableServerResources` 와 `WorldLoader` 의 불러오기, `Services.create`.

플러그인이 불릴 때는 서버가 이미 켜져 있다. 부르면 한 서버 안에 서버를 하나 더 켜거나 같은 틱을 두 번 돌리게 된다. 켜기·끄기·다시 읽기는 `Bukkit.shutdown`·`Bukkit.reloadData` 로, 월드는 `Bukkit.createWorld` 로 한다.

## 3. 자바가 막는 것
- 열거형 생성자(`EquipmentSlot`, `Mirror`, `Rotation`, `NoteBlockInstrument`, `Tilt`, `BorderStatus`): 자바에서 열거형은 밖에서 만들 수 없다.
- 몸통이 없는 메서드(`Feature.place`, `BiomeSource.codec`, `EntityTypeTest.tryCast`, `Structure.findGenerationPoint`): 이어받은 클래스가 답한다. 이어받은 클래스 쪽은 된다.

## 4. Paper 1.20.1 에서도 안 되는 것
`TickingTracker` 의 티켓 메서드, `DistanceManager$ChunkTicketTracker`·`$PlayerTicketTracker`. Paper 가 엔진을 바꾸면서 쓰지 않게 된 것이라 그대로 둔다. (다시 가름: `ChunkTaskPriorityQueueSorter.message`·`ChunkMap$DistanceManager` 는 Paper 에 몸통이 있고 청크 관리 객체를 다루므로 1번이다.)

## 5. 플러그인이 `Level` 을 직접 이어받았을 때만 생기는 빈 곳
서버 월드에서는 모두 된다. 플러그인이 만든 다른 `Level` 에서 비·천둥 세기, 엔드 포털에 닿기, 레드스톤 횃불이 타 버리는 계산을 부르면 예외가 난다. Paper 몸통이 읽는 필드의 값이 Furnace 에서는 서버 쪽에 있어서, 필드를 그냥 만들어 두면 서버 월드에서 거짓 값을 읽게 된다.
