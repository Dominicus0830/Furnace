# NMS 로 바이옴을 등록하고 청크 생성기를 갈아 끼우는 플러그인 다리 설계 (Terra, 2026-12-16)

대상: 월드 생성 플러그인 Terra 6.5.1-BETA(Modrinth 1.21.1 Paper/Bukkit 판, `Terra-bukkit-6.5.1-BETA+0a952cff4-shaded.jar`)와
**같은 길을 쓰는 모든 생성기 플러그인**. 특정 플러그인 맞춤은 하지 않는다 — 아래 2장의 NMS 길(레지스트리 얼림 풀기·`ChunkMap.worldGenContext` 바꾸기·
`ChunkGenerator`/`BiomeSource` 하위 클래스)을 일반 다리로 만든다.

근거: Terra jar 바이트코드(`javap`)와 같은 날짜의 Terra 원문(`PolyhedralDev/Terra` 053ec39b7, 2024-10-13 — jar 의 클래스 목록과 같다),
Paper 1.21.1-133 서버 jar(paperclip 패치 결과)를 읽기 전용으로 디컴파일해 대조했다. 코드는 옮기지 않았다.

## 1. Terra 가 쓰는 길 (바이트코드로 확인)

Terra 는 길 두 개를 **함께** 쓴다.

| 길 | 무엇 | Furnace 지원 |
|---|---|---|
| Bukkit API | `JavaPlugin#getDefaultWorldGenerator` → `BukkitChunkGeneratorWrapper extends org.bukkit.generator.ChunkGenerator`. `generateNoise`(Terra 지형), `getDefaultBiomeProvider`(Terra 바이옴의 바닐라 짝), `getDefaultPopulators`(Terra 생성 단계: 광석·나무·구조물), `shouldGenerateCaves=false`, 나머지 `shouldGenerate*=true` | 있음(T-210·T-217·T-219) |
| NMS | ① `load: STARTUP` 켜기 때 `AwfulBukkitHacks.registerBiomes`: 바이옴 레지스트리의 `MappedRegistry.frozen` 을 리플렉션으로 false → 팩 바이옴마다 `Biome.BiomeBuilder` 로 바닐라 짝을 베낀 바이옴을 `terra:<팩>/<ns>/<id>` 키로 `register` → `Holder.Reference.bindValue`(리플렉션) → 다시 얼림 → 바닐라 짝의 태그를 모두 Terra 바이옴에도 붙여 `resetTags`+`bindTags`. ② `WorldInitEvent` 에서 생성기가 자기 래퍼인 월드면 `ChunkMap.worldGenContext` 를 리플렉션으로 새 `WorldGenContext(level, NMSChunkGeneratorDelegate, structureManager, lightEngine, mailbox)` 로 바꾼다 | **없음** — 이 문서 |

리플렉션은 `reflection-remapper`(`forReobfMappingsInPaperJar`)로 한다. 서버에 `net.minecraft.server.level.ServerPlayer` 가 있으면(= Mojang 이름 서버)
아무 변환 없이 Mojang 이름을 그대로 쓴다 — Furnace 는 shim 이 있으므로 그 갈래다. Terra jar 자체는 Spigot 이름(`WorldServer`, `IRegistry`, 난독 멤버 `l()`)이라
Spigot→Mojang 대응표(H7d)가 있어야 올라간다.

### 1.1 갈아 끼운 생성기 `NMSChunkGeneratorDelegate extends ChunkGenerator`

`vanilla` = 바꾸기 전 `serverLevel.getChunkSource().getGenerator()` — Paper 에서는 `CustomChunkGenerator`(Bukkit 래퍼를 감싼 것).
바이옴 원천은 `NMSBiomeProvider extends BiomeSource`(`getNoiseBiome(qx,qy,qz)` = Terra 바이옴의 `terra:` 손잡이, 가능한 바이옴 = 팩 바이옴 전부).

| 바닐라 단계(`ChunkStatusTasks`) | 갈아 끼운 생성기가 하는 일 |
|---|---|
| 구조물 시작점 `createStructures` | 덮어쓰지 않음 → 바닐라 몸통(이 생성기의 바이옴 원천·`getBaseHeight`·`getBaseColumn` 으로). **구조물 상태(`ChunkMap.chunkGeneratorState` — 가능한 구조물 세트·고리 위치)는 바꾸기 전 생성기로 이미 만들어져 그대로다** |
| 구조물 참조 `createReferences` | 바닐라 몸통 |
| 바이옴 `createBiomes` | 바닐라 몸통 → `chunk.fillBiomesFromNoise(this.biomeSource, …)` → 청크 바이옴이 `terra:` 바이옴 |
| 노이즈 `fillFromNoise` | `vanilla.fillFromNoise`(Bukkit `generateNoise` = Terra 지형) 뒤, 팩 설정 `minecraft.beard.enable`(기본 true)이면 `Beardifier.forStructuresInChunk(structureManager, pos).compute(SinglePointContext)` 로 구조물 둘레를 Terra 팔레트 블록으로 채우거나(0.5 초과) 공기로(-0.5 미만) 바꾼다 |
| 표면 `buildSurface` | 아무것도 안 함(Bukkit 표면 훅도 안 돈다) |
| 카버 `applyCarvers` | 아무것도 안 함 |
| 장식 `applyBiomeDecoration` | `vanilla.applyBiomeDecoration` → Paper `addVanillaDecorations` + 월드 `BlockPopulator`(Terra 단계) |
| 처음 동물 `spawnOriginalMobs` | `vanilla.spawnOriginalMobs` |
| `getBaseHeight`·`getBaseColumn` | Terra 지형에서 직접(구조물이 Terra 땅 높이에 놓인다) |
| `getSeaLevel`·`getMinY`·`getGenDepth` | `vanilla` 값 |

### 1.2 Paper 결과의 함정 (디컴파일로 확인)

- **바닐라 지형지물이 하나도 안 놓인다.** `ChunkGenerator#addVanillaDecorations` 는 청크 둘레 바이옴을 모은 뒤 `set.retainAll(this.biomeSource.possibleBiomes())`
  를 한다. 여기 `this` 는 `vanilla`(`CustomChunkGenerator`)이고 그 바이옴 원천은 Bukkit 공급자(`CustomWorldChunkManager` — 바닐라 바이옴 목록)다.
  청크 바이옴은 `terra:` 바이옴이라 전부 빠진다 → 구조물 조각만 놓이고 지형지물은 Terra 단계(BlockPopulator)가 다 한다.
- 구조물 세트 판정·고리(요새) 위치는 바꾸기 전 생성기(바닐라 바이옴 공급자), 구조물 바이옴 검사·높이는 바꾼 생성기(`terra:` 바이옴 + 바닐라 짝에서 베낀 태그).
- `BiomeBuilder` 기본값: `hasPrecipitation=true`, `temperatureModifier=NONE`. Terra 는 온도·강수량·스폰·생성 설정·효과(색은 팩 값 우선)만 넘긴다
  — 예: 얼어붙은 바다 짝도 `NONE`, 사막 짝도 비가 온다. 이 바이옴 값이 런타임 날씨(눈·얼음)·몹 스폰·클라이언트 색을 정한다.
- `register` 는 끝에 붙는다(번호 = 지금 크기). `bindTags` 는 넘긴 표로 모든 태그를 다시 묶는다(빠진 태그는 경고만).
- `ServerChunkCache#getGenerator()` 는 `chunkMap.worldGenContext.generator()` — 바꾼 뒤에는 플러그인 생성기가 나온다(스폰 찾기·`/locate` 등).
- Paper 기준 월드(시드 20261216, 청크 -8..7)의 바이옴 팔레트: `terra:overworld/overworld/rocky_bumpy_mountains` 등 — 위 동작과 맞다.

## 2. 일반 다리 — 같은 길을 쓰는 다른 플러그인도

다리는 Terra 이름을 하나도 모른다. 아래 바닐라 계약만 따른다.

1. **바이옴 레지스트리 얼림 풀기 + `register`** — 어떤 플러그인이든 바이옴 레지스트리(`Registries.BIOME`)에 쓰기를 열고 값을 넣으면 서버 바이옴이 된다.
2. **태그 다시 묶기**(`resetTags`·`bindTags`·`getTags`) — 서버 바이옴 태그가 바뀐다(구조물 바이옴 검사·명령·클라이언트 태그).
3. **`ChunkMap.worldGenContext` 바꾸기** — 1.21.1 에서 생성기를 바꾸는 유일한 자리(1.20 의 `ChunkMap.generator` 필드는 1.21.1 에 없다).
   그 월드의 청크 생성은 그 뒤로 새 생성기의 메서드를 단계마다 부른다.
4. **`ChunkGenerator`·`BiomeSource` 하위 클래스** — 플러그인이 덮어쓴 메서드는 플러그인 코드가, 덮어쓰지 않은 메서드는 바닐라 몸통이 돈다.
   바닐라 몸통은 Furnace 자체 생성 단계로 이어진다(같은 결과). `vanilla`(바꾸기 전 생성기)의 메서드는 Furnace 자체 단계를 그대로 돈다.

## 3. Furnace 설계

### 3.1 늦은 바이옴 등록 (서버, `load: STARTUP` 켜기 ~ 첫 접속 전)

지금 Furnace 는 바이옴 목록(`RegistrySet`)을 부트스트랩(`GAME_REGISTRIES` 훅, W2)에서 정하고 그 뒤로는 새 키를 받지 않는다. Paper 는 레지스트리가 살아 있는
자바 객체라 얼림만 풀면 된다. Furnace 는 다음을 더한다.

- **창(window)**: 부트스트랩이 끝난 뒤부터 첫 플레이어가 구성 단계에 들어오기 전까지 열려 있다. 닫힌 뒤 등록은 바닐라처럼
  `IllegalStateException("Registry is already frozen …")`(Paper 는 받지만 접속한 클라이언트는 그 바이옴을 몰라 어차피 깨진다 — 가정, 운영 영향 없음).
- **번호**: 지금 목록 끝에 붙인다(Paper 와 같은 번호). 기존 번호는 그대로라 이미 만든 청크·월드젠 표가 안전하다.
- **어디에 붙나**: `RegistrySet` 에 "늦은 꼬리"(뒤에 붙는 항목 목록, 파생 세트가 함께 본다)를 둔다 — 월드젠 세트와 데이터 팩(네트워크) 세트가 같은 꼬리를 본다.
  `entries`·`indexOf`·`data` 가 꼬리까지 본다. 꼬리가 바뀌면 판(version)이 올라 캐시가 다시 읽는다.
- **바이옴 정의**: W2 `BiomeDefinition` 과 같은 길(`GameRegistryStore` → `BiomeWeather.CUSTOM`·`BiomeSpawns.CUSTOM`·네트워크 NBT)을 탄다. 소유자는 그 플러그인.
- **숫자 폭**: 클라이언트는 바이옴 직접 팔레트 비트 수를 자기 레지스트리 크기로 계산한다. 청크를 보낼 때의 비트 수(`World#biomeDirectBits`)를
  지금 목록 크기에서 계산하고, 메모리 안 직접 저장(`PaletteStorage`)은 넣는 값이 안 들어가면 비트를 늘린다(바이옴만).
- **이름 표**: 청크 저장(`AnvilChunkCodec`)·`NoiseWorldSource` 의 바이옴 이름 표·명령은 꼬리까지 본다.

### 3.2 늦은 태그 바꾸기

- `bindTags(표)` 는 바이옴 태그 전부의 새 구성원을 준다. 서버는 이전과의 차이(태그마다 더해진·빠진 바이옴 이름)를 구해 적용한다.
- 적용 자리: 데이터 팩 태그(`TagRegistries` — 명령·술어), 구조물 정의의 바이옴 집합(`StructureRegistry.Def.biomes` — 태그로 풀린 것은 태그 이름을 기억해 다시 푼다),
  클라이언트 태그(다음 접속부터).
- 창은 3.1 과 같다.

### 3.3 생성기 교체 (서버 SPI, `furnace-api` 내부 다리 `GeneratorInternals`)

`NoiseWorldSource` 에 "교체 생성기"(`GeneratorOverride`)를 걸 수 있게 한다. 걸리면 단계마다 교체 생성기를 부르고, 교체 생성기는 받은 단계 청크의
`vanilla…()` 로 Furnace 자체 단계를 부를 수 있다.

| 단계 | 서버가 하는 일 |
|---|---|
| 바이옴 | `override.createBiomes(stage)` — 바닐라 몸통이면 `stage` 의 quart 칸마다 `override.noiseBiome` |
| 노이즈 | `override.fillFromNoise(stage)` — `stage.vanillaNoise()` = 지금의 노이즈 단계(바닐라 노이즈 켬/끔·Bukkit 노이즈 훅 포함, 바이옴은 건드리지 않음) |
| 표면 | `override.buildSurface(stage)` — `stage.vanillaSurface()` = 표면 규칙 + Bukkit 표면 훅 |
| 카버 | `override.applyCarvers(stage)` — `stage.vanillaCarvers()` |
| 장식 | `override.applyBiomeDecoration(region)` — `region.vanillaDecorate(가능한 바이옴)` = 구조물 조각 + 지형지물(둘레 바이옴 ∩ 가능한 바이옴) + 훅·BlockPopulator |
| 처음 동물 | `override.spawnOriginalMobs(region)` — `region.vanillaSpawnMobs()` |
| 구조물 | 구조물 엔진이 지형을 두 갈래로 본다: **상태**(가능한 세트·고리 위치)는 원래 생성기, **생성 판정**(바이옴 검사·높이·바닥 열)은 교체 생성기(`noiseBiome`·`baseHeight`·`baseColumn`) |
| 기타 | `biomeAt`·`noiseBiome`(Level#getUncachedNoiseBiome)·스폰 찾기·`/locate biome` 은 교체 생성기, 해수면·최저 높이·깊이는 교체 생성기 값 |

- `stage` 청크는 생성 스레드 하나에서만 쓴다(바닐라 ProtoChunk 처럼). 교체 생성기 메서드는 여러 생성 스레드가 동시에 부른다(Paper 와 같음).
- `beard(x,y,z)` 는 `Beardifier.forStructuresInChunk` 와 같은 값(`NoiseWorldSource.beardifierFor` — 이미 있는 바닐라 이식)을 교체 생성기의 구조물로.
- 걸기·떼기: 청크를 하나라도 만든 월드에 걸면 경고 한 줄(Paper 도 막지 않는다). 걸면 지형·높이·구조물 캐시를 비운다(훅 교체와 같은 규칙).

### 3.4 호환 계층 (furnace-compat-paper)

| Paper 멤버 | shim |
|---|---|
| `MappedRegistry.frozen`(필드, 리플렉션 쓰기)·`register`·`Holder.Reference.bindValue`·`getTags`·`resetTags`·`bindTags`·`getHolder`·`getResourceKey`·`get(ResourceLocation)` | 바이옴 레지스트리 shim: `frozen` 은 진짜 필드(리플렉션으로 써도 다음 `register` 가 그 값을 본다). 등록 값이 shim 이 만든 바이옴(`BiomeBuilder#build`)이면 그 값으로 `BiomeDefinition` 을 만들어 3.1 로 넘긴다 |
| `Biome.BiomeBuilder`·`BiomeSpecialEffects.Builder`·`Biome` 접근자(`climateSettings` 필드, `getBaseTemperature`, `getMobSettings`, `getGenerationSettings`, `getSpecialEffects`, 소리·입자·음악) | 값 객체. 생성 설정은 어느 바닐라 바이옴 것인지만 기억한다(가정 — 교체 생성기 월드는 1.2 처럼 지형지물이 빠지므로 결과에 안 닿는다) |
| `ChunkMap.worldGenContext`(필드)·`WorldGenContext`(record) | 월드마다 `ChunkMap` 하나. 필드에 진짜 값이 있고, `WorldInitEvent`·`WorldLoadEvent` 를 다 돌린 뒤와 플러그인 켜기 끝에 필드를 보아 생성기가 바뀌었으면 3.3 으로 건다 |
| `ServerChunkCache#getGenerator` | `chunkMap.worldGenContext.generator()` |
| `ChunkGenerator(BiomeSource)` 생성자·바닐라 몸통 메서드 | 덮어쓰지 않은 메서드 = 3.3 의 바닐라 갈래. 원래 생성기(shim `NoiseBasedChunkGenerator` 등)의 메서드는 받은 청크의 단계 청크로 Furnace 자체 단계 |
| `BiomeSource()` 생성자·`possibleBiomes`·`getNoiseBiome` | 하위 클래스 그대로 부른다 |
| 단계 인자 `ChunkAccess`(ProtoChunk)·`StructureManager`(`level` 필드)·`RandomState`·`Blender`·`WorldGenRegion`·`WorldGenLevel`·`LevelHeightAccessor`·`NoiseColumn`·`Heightmap.Types#isOpaque`·`Beardifier`·`DensityFunction.SinglePointContext` | 단계 청크·서버 월드를 감싼 shim |

## 4. 시험

- **단위·통합(저장소)**: Terra 를 넣지 않는다. 같은 길(얼림 풀기→등록→태그→`worldGenContext` 바꾸기→하위 클래스)을 Mojang 이름으로 따라 하는 작은 시험 플러그인으로
  늦은 등록 창·번호·태그·단계 순서·바닐라 갈래·구조물 두 갈래를 본다.
- **Paper 대조(실제 Terra)**: `tools/compat/terra-parity/` — Paper 1.21.1-133 + Terra 와 Furnace + Terra 를 같은 시드(20261216)로 띄워 청크 -8..7 을
  강제 로드하고, 가장자리 2칸을 뺀 안쪽 청크의 블록·바이옴을 비교한다. jar 는 실행 때 받는다(커밋 안 함).

## 5. 나누기

1. 서버: 늦은 바이옴·태그 등록 창(3.1·3.2) — 바이옴 폭·이름 표 포함.
2. 호환: 레지스트리 쓰기 shim(3.4 첫 두 줄).
3. 서버: 생성기 교체 SPI(3.3).
4. 호환: `worldGenContext`·`ChunkGenerator`·`BiomeSource` 다리(3.4 나머지).
5. Terra 대조 도구·결과 기록.

곁가지: 새 서버(라이브러리 캐시 없음)에서 Bukkit 형식 어댑터를 만들 때 JVM 검증이 `org.bukkit.Server`(Adventure `ForwardingAudience` 를 잇는다)를 올려
어댑터가 실패하던 순서 문제 — 어댑터를 만들기 전에 호환 계층 핵심 라이브러리를 붙이도록 고쳤다(`PluginBootstrapper#sharedLoaderForAdapter`).

## 6. 가정·남은 것

- 창이 닫힌 뒤(첫 접속 뒤) 바이옴 등록은 거절한다(Paper 는 받는다) — 가정. 실제 플러그인은 켜기 때 등록한다.
- 플러그인이 `createStructures`·`createReferences` 를 덮어쓰면 아직 지원하지 않는다(한 번 경고, 바닐라 몸통). 표본에서 이 둘을 덮어쓰는 플러그인은 아직 못 봤다.
- 플러그인 바이옴의 생성 설정(지형지물·카버)은 바닐라 바이옴 것을 그대로 가리킬 때만 안다. 교체 생성기 없이 플러그인 바이옴을 보통 노이즈 월드에 쓰는 경우는 남은 것.
