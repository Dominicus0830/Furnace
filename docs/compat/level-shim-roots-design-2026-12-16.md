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
- 크기: `Raid` 는 필드가 40개 넘는 큰 클래스라 보기 하나로 몫 7 이상(바깥 22개 호출처의 몸통)이 풀린다. **3차 PR**(moonrise 와 같이)로 미룬다 — 몫이 작고 `Raid` 손 shim 이 크다.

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

### 3.2 설계 — "순수 값은 Paper 몸통, 밀도는 서버 라우터"
- `random`·`aquiferRandom`·`oreRandom`·`positionalRandoms`·`noiseIntances` 는 **순수 값**(시드·설정의 legacy 난수 여부·노이즈 매개변수만으로 정해짐)이다 → Paper 식을 그대로 shim 에서 계산
  (손 shim 이 이미 갖는 `XoroshiroRandomSource`·`LegacyRandomSource`·`forkPositional`·`fromHashOf` 를 쓴다). 노이즈 매개변수(첫 옥타브·진폭 — 데이터 팩 `worldgen/noise`)는 서버가 읽은 값을 받는다
  (`ChunkInternals.noiseParameters(world, id)` 새 다리, 없으면 `NormalNoise` 를 만들지 않고 거절).
- `router`·`sampler` 는 **서버 라우터를 비추는 밀도 함수 어댑터**(`NmsDensityFunctions.Server`)로 만든다. `compute(ctx)` 는 서버 라우터의 같은 칸 함수(final_density·기후 6개·대수층·광맥)를
  `ctx.blockX/Y/Z` 에서 계산한다. 서버 라우터는 바닐라 라우터를 바닐라 식 그대로 이식한 것이라(월드젠 parity 시험이 증명) 값이 같다. `mapAll(visitor)` 은 `visitor.apply(this)`(바닐라 `Marker` 이 아닌 잎과 같다),
  `minValue`/`maxValue` 는 서버 함수 값, `fillArray` 는 칸마다 `compute`.
  - `Climate.Sampler`(레코드: 기후 밀도 함수 6개 + 스폰 목표 목록)는 Paper 레코드 생성자 그대로, 성분만 위 어댑터. 스폰 목표 목록은 서버가 쓰는 것(`BiomeSampler` 의 출발점 목록)을 받는다.
- `surfaceSystem` 은 Paper 생성자 `SurfaceSystem(RandomState, BlockState defaultBlock, int seaLevel, PositionalRandomFactory)` 를 그대로 부른다 — 안쪽 노이즈는 위 `getOrCreateNoise`(순수 값)로 만들어지므로
  서버와 같은 값이 나온다. 기본 블록·해수면은 서버 생성 설정에서.
- `RandomState.create(settings, noises, seed)`(플러그인이 직접 만드는 길)는 Paper 몸통 그대로 둔다 — 서버와 상관없는 순수 계산이다(노이즈 설정 shim 이 갖춰진 만큼 산다).
- 시험(서버와 값 대조): 오버월드·네더·엔드에서 칸 수백 개를 골라 `sampler().sample(x>>2, y>>2, z>>2)` 가 서버 `BiomeSampler` 의 목표점과, `router().finalDensity().compute` 가 서버 라우터와,
  `getOrCreateNoise(키).getValue` 가 서버 노이즈와 같은지, `getOrCreateRandomFactory(id).at(pos).nextLong()` 이 서버 난수와 같은지. 표면 체계는 `SurfaceSystem#getSurfaceDepth` 를 서버 지표 깊이와 견준다.
- 위험: 서버 라우터에 바닐라 이름 줄(`vein_toggle` 등)이 다 있는지, 평지·디버그 월드(라우터 없음)는 Paper 처럼 `NoiseRouter` 전부 0(바닐라 `NoiseRouterData.none()`)인지 확인이 필요하다.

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
- 설계: 손 클래스 `ca.spottedleaf.moonrise.patches.collisions.CollisionUtil`(호환 계층 `src/main`). 순수 수학은 Paper 몸통을 그대로 옮긴다(12-05 완화 범위 — Furnace 이름, 바이트코드 기준).
  Paper 몸통이 moonrise 가 `VoxelShape` 에 더한 메서드(`moonrise$…`)를 쓰는 곳은 바닐라 `Shapes`/`VoxelShape` 공개 메서드로 같은 값을 낸다(Paper 의 최적화 갈래는 결과가 같다).
  레벨을 읽는 넷은 shim `Level#getBlockCollisions`·`getWorldBorder`·`getEntityCollisions`(서버 충돌 수집 `ChunkInternals.collisionBoxes`)로 번역한다.
- 시험: 순수 수학은 Paper jar 정답과 바로 대조(같은 입력 표), 레벨 넷은 서버 `Entity.move` 결과와 같은 이동량.

### 4.3 나머지 moonrise(청크 체계 내부 — `NewChunkHolder`·`ChunkTaskScheduler`·`RegionizedPlayerChunkLoader`·`SWMRNibbleArray`·목록 자료형)
- 표본 100개 조사(PR 907)에서 이것을 부르는 플러그인은 0개, Chunksmith·Terra 처럼 부르는 것은 Paper 에서도 다르게 돈다. 서버 구조와 가장 달라 몫당 비용이 가장 크다.
- 목록 자료형(`ReferenceList`·`IteratorSafeOrderedReferenceSet`·`SynchronisedLong2*Map`)은 서버와 상관없는 순수 자료형이라 몸통 복사 범위에 `ca/spottedleaf/moonrise/common/list`·`common/map` 을 넣는 것만으로 풀 수 있다 —
  CraftEventFactory 실험처럼 효과를 먼저 잰다(4차 후보).

## 5. 차례와 PR 묶음
| PR | 내용 | 예상 몫(뿌리 표 합, 상한) |
|---|---|---|
| 1차 | 1.1 길 종류 캐시, 2 표지 필드 셋, 4.1 EntityLookup 엔티티 찾기 | 24 + 11 + 74 ≈ 109 |
| 2차 | 3 RandomState(서버 라우터 어댑터·노이즈 매개변수 다리) | 약 69~120 |
| 3차 | 4.2 CollisionUtil, 1.2 습격 보기 | 25 + 7 + α |
| 4차 | 4.3 moonrise 목록 자료형 몸통 복사 실험 | 잰 뒤 결정 |

- 각 PR 마다 클라우드에서 T-263 재셈(위 기준과 같은 도구 `ShimMethodCount`)을 PR 본문에 적는다.
- 러너 대조는 `runner-train` 라벨 하나(열차가 안 돌면 `runner-verify`), 대조 중 푸시 금지.
