# 청크 내부를 부르는 표본 플러그인 길 채우기 (2026-12-16)

## 조사 (표본 100개)
Modrinth 1.21.1 Paper·Spigot·Bukkit 플러그인 다운로드 수 상위 100개(`tools/compat/fetch-sample-plugins.py`)를 바이트코드로 훑었다. 1.21.1 에서 실제 도는 어댑터(`v1_21_R1`·`v1_21`·`v121`·버전 없는 것)만 센다.
Paper 청크 내부(Moonrise·ChunkMap·ChunkHolder·ServerChunkCache·LevelChunk 섹션·PalettedContainer·RegionFile·엔티티 찾기)를 부르는 플러그인은 13개.
이미 시험이 있던 5개(FAWE·Axiom·Voxy·squaremap·Orebfuscator), 이번에 시험을 붙인 5개(Geyser·WorldEdit·LagFixer·Dynmap·AxGraves), 그 밖에 GSit·Chunksmith·Terra.
Paper 스케줄러·대기열을 기대하고 고치는 플러그인, Unsafe·VarHandle 로 청크 내부를 건드리는 플러그인은 표본에 0개.

## 이번에 채운 것 (Paper 1.21.1 jar 와 서명으로 대조)
- GSit: `Level#getEntities()`(Paper 는 public 추상)와 `ServerLevel#getEntities()` 가 Moonrise `EntityLookup` 을 돌려준다. 전에는 익명 `LevelEntityGetter` 라 GSit 의
  `instanceof EntityLookup` 이 거짓이 되어 좌석 엔티티 넣기가 말없이 false 였다. `EntityLookup` 은 `LevelEntityGetter<Entity>` 를 구현하고 `hasEntity` 가 있다.
- Dynmap: `ChunkAccess.blockEntities`(읽기 전용 보기), `ChunkAccess#getInhabitedTime`, `ChunkSerializer#write`(로드된 청크를 서버가 디스크에 쓰는 꼴의 NBT,
  디스크 저장소가 없는 월드는 기본 바이옴 0). `ChunkInternals#inhabitedTimeNow`·`loadedChunkNbtNow` 가 새로 생겼다.
- AxGraves: `ChunkHolder.playerProvider` 필드·`ChunkHolder$PlayerProvider#getPlayers` 추상 선언, `ChunkPos.longKey`, `MinecraftServer#submit`·`executeBlocking`(10초 상한, 전역 스레드에 맡김).
- LagFixer: `ServerChunkCache#setViewDistance`·`setSendViewDistance`·`setSimulationDistance`(월드 API 로 연결).
- Geyser: `CraftBlock#getNMS`·`getNMSFluid`.
- 시험: `NmsChunkInternalsPathsTest` — 위 길을 Mojang 이름으로 그대로 따라 한다(AxGraves 식 비동기 스레드 섹션·하이트맵 직접 쓰기와 틱 뒤 주인 스레드 확인 포함).

## 함정·결정
- **Chunksmith 는 고칠 것이 없다.** 쓰기 대기열 측정이 `chunkMap` → `worker` 필드를 리플렉션으로 읽는데, Paper 1.21.1 `ChunkStorage` 에는 `worker` 필드가 없다(Moonrise 가 IOWorker 를 대체,
  `javap` 로 확인). 실제 Paper 에서도 NoSuchFieldException 이고 플러그인은 그 측정을 끈다. Furnace 도 같다 — 시험으로 고정.
- **GSit 의 `PersistentEntitySectionManager` 갈래는 Paper 판정(`isPaperServer`)이면 건너뛴다.** Furnace 가 Paper 로 보이는 한 쓰이지 않는다. 그 클래스는 만들지 않았다.
- **Terra**(청크 생성기를 `WorldGenContext` 로 갈아 끼움)는 도미니코 결정 전이라 건드리지 않았다.
- 서명표(`~/.cache/furnace-vanilla-extract`)는 `tools/compat/sig-tables.sh` 가 Paper 저장소에 못 닿을 때, Paperclip 에 든 패치(`META-INF/versions/.../server-*.jar.patch`)를
  Mojang `server.jar` 안 번들 jar 에 적용해 만든 Paper jar(해시 020b6831…)로 `-PsigJar` 를 줘서 만들 수 있다(공유 폴더 `scripts/paperclip-bspatch.py`).
- 점검 도구(`nmsShimAudit -PspigotDir`)는 jar 안의 모든 판 어댑터를 센다 — 1.21.1 몫만 보려면 다른 판 패키지(`v1_17`~`v1_20`, `v1_21_R2` 이후, `v26`)를 뺀 사본 jar 를 먹인다.

## 남은 것 (이 묶음 밖 — 청크가 아님)
점검(1.21.1 어댑터만, Spigot 이름 대응표 적용)에서 아직 없는 것: AxGraves 의 아이템·물약·속성·인벤토리 메뉴 계열(`CraftAttribute`·`CraftPotionType`·`DataComponentPredicate` 등 약 60개),
LagFixer 의 몹 AI·길찾기(`PathNavigation#moveTo` 서명, `Animal#canMate` 등 약 30개), GSit 의 패킷 생성자·`ServerPlayer` 멤버 약 15개, Dynmap 의 `Biome#getWaterColor`·`BlockEntity#saveCustomOnly`·`CraftPlayer#getProfile`,
WorldEdit 의 `Entity#getPosition`. 각각 해당 영역(아이템·엔티티·네트워크) 스레드가 이어 받는다.
