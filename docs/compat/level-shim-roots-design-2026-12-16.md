# 레벨 shim 남은 뿌리 설계 — 길 종류 캐시·Paper 표지 필드·RandomState·moonrise (2026-12-16)

> 기준: 기준 브랜치 `0542d1a48`(PR 903 뒤). 클라우드 재현 T-263 46,572/55,105(던짐 8,533), 안정 36,976/45,503.
> 뿌리 목록은 공유 폴더 `furnace/research-2026-12-16/roots-greedy.tsv`(Mojang 이름 — 커밋 금지), 기능 묶음은 `docs/compat/shim-server-feature-list-2026-12-16.md` 의 L1·W1·P1.
> Paper 동작은 Paper 1.21.1-133 jar(paperclip 패치로 만든 것, 해시 020b6831…) 바이트코드로 확인했다.

## 0. 원칙 (이 문서의 모든 갈래)
- **칸만 두지 않는다.** Paper 가 필드를 "표지"로 쓰면(어떤 동작이 그 칸을 보고 갈린다) 그 칸을 보는 서버 쪽 동작까지 같이 건다. 동작을 못 걸면 칸도 두지 않는다(거짓 parity 금지).
- **서버가 정답이다.** shim 의 값은 서버 상태를 비추거나 서버 기능을 부른다. shim 이 따로 계산하는 것은 순수 값(난수 공장·노이즈 매개변수처럼 입력이 같으면 결과가 같은 것)뿐이다.
- **월드 하나에 묶인 Paper 표지 칸은 전역 스레드(Paper 주 스레드 자리)에서만 적용한다.** 기존 `captureBlockStates`·`captureTreeGeneration` 규칙(`NmsFeatures.captureAppliesHere`, 검토 #494)과 같다.
  Paper 는 월드 하나를 스레드 하나가 돌려 이 칸이 다른 쓰기와 섞일 일이 없지만, Furnace 는 region 스레드 여럿이 같은 월드를 돌린다.

## 1. 길 종류 캐시·습격 (L1 — `ServerLevel.pathTypesByPosCache`·`raids`)

### 1.1 길 종류 캐시 (뿌리 15위, 몫 24)
- Paper: `ServerLevel.pathTypesByPosCache = new PathTypeCache()`(4,096칸 해시 배열). `getPathTypeCache()` 가 돌려주고 `PathfindingContext.<init>` 가 받는다.
  `sendBlockUpdated` 첫머리에서 **조건 없이** `invalidate(pos)` 한다(모양 비교·길 다시 찾기 설정보다 앞).
- 서버: 길찾기(`server/entity/ai/navigation/WalkNodeEvaluator`)는 칸별 캐시 대신 **상태별 메모**(`pathTypeOfState`)를 쓴다. 길 종류가 블록 상태 하나로만 정해지기 때문이다
  (`getPathTypeFromState` 는 그 칸의 블록·유체 상태만 본다 — 태그·유체·LAND 통행 여부 모두 상태의 성질). 즉 서버의 답은 "늘 최신으로 무효화된 캐시"와 같다.
- 설계: shim `ServerLevel` 에 Paper 와 같은 이름·형식의 `pathTypesByPosCache` 를 두고, 값은 **`PathTypeCache` 의 Furnace 하위 클래스**(`NmsPathTypeCache`)다.
  `getOrCompute(level, pos)` 는 늘 `WalkNodeEvaluator.getPathTypeFromState(level, pos)`(Paper 몸통)로 계산하고, `invalidate` 는 할 일이 없다.
  - 이것으로 서버가 블록을 바꿀 때마다 무효화를 따로 이을 필요가 없다 — 무효화가 "늘 된" 상태가 기본이다.
  - region 스레드 여럿이 같은 월드의 길을 찾아도 안전하다. Paper 캐시(`positions[]`·`pathTypes[]` 두 배열을 따로 쓰는 것)를 여러 스레드가 나누면 다른 칸의 종류를 읽을 수 있다.
  - **의도한 차이(가정 아님, 바이트코드 확인):** Paper 캐시는 `sendBlockUpdated` 를 지나지 않은 변경(플래그 2 없는 `setBlock`, 청크 다시 불러오기)에서 낡은 값을 줄 수 있다.
    Furnace 서버 길찾기는 그런 낡은 값을 주지 않으므로 shim 도 서버를 따른다(서버와 shim 이 같은 칸에 다른 길 종류를 보는 일이 없다).
- 시험: shim 으로 `PathfindingContext` 를 만들어 칸을 바꾸기 전·후에 `getPathTypeFromState` 결과가 서버 `WalkNodeEvaluator.getPathTypeFromState` 와 같은지.

### 1.2 습격 (뿌리 131위, 몫 7)
- Paper: `ServerLevel.raids`(`Raids` — 저장 데이터, `Map<Integer, Raid>`)를 `getRaids()`·`getRaidAt(pos)`·`tick` 이 읽는다. 바깥에서 부르는 곳 22개(습격 명령·나쁜 징조 효과·주민 행동·Raider·CraftWorld).
- 서버: `server/world/raid/Raids`·`Raid`·`RaidStore` 가 있다(M4 바이트코드 대조 완료). 호환 계층에는 `CraftRaid`·`RaidRef` 가 서버 습격을 비춘다.
- 설계: `Raids`·`Raid` 를 서버 습격을 비추는 **손 shim**(보기)으로 만든다. `Raids#get(id)`·`getNearbyRaid(pos, r)`·`getOrCreateRaid`·`createOrExtendRaid` 는 서버를 부르고,
  `Raid` 의 읽기(중심·단계·영웅·습격자)는 `RaidRef` 가 쓰는 서버 읽기 길을 같이 쓴다. `Raids#tick` 은 서버가 돌리므로 shim 쪽은 빈 몸통이 아니라 **부르면 거절**(이중 틱 방지 — 서버 틱이 정답).
  `ServerLevel.raids` 는 그 보기 하나(월드마다 같은 객체).
- 구현(3차): `Raid`·`Raids` 손 조각(`src/shims`, 명세 `level-chunk.spec` 끝). `Raid` 는 `RaidRef` 로 그 습격을 든 region 스레드에서 읽고(번호·중심·상태·징조·파도·습격자·대장),
  쓰기는 징조(0..5, 밖은 거절)·멈춤·영웅 더하기만(`RaidAccess.stop`·`totalHealth`·`leader`·`addHero` 를 API 에 더함). 필드는 Paper 이름 `level`·`numGroups` 만 두어
  그 필드와 이 클래스 메서드만 쓰는 Paper 몸통(isOver·getEnchantOdds·hasBonusWave …)이 합쳐진다. `Raids` 는 `getNearbyRaid`(서버 `ChunkInternals.raidNearNow`, 그 칸의 소유 스레드)와
  이미 비춘 번호의 `get` 만 — 번호만으로는 습격을 든 region 을 몰라 처음 보는 번호는 거절. 틱·파도 소환·습격자 넣고 빼기·저장·Paper 생성자는 H7 덫(서버 틱이 정답).
  `ServerLevel.raids` 는 레벨마다 그 보기 하나 → Paper getRaids·getRaidAt·isRaided 몸통이 그대로 돈다.
- 시험 `RaidShellTest`(전체 껍데기): 같은 객체, 서버 값과 같은 읽기, 징조 쓰기·멈춤이 서버에 닿음, Paper 몸통(getEnchantOdds) 값, 거절 둘, 소유 스레드 밖 읽기는 ThreadOwnershipException.
- 결과: 던지는 메서드 8,282 → 8,234(−48). 남은 습격 뿌리는 `Raider.raid`(24 — 엔티티 감싸개 필드, 연결 줄 필요)·`Raid.groupToLeaderMap`·`groupRaiderMap`·`raidEvent`(Paper 몸통이 직접 고치는 내부 표).

## 2. Paper 표지 필드 (`Level.captureDrops`·`preventPoiUpdated`·`pvpMode`)

Paper 바이트코드에서 각 칸을 읽고 쓰는 곳 전부(`FieldUse` 훑기):

| 칸 | 읽는 곳 | 쓰는 곳 |
|---|---|---|
| `captureDrops`(List<ItemEntity>) | `ServerLevel#addEntity`, `Block#popResource`, `ServerPlayerGameMode#destroyBlock` | `ServerPlayerGameMode#destroyBlock` |
| `preventPoiUpdated`(boolean) | `Level#notifyAndUpdatePhysics` | `Level#<init>`, `ItemStack#useOn` |
| `pvpMode`(boolean) | `ServerPlayer#isPvpAllowed`, `ThrownPotion#applySplash`, `CraftWorld#getPVP` | `ServerLevel#<init>`, `CraftWorld#setPVP` |

### 2.1 `pvpMode` — 서버 월드 값으로 리다이렉트
- 서버에 같은 뜻의 값이 있다(`World.isPvp`/`setPvp`, `WorldToggles` — 주석에 "Paper Level.pvpMode"). 칸을 따로 두지 않고 **필드 리다이렉트**(`=>`)로 서버 값을 읽고 쓴다:
  `pvpMode:Z => NmsLevelFields.pvpMode read=any write`. 플러그인이 `level.pvpMode = false` 로 쓰면 서버 pvp 가 꺼지고, 복사된 몸통(`isPvpAllowed`·`applySplash`)도 서버 값을 읽는다.

### 2.2 `captureDrops` — 아이템 엔티티를 세상에 넣지 않고 목록에 싣기
- Paper `ServerLevel#addEntity`: 지운 엔티티·빈 아이템 엔티티를 거른 **뒤**, `captureDrops != null` 이고 엔티티가 `ItemEntity` 면 목록에 넣고 참(세상에 넣지 않음, 스폰 이벤트 없음).
  `Block#popResource` 도 같은 칸을 보고 `addFreshEntity` 대신 목록에 넣는다(복사된 몸통이 칸을 보면 그대로 된다).
- 설계: shim `Level` 에 평범한 칸 `public List<ItemEntity> captureDrops`(Paper 와 같은 이름·형식). 그 칸을 보는 동작 셋을 건다:
  1. shim `ServerLevel#addFreshEntity(entity, reason)`(모든 NMS 엔티티 넣기의 입구): Paper 순서대로 지운 것·빈 아이템이면 거짓, 그다음 칸이 차 있고 전역 스레드면 목록에 넣고 참.
  2. `Block#popResource` 는 복사 몸통이 칸을 직접 본다(칸이 생기면 몸통 복사기가 살린다).
  3. **서버에 맡기는 부수기**(`Level#destroyBlock(…, drop=true, …)` → 서버 `destroyBlockNow`): 서버가 떨굼을 세상에 넣으므로 칸을 못 본다. 칸이 차 있고 전역 스레드면
     **거절**한다(`UnsupportedNmsCall`, 블록도 그대로) — 말없이 세상에 떨구지 않는다. 떨굼을 목록에 싣는 길은 서버 부수기에 **떨굼 받는 쪽**을 넘겨
     서버가 바닐라 `popResource` 순서대로(위치·속도 난수 소비 그대로) 만든 아이템 엔티티를 세상에 넣지 않고 돌려받아, 월드 밖 NMS `ItemEntity`(그 위치·속도·주울 지연·아이템)로 싣는 것이다.
     **막힌 곳:** 월드 밖 `ItemEntity` 가 아직 아이템을 못 가진다(`ItemEntity(Level, x, y, z, stack)` 생성자·`setItem` 이 껍데기에서 던짐 — 엔티티 갈래 E2 의 ItemEntity 뿌리).
     그것이 풀리면 이 거절을 위 길로 바꾼다(1차 PR 은 거절까지).
- 범위 밖(지금): 서버가 스스로 부수는 길(플레이어 부수기·폭발)은 Paper 가 칸을 자기 안에서 켜고 끄는 곳이라 플러그인이 볼 수 없다 — 해당 없음.

### 2.3 `preventPoiUpdated` — 관심 지점 갱신 끄기
- Paper `Level#notifyAndUpdatePhysics`(`setBlock` 의 뒷부분): 맨 끝 `if (!preventPoiUpdated) onBlockStateChange(pos, old, new)`. `ItemStack#useOn` 이 블록 놓기 기록 동안 켠다.
- 서버: `ChunkLevel.setBlock` 끝에서 `poiManager.onBlockStateChange` 를 부른다.
- 설계: shim `Level` 에 평범한 칸 `public boolean preventPoiUpdated`. shim `Level#setBlock`(서버 `setBlockNow`) 이 칸이 켜져 있고 전역 스레드면 서버에 **POI 갱신 없이** 쓰기를 청한다
  (`ChunkInternals.setBlockNow(…, updatePoi=false)` → `ChunkLevel.setBlock` 의 마지막 POI 호출만 건너뜀). 다른 차례(모양 갱신·이웃 갱신·방송)는 그대로다.

## 3. RandomState (W1 — 뿌리 10·49·61·105·539·894위, 몫 합 약 69, 연구 어림 약 120)

### 3.1 Paper 모양
- 필드 9개: `random`(PositionalRandomFactory), `noises`(HolderGetter<NoiseParameters>), `router`(NoiseRouter), `sampler`(Climate.Sampler), `surfaceSystem`, `aquiferRandom`, `oreRandom`,
  `noiseIntances`(Map, 늦게 채움), `positionalRandoms`(Map, 늦게 채움). 생성자는 설정·노이즈 레지스트리·시드로 이 모두를 만들고 라우터의 밀도 함수를 방문자로 감싸 노이즈를 끼운다.
- 바깥 호출: `sampler()` 15곳, `router()`·`getOrCreateRandomFactory` 각 3, `surfaceSystem()`·`getOrCreateNoise`·`create(settings, noises, seed)` 각 2.

### 3.2 설계 — "Paper 몸통 통째, 설정만 서버에서" (2차 PR 에서 처음 안을 바꿈)
- 처음 안(라우터·표본기를 서버 라우터 어댑터로)은 접었다. 껍데기 보고서를 보니 Paper 쪽 사슬이 **이미 다 산다**: `NoiseData`·`NoiseRouterData`·`NoiseGeneratorSettings` 의
  부트스트랩, `NormalNoise`·`PerlinNoise`·`Climate$Sampler`·`SurfaceSystem` 생성 조각, 밀도 함수 272멤버. 막힌 것은 `RandomState` 손 shim 에 Paper 칸이 없어서뿐이었다.
- 그래서: 손 shim `RandomState` 에 Paper 칸 9개를 같은 이름·서술자로 둔다 → 전체 껍데기가 Paper 생성자·`create`·읽기 메서드·`NoiseWiringHelper` 몸통을 옮겨 온다.
  `NmsRandomStates.create(월드)` 가 바닐라 `ChunkMap` 생성자와 같은 길로 만든다: 노이즈 생성기면 그 노이즈 설정, 아니면(평지·디버그) `NoiseGeneratorSettings.dummy()`,
  노이즈 조회기, 월드 시드 → Paper `RandomState.create`(손 컴파일 틀에 없어 이름으로 찾음). 만든 뒤 월드 손잡이를 묶는다(구조물 생성 확인용).
- 설정 값: `NmsNoiseData` 가 Paper 부트스트랩 코드를 노이즈 → 밀도 함수 → 노이즈 설정 차례로 작은 부트스트랩 맥락에서 돌려 만든다(JVM 마다 한 번). 바닐라가 내장 데이터 팩을
  만드는 코드이고 서버가 읽는 추출 JSON 도 이 코드가 낸 것이라 값이 같다. 데이터 팩 덮어쓰기는 서버도 읽지 않는다(서버가 읽게 되면 여기도 같이).
- 월드의 노이즈 설정 id 는 새 다리 `ScratchWorlds#noiseSettings(월드)`(노이즈 생성기만, 평지·디버그는 null). 플러그인 생성기 월드는 그 월드의 노이즈 생성기 설정(Paper
  `CustomChunkGenerator` 의 delegate 와 같다).
- 껍데기가 없는 일반 시험·축소 빌드에는 Paper `create` 가 없다 → 지금처럼 월드 손잡이만(칸 null). 부트스트랩 몸통이 껍데기에서 던지면(껍데기 판이 낡음) 같은 손잡이로 물러난다(DEBUG 로그).
- 시험(full-shells 태그, `RandomStateShellTest`): 살아 있는 오버월드의 `randomState()` 가 Paper 로 만든 상태이고 월드에 묶였는지, 라우터 15칸·기후 6값·광석/대수층 난수가 서버
  생성기와 칸 160개에서 같은지 — 네더·엔드(legacy 난수)는 서버 생성기를 따로 만들어 견주고, dummy 는 기후가 0 인지.

## 4. moonrise 어댑터 (P1 — `CollisionUtil`·`EntityLookup`)

### 4.1 EntityLookup 엔티티 찾기 (뿌리 36·37·59위, 몫 74)
- Paper `Level#getEntities(except, box, pred)`·`getEntitiesOfClass`·`getEntities(EntityTypeTest, …)` 몸통이 `moonrise$getEntityLookup().getEntities(…)` 를 부른다. PR 907 의 손 `EntityLookup` 에는 이 넷이 없다.
- 설계: 손 `EntityLookup` 에 Paper 서명 그대로 `getEntities(Entity, AABB, List, Predicate)`, `getEntities(EntityType, AABB, List, Predicate)`, `getEntities(Class, Entity, AABB, List, Predicate)`,
  그리고 `getEntitiesWithoutDragonParts` 와 개수 제한(`…, int maxCount`) 판을 둔다. 몸통은 서버 `World.entitiesInBoxNow(box)`(바닐라 `Level.getEntities(null, box)` — 충돌 상자가 겹치는 것, 경계만 닿는 것 제외)
  → NMS shim 으로 바꿔 `except` 빼기·종류/클래스 거르기·술어 → 목록. 스레드 규칙은 `entitiesInBoxNow` 그대로(그 region 스레드·전역 빌림 구간).
  - 차이: Paper 는 청크·구역 순서로 담는다. 서버는 바닐라 순서다(Furnace 의 다른 엔티티 찾기와 같다). 드래곤 부위는 서버 API 가 주는 대로다.
- 시험: shim `Level#getEntities`·`getEntitiesOfClass` 가 Bukkit `getNearbyEntities` 와 같은 집합을 주는지(종류·클래스·술어·제외·개수 제한).

### 4.2 CollisionUtil (뿌리 18위, 클래스 없음, 몫 25 + 따라 풀리는 것)
- Paper 바깥 호출 22개 멤버. 대부분 **순수 수학**(`isEmpty(AABB)`·`voxelShapeIntersect*`·`collideX/Y/Z`·`performCollisions`·`expand/cutUpwards`·`joinOptimized`…)이고,
  레벨을 읽는 것은 `getCollisions`·`getCollisionsForBlocksOrWorldBorder`·`getEntityHardCollisions`·`isCollidingWithBorder` 넷이다.
- 구현(3차): 손 클래스 `ca.spottedleaf.moonrise.patches.collisions.CollisionUtil`(호환 계층 `src/main`). 상자 수학(`isEmpty`·`voxelShapeIntersect`·`collideX/Y/Z(AABB)`·
  `offset/expand/cut*`·`perform*Collisions`·`isCollidingWithBorder`·`getBoxForChunk`)은 Paper 몸통을 바이트코드대로 옮겼다(12-05 완화 범위).
  `collideX/Y/Z(VoxelShape)` 는 바닐라 `VoxelShape#collide`(격자, `NmsShapes.Collide`), `voxelShapeIntersectNoEmpty` 는 격자 `getCoords`·`DiscreteVoxelShape#isFull` 로 같은 값.
- 레벨 읽기: 서버 다리 `ChunkInternals.blockCollisionsNow`(서버 `scanCollisions` — 바닐라 BlockCollisions 와 같은 칸·문맥, 칸마다 옮긴 상자와 상태 번호)와
  `entityCollidersNow`(서버 `entityColliders` — 바닐라 getEntityCollisions 와 같은 조건, 엔티티 손잡이). 블록은 한 상자면 aabbs, 여러 상자면 바닐라 격자 VoxelShape(voxels)에 싣고,
  술어는 겹치는 블록에만 묻는다(Paper 순서). 불러오지 않은 청크는 Paper 와 같은 범위(1e-7 넓힘 ±1, 높이가 월드 밖이면 보지 않음)로 알려 와
  COLLIDE_WITH_UNLOADED_CHUNKS 면 청크 기둥 상자, LOAD_CHUNKS 면 그 자리에서 불러올 수 없어 `UnsupportedNmsCall`(거짓 결과 대신 거절).
  보더는 shim `WorldBorder#getCollisionShape`(바닐라 join(무한 상자, 보더 상자, ONLY_FIRST))·`isInsideCloseToBorder`(바닐라 식).
- 시험: `CollisionUtilMathTest`(상자 수학 4개), `CollisionUtilShellTest`(전체 껍데기 — 모양 14종을 흩어 놓은 8×4×8 칸과 보트에서 무작위 4,000번:
  처음 겹치지 않은 상자의 이동은 서버 `Entity.collideBoundingBox` 와 비트까지 같고, CHECK_ONLY 는 서버 `noCollision` 의 반대와 같다, 보트 상자·술어·보더).
- **Paper ≠ 바닐라(그대로 둠)**: 처음부터 겹친 상자가 움직일 때 바닐라는 겹친 모양의 격자 칸 경계에서 막고(울타리 기둥 안 0.5 등), Paper 는 한 상자 모양을 상자 수학으로 다뤄
  겹친 상자를 막지 않는다. 플러그인이 부르는 것은 Paper 의 이 클래스이므로 Paper 쪽을 따른다(서버 자체 이동은 바닐라). 엔티티 상자도 Paper 는 1e-7 좁혀(바닐라는 넓혀) 찾는다.
- 결과: 던지는 메서드 8,311 → 8,282(−29). 따라 풀릴 줄 알았던 바깥 호출처는 다음 막힘으로 넘어갔다 — `Entity.collisionLoadChunks`(Paper 필드, 9개 —
  감싸개 손 shim 인스턴스 필드라 연결 줄이 있어야 함, 엔티티 갈래), `CollisionVoxelShape`(4)·`ChunkSystemEntity`(3) 클래스, `LazyEntityCollisionContext`(2, 폭발만), `Entity.blocksBuilding`(2).

### 4.3 나머지 moonrise(청크 체계 내부 — `NewChunkHolder`·`ChunkTaskScheduler`·`RegionizedPlayerChunkLoader`·`SWMRNibbleArray`·목록 자료형)
- 표본 100개 조사(PR 907)에서 이것을 부르는 플러그인은 0개, Chunksmith·Terra 처럼 부르는 것은 Paper 에서도 다르게 돈다. 서버 구조와 가장 달라 몫당 비용이 가장 크다.
- 목록 자료형(`ReferenceList`·`IteratorSafeOrderedReferenceSet`·`SynchronisedLong2*Map`)은 서버와 상관없는 순수 자료형이라 몸통 복사 범위에 `ca/spottedleaf/moonrise/common/list`·`common/map` 을 넣는 것만으로 풀 수 있다 —
  CraftEventFactory 실험처럼 효과를 먼저 잰다(4차 후보).
- **4차 잰 결과(2026-12-16): 하지 않는다.** 자료형 클래스(`common/list`·`common/map`·`concurrentutil/map`·`util`)는 javap 로 보면 정말 java·fastutil·NMS 형식만 쓰지만,
  - 막는 몫은 첫 막힘 기준 28메서드(ReferenceList 10·SynchronisedLong2ObjectMap 8·IteratorSafeOrderedReferenceSet 5·IBlockDataList 2·체인 해시표 2·IntegerUtil 1)뿐이고,
    그중 20개는 손 shim(ChunkHolder 7·ServerLevel 8·ServerChunkCache 2·LevelChunkSection 2·GoalSelector 1)의 `moonrise$…` 청크 체계 메서드라 클래스가 생겨도 손 shim 에 없는 moonrise 필드에서 다시 막힌다.
    실제로 풀릴 것은 껍데기 `EntityTickList` 5·`StructureCheck` 4 정도(약 9).
  - 넣으려면 `BodyCopies.PAPER_PURE` 범위만으로는 안 된다 — Paper 서버 서명표(`tools/compat/sig-tables.sh` 의 `-PsigPrefix`)에 `ca/spottedleaf/` 가 없어 껍데기가 만들어지지 않는다.
    서명표 접두를 바꾸면 `full-shells-1.21.1.fp` 지문이 바뀌어 CI·러너의 서명표 캐시를 모두 다시 만들어야 한다. 9메서드에 비해 비용·위험이 크다(CraftEventFactory 실험과 같은 결론).

## 5. 차례와 PR 묶음
| PR | 내용 | 예상 몫(뿌리 표 합, 상한) |
|---|---|---|
| 1차 | 1.1 길 종류 캐시, 2 표지 필드 셋, 4.1 EntityLookup 엔티티 찾기 | 24 + 11 + 74 ≈ 109 |
| 2차 | 3 RandomState(Paper 몸통 통째 + 부트스트랩 설정 + 노이즈 설정 id 다리) | 약 69~120 |
| 3차 | 4.2 CollisionUtil, 1.2 습격 보기 | 25 + 7 + α (실제 −29, −48) |
| 4차 | 4.3 moonrise 목록 자료형 몸통 복사 실험 | 잼: 실제 약 9 — 하지 않음(4.3) |

- 각 PR 마다 클라우드에서 T-263 재셈(위 기준과 같은 도구 `ShimMethodCount`)을 PR 본문에 적는다.
- 러너 대조는 `runner-train` 라벨 하나(열차가 안 돌면 `runner-verify`), 대조 중 푸시 금지.
