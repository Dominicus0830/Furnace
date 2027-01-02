# 이식 줄(`.ports`) — 형식 요약

설계 전문: `docs/roadmap/port-bridge-2026-11-27.md`(5·6장). 생성기: `furnace-api/src/portgen`(`PortSpec` 검사, `PortGen` 생성).

- 파일: `<영역 번호>-<영역 이름>.ports`(번호·이름은 `../fill-areas.txt`). 첫 줄 `#furnace-ports 1 <판> area=<번호>`.
- 머리줄: `class <NMS 클래스> = <서버 클래스(org.domi.furnace.server. 뒤)> kind=<kind>`.
- 멤버줄: `[static ]<NMS 이름><서술자> -> <서버 메서드> check=<검사> [live|copy]`.
  - 평문 이름은 Paper 서명표의 공개·보호 이름뿐, private·패키지 멤버는 `#지문`(연결 줄과 같다).
  - NMS 정적 멤버는 앞에 `static`. 서버 대상 메서드는 `public` 이어야 한다(생성 구현은 다른 패키지).
  - `ItemStack` 을 돌려주는 줄은 `live`(바닐라가 든 객체) 또는 `copy`(새 객체)를 꼭 적는다.
- 한 줄이 만드는 것: `api.internal.port.<Area>Port` 메서드, `server.port.gen.<Area>PortImpl` 구현(첫 호출 `PortGuards`),
  `compat.nms.port.gen.<Area>Ports` 스텁 + 연결 줄 `<영역>.ports.links`(`FullShells` 가 껍데기 멤버를 스텁으로 잇는다).

## 지금(P1) 되는 것

| 무엇 | 값 |
|---|---|
| 검사 | `pure`(검사 없음, 레벨 인자 금지), `pos`(레벨 하나 + `BlockPos` — 첫 자리 칸의 주인 region 에서), `entity`(받는 쪽 엔티티의 주인 스레드 — 아래), `any`(`kind=level` 받는 쪽의 스레드 안전 월드 값 — 아래) |
| 인자 kind | 원시형, `String`, `BlockState`(상태 번호), `Block`(종류 객체 → 서버 블록 번호), `BlockPos`(x·y·z), 레벨(`Level`·`ServerLevel`·`LevelReader` … — 월드의 `ServerLevel` 만, 플러그인 레벨은 다음 PR), `RandomSource`(플러그인 난수를 콜백으로) |
| 반환 kind | `void`, 원시형, `String` |
| 받는 쪽(인스턴스 줄) | `kind=block`(`pure`·`pos`), `kind=entity`(`check=entity`만), `kind=child`(`check=entity`만), `kind=level`(`pos`·`any`), `kind=blockentity`(`pos`) |

그 밖(`menu`·`detached` 검사, 메뉴·아이템 kind, `hook`, `new(…)`, `inout`·`same`)은 생성기가 "아직(P2~P4)"으로 거절한다.

## kind=level / kind=blockentity (P3a, 2026-12-04)

- `kind=level` 받는 쪽(레벨 자신 — `Level`·`LevelAccessor`·`LevelReader` … 의 인스턴스 줄). 받는 쪽은 월드의 `ServerLevel` 만(`Peers.world`, 플러그인 레벨은 거절).
  - `check=pos`: `BlockPos` 인자가 있어야 하고 다른 레벨 인자는 없다. 첫 `BlockPos` 칸의 주인 region 레벨이 받는다(서버 클래스는 `block.BlockLevel`·`block.ChunkLevel` — region 레벨이 그 클래스인지 `PortKinds.level` 이 확인). 스레드 규칙은 블록 `pos` 줄과 같다.
  - `check=any`: 서버 클래스가 `world.World` 또는 `block.LevelServices` 인 줄만 — 모든 스레드가 읽어도 되는 값(시계·날씨). 인자는 원시형·`String` 만. 생성 구현의 첫 호출은 표지 `PortGuards.any()`.
    **줄이 부르는 서버 메서드에 `@PortAnyThread` 를 붙여야 한다**(근거 한 줄과 함께). 붙이지 않으면 `PortImplOwnerFirstTest` 가 멈춘다 — 같은 클래스의 시드 바꾸기·청크 상태 읽기가 any 로 새지 않게(PR #694 검토).
  - 줄 예: `5-level-chunk-storage.ports` — `Level#getGameTime`(any), `LevelAccessor#scheduleTick(BlockPos, Block, int)`(pos, `Block` 인자).
- `kind=blockentity` 받는 쪽(월드에 있는 블록 엔티티 — 청크 보기). `check=pos` 만, 레벨 인자는 받지 않는다(제 레벨·제 자리를 쓴다). 호환 쪽이 짝(묶였으면)·월드·제 자리를 넘기고, 서버가 제 자리 칸의 주인 region 에서 서버 블록 엔티티를 받는다(`PortKinds.blockEntity`: 짝이 그 서버 클래스면 그것 — 지워진 것이어도 Paper 처럼 그 객체, 짝이 없으면 그 자리에서 찾음, 다른 클래스면 거절).
  - 짝이 다른 클래스면 지워졌든 아니든 거절한다(그 자리의 새 블록 엔티티로 바꿔 돌리지 않는다). 짝이 없을 때 그 자리 블록 엔티티는 **있는 것만** 찾는다(만들지 않는다 — Paper 에서 플러그인 호출이 블록 엔티티를 만드는 일은 없다).
  - 거절(정직하게): 월드에 넣지 않은 블록 엔티티(`new` 로 만든 것 — 월드 밖 블록 엔티티는 다음 PR 의 `detached`).
  - 한계: 지워진 짝의 자리가 지금 로드 안 된 곳이면 주인 region 이 없어 거절한다(Paper 는 그 객체의 필드를 그대로 읽어 준다). 드물고 정직하다.
  - 한계: `LevelAccessor` 의 바닐라 기본 메서드(`scheduleTick` 등)를 플러그인이 스스로 구현한 `LevelAccessor`(월드젠 감싸개 등)에서 부르면 `Peers.world` 가 거절한다 — 플러그인 레벨 콜백(`PortLevel`)이 들어오는 PR 에서 푼다.
  - 줄 예: `1-block.ports` — `ComparatorBlockEntity#getOutputSignal`·`setOutputSignal`.
- 시험: `PortSpecTest`(문법·거절), `PortBridgeLevelTest`(값·쓰기·스레드·거절).

## kind=value:v2 (P4a, 2026-12-04)

- 받는 쪽: 숨은 상태를 서버 객체 하나가 들고 **스스로 잠그는** 값 객체(설계 4.2 V2). shim 은 `PortPeer` 를 구현해 짝 열쇠를 낸다 — 서버 객체 자신(거울, 나중) 또는 그 객체를 가진 api 월드. 서버 `PortKinds.value` 가 열쇠에서 서버 객체를 찾는다(월드 → `World.border()`).
- `check=any` 만, 인자는 원시형·`String` 만. 서버 클래스는 `PortSpec.VALUE_SERVER`(지금 `world.WorldBorder`) — 늘릴 때는 `PortKinds.value` 의 찾기와 함께. 줄이 부르는 서버 메서드에 `@PortAnyThread`(근거 한 줄).
- 줄 예: `5-level-chunk-storage.ports` — `WorldBorder` 읽기 15·`getDistanceToBorder`·`isWithinBounds` 둘·설정자 8(Paper 1.21.1 소스와 서버 몸통을 줄마다 견줌). 설정자는 Paper 처럼 경계 이벤트·듣는 이 알림을 부른 스레드에서 낸다.
- **손 shim 멤버**: 손 shim 에 이미 있는 멤버(서명표 없는 빌드에서도 선언이 필요한 것 — `CraftWorldBorder` 가 부른다)는 몸통을 지우지 않고 생성 스텁 `<Area>Ports.<NMS 이름>$<멤버>` 를 부르게 고친다. `generateFullShells` 는 손 몸통이 그 줄의 스텁을 부르면 쓰인 줄로 본다(`Links.consumeHandPortCalls`, 시험 `LinksTest`) — 안 부르면 "쓰이지 않은 줄" 로 멈춘다.
- 아직: `getStatus`(열거 반환 kind 없음 — 스냅샷 상태 번호), `tick`·`applySettings`·`createSettings`·듣는 이(서버 형식 인자·반환), `new WorldBorder()`(월드 밖 경계 — 열쇠 없음, 거절). 레코드 값(V1, `kind=value`)의 자동 변환은 처음 쓰는 영역(네트워크)과 함께.
- 시험: `PortSpecTest`(규칙·생성 모양), `PortBridgeLevelTest`(경계 읽기·쓰기가 서버 객체에 닿음 — 테스트·전역·region 스레드, 열쇠 거절), `NmsWorldBorderTest`(바닐라 값·식).

## kind=entity / check=entity (영역 3 스레드, 2026-12-04)

- 받는 쪽: 월드에 있는 엔티티 shim → 그 Furnace 핸들(`Peers.entity`) → 서버가 주인 스레드에서 서버 엔티티를 찾고(`PortGuards.onEntity`) 줄의 서버 클래스인지 확인(`PortKinds.entity`). 서버 클래스가 아니면 `UnsupportedNmsCall`(조용히 다른 동작을 돌리지 않는다).
- 스레드: 주인 스레드면 바로, 틱 스레드가 아닌 스레드는 주인 region 에 넘겨 최대 10초 기다림(엔티티를 따라가는 대기열 — 기다리는 사이 옮겨 가도 따라감), 다른 region·전역 틱 스레드는 `ThreadOwnershipException`(호환 `NmsEntityOwner` 와 같은 규칙).
- 거절(정직하게): 아직 월드에 없는 엔티티, 플레이어 받는 쪽, 남의 핸들. 인자는 원시형·`String` 만(다른 엔티티·레벨·자리·상태를 받는 줄은 그 kind 를 처음 쓰는 PR 에서).
- 생성 구현의 첫 호출은 `PortGuards.onEntity` 다(작업을 람다로 먼저 만드는 `LambdaMetafactory` 호출만 `PortImplOwnerFirstTest` 가 건너뛴다).
- 줄 예: `2-entity-core.ports` — `LivingEntity#isDeadOrDying`, `Mob#hasRestriction`, `Mob#setAggressive`(바닐라·Paper javap 와 서버 몸통을 줄마다 견줌). 시험: `PortBridgeEntityTest`(값·쓰기·스레드·거절), `PortSpecTest`.
- 다음: 몹에 딸린 객체(내비게이션·이동/시선 컨트롤·두뇌)는 "딸린 객체" kind 로 따로 더한다 — 받는 쪽 shim 이 몹 핸들을 쥐고, 서버 객체는 `몹.getNavigation()` 식으로 찾는다.
- `outside=<int>` (P3a 뒤): `check=pos` 이고 `int` 를 돌려주는 줄에만. 첫 `BlockPos` 가 월드 가로 ±3천만 밖이면 지역 검사 없이 그 값을 돌려준다(예: `LevelReader.getMaxLocalRawBrightness` 의 15). 생성 구현의 첫 호출은 `PortGuards.outsideWorld`(월드 손잡이 확인).

## kind=child — 몹에 딸린 객체 (영역 3 스레드, 2026-12-04)
**2026-12-16: 이 kind 로 잇는 줄은 없다.** 몹 제어·길찾기는 묶인 보기(`NmsLinkedControls`·`NmsLinkedNavigation`)가 공개 메서드를 덮고, 필드는 `=> bound` 리다이렉트가 잇는다
(`docs/compat/bound-mob-ai-views-2026-12-16.md`). 생성기 지원은 남아 있다.

내비게이션·이동/시선 제어처럼 몹이 접근자로 돌려주는 객체. 머리줄에 `via=<서버 몹 클래스>#<접근자>` 가 필요하다.
```
class net.minecraft.world.entity.ai.control.MoveControl = entity.ai.control.MoveControl kind=child via=entity.Mob#getMoveControl
  hasWanted()Z -> hasWanted check=entity
```
- 서버: 몹 서버 엔티티를 `PortGuards.onEntity` 로 받고(스레드 규칙은 kind=entity 와 같다) `via` 접근자로 서버 객체를 찾아 `PortKinds.child` 가 그 클래스인지 확인한다.
- 호환: `Peers.child` 가 껍데기의 `mob` 필드(바닐라 제어·내비게이션이 다 이 이름)로 몹 핸들을 찾는다. 몹 껍데기가 접근자로 돌려준(`Peers.bindChild`) 것만 받고,
  `new` 로 만든 것은 UnsupportedNmsCall — **이 kind 로 잇는 멤버는 지금 던지는 몸통(채우지 않은 것)뿐이다.** 이미 채운 필드 읽기(wanted*·speedModifier 등)는
  플러그인이 `new` 한 제어가 자기 필드로 답하고 있으므로 잇지 않는다(바닐라와 같은 동작을 깨지 않게). 묶인 껍데기를 돌려주는 PR 에서 "묶였으면 서버, 아니면 자기 필드"
  가드와 함께 열고, 묶음 표시도 그때 껍데기 안 숨은 칸으로 옮긴다.
- 아직 없는 것: 몹 껍데기의 접근자(`getNavigation()` 등)가 묶인 껍데기를 돌려주는 줄(돌려주는 kind) — 다음 PR. 그 전에는 껍데기가 묶이지 않아 줄이 열리지 않는다(지금과 같은 거절).

## 엔티티 인자 (영역 5 스레드, 2026-12-05 — 블록·아이템 영역 공용)
- 인자 타입 `Entity`·`LivingEntity`·`Mob`(NMS)을 `check=pos` 줄에서 받는다(받는 쪽은 `kind=block` 등 무엇이든). 호환: `Peers.entity`(월드에 있는 엔티티의 api 핸들 — 아직 월드에 없으면 UnsupportedNmsCall).
- 서버: 줄이 칸의 주인 region 스레드로 옮겨진 뒤 `PortGuards.entityArg` 가 **그 스레드가 주인인** 서버 엔티티를 준다. 다른 region 의 엔티티는 기다리지 않고 `ThreadOwnershipException`(region 끼리 서로 기다리면 교착). 월드에서 빠진 몹은 마지막 값 그대로. **플레이어 인자는 아직 거절**(서버 핸들이 달라 다음 PR).
- K5(2026-12-05)부터 `check=entity` 줄·반환·플레이어·다른 region(빌림)도 된다 — [kinds/entity.md](kinds/entity.md). pure·any 줄은 여전히 막는다.
- 엔티티 인자 null 허용 표지 `null=<n>`(2026-12-06) — [kinds/null-entity-arg.md](kinds/null-entity-arg.md).
- 줄 예: `1-block.ports` — `HayBlock#fallOn`, `SlimeBlock#stepOn`. 시험: `PortBridgeEntityArgTest`, `PortSpecTest#entityArgumentRules`.

## kind=value + `value` 줄 — 값 레코드 V1 (네트워크 영역, 2026-12-05)

- 선언: `value <NMS 레코드> = <서버 레코드> <성분>:<형식> …`(형식: 원시형, `String`, `UUID`, `Instant`, `bytes`=byte[] 복사). 성분 이름은 NMS·서버 레코드가 같아야 한다(서버 표준 생성자·접근자를 그대로 쓴다).
  NMS 레코드는 호환 계층이 컴파일 때 아는 껍데기여야 한다(`records.spec` 에 `class …` 한 줄 + `shimLock` 으로 잠금 파일에 성분 R 줄).
- 머리줄 `class <NMS 레코드> = <서버 레코드> kind=value`: 그 레코드를 받는 쪽(인스턴스 줄)·정적 줄. 인자·반환이 선언된 값 레코드이면 호환 스텁이 NMS 레코드 ↔ api 중립 복사본(`<Area>Port.<이름>`)으로,
  서버 구현이 중립 복사본 ↔ 서버 레코드로 바꾼다(null 은 null). 복사 값이라 스레드 소유가 없다 → `check=pure` 줄에서만. `UUID` 인자·반환은 그대로 건넨다.
- 줄 예: `7-network.ports` — `SignedMessageLink#root`·`unsigned`(정적)·`advance`(인스턴스, MAX 면 null). 시험: `PortBridgeNetworkTest`, `PortSpecTest`.
- 아직: 성분이 다른 값 레코드·리스트인 레코드(`LastSeenMessages`)·`PlayerChatMessage`(Component·FilterMask)·`SignedMessageBody`(지금 껍데기에 성분이 없다 — 잠금에 R 줄이 먼저 필요).

## 값 kind — dir·enum·vec3, state·pos 반환 (K1, 2026-12-05)

설계: `docs/roadmap/port-kinds-batch-2026-12-05.md`. 스레드 소유가 없는 값이라 어느 `check=` 줄(pure·pos·entity·any …)에서도 인자로 받는다.

| kind | NMS | 경계(중립) | 서버 | null |
|---|---|---|---|---|
| `dir` | `Direction` 인자·반환 | `int` 서수 | `int`(`block.Dir` 번호 = 바닐라 서수) | −1 |
| `enum` | 선언한 열거형 인자·반환 | `String` 상수 이름 | 서버 열거형(`valueOf`) | null |
| `vec3` | `Vec3` 인자·반환 | api `math.Vector3d` | 인자 새 `double[3]`, 반환 `double[]`·`entity.Vec3`(겹친 `PortKinds.vec3Out`) | null |
| `state` 반환 | `BlockState` | `int` | `int` | 모르는 번호는 거절 |
| `pos` 반환 | `BlockPos` | api `world.BlockPos` | `block.Pos` | null |

- 열거형 선언: `enum <NMS 열거형> = <서버 열거형(org.domi.furnace.server. 뒤)>` 한 줄(그 파일 어디서나 쓴다). NMS 열거형은 호환 컴파일 때 보이는 손 shim 이어야 한다.
  양쪽 상수 이름·순서는 `PortEnumNamesTest` 가 본다. `Direction` 은 선언하지 않는다(따로 `dir` — 서버가 int).
- 인자 kind 의 서버 형식은 하나다(생성기는 서버 서술자를 모른다). 서버 메서드가 다른 형식(예: `entity.Vec3` 인자)을 받으면 생성 코드 컴파일이 멈춘다 — 그 줄은 쓰지 않거나 서버에 겹치기를 더한다.
- 줄 예: `1-block.ports` 레드스톤 신호 6줄(dir 인자 — 레버·버튼·걸쇠 getSignal 은 이미 `@idiom` 자동 연결이 있어 줄을 두면 겹침으로 멈춘다), `2-entity-core.ports` `Entity#getOnPos`·`Mob#getRestrictCenter`(pos 반환)·`AbstractMinecart#getMotionDirection`(dir 반환).
- 시험: `PortSpecTest`(`valueKindRules`·`valueKindGeneratedShapes`), `PortBridgeValueKindsTest`(서버 직접 호출과 같은 값·왕복), `PortEnumNamesTest`.

## 값 kind — nbt·item (K2·K3, 2026-12-05)

| kind | NMS | 경계(중립) | 서버 | null |
|---|---|---|---|---|
| `nbt` | `CompoundTag` 인자·반환 | api `NbtCompound`(깊은 복사) | `net.io.nbt.NbtCompound`(`ApiNbt`) | null |
| `item` | `ItemStack` 인자·반환 | api `ItemStack`(값 복사) | `entity.ItemStack`(`ApiConvert.item`) | 빈 스택 ↔ `EMPTY` |

- 둘 다 복사 값이라 스레드 소유가 없다 → 어느 `check=` 에서도 인자로 받는다.
- `inout=<n>`: n 번째(0부터) `CompoundTag` 인자를 서버가 채우는 줄(V3 되쓰기, 바닐라 `saveToBucketTag`·`addAdditionalSaveData` 처럼 넘긴 태그에 쓰는 메서드). 서버가 쓴 내용을 호출 뒤 원래 NMS 태그에 그대로 되쓴다(태그를 비우고 다시 채움).
- 아이템 반환은 `copy` 만 된다. `live`(서버 스택과 같은 객체)는 메뉴 거울(P2b, 아이템 스레드) 뒤. 모르는 아이템 이름은 정직하게 거절.
- 줄 예: `2-entity-core.ports` 동물 15종 `isFood(ItemStack)`(item 인자), 물고기 3종 `getBucketItemStack`(item 반환), `Tadpole#loadFromBucketTag`(nbt 인자).
- 시험: `PortSpecTest`(`nbtAndItemRules`·`nbtAndItemGeneratedShapes`), `PortBridgeValueKindsTest`(`itemAndNbtLinesMatchTheServer`·`nbtInoutWritesBackLikeVanilla`).

## 받는 쪽 kind=player (2026-12-05)

- 머리줄 `class <NMS 플레이어 클래스> = entity.Player kind=player`(서버 클래스는 늘 `entity.Player`). 스텁은 껍데기의 api 플레이어 핸들(`Peers.player`)을 넘기고,
  서버는 `PortGuards.onPlayer` 로 서버 플레이어를 받는다.
- `check=entity`: 플레이어 주인 region 스레드면 바로, 아니면 엔티티와 같은 규칙(틱 스레드는 거절, 아니면 플레이어 대기열로 넘겨 최대 10초 기다림).
  끊긴 플레이어는 남은 객체로 바로(Paper 는 ServerPlayer 객체가 남아 마지막 값으로 답한다).
- 줄 표지 `menulock`(`check=entity menulock`): 플레이어 메뉴(remote·stateId·커서·인벤토리)를 고치는 줄. 주인 스레드로 먼저 넘긴 뒤 생성 몸통이 `menuLock().hold()` 를 쥐고 부른다(설계 6.1 R1). 창(kind=menu)을 받는 `check=menu` 와 다르다.
- 메뉴 잠금을 쥔 스레드는 주인 region 을 기다리지 않고 `ThreadOwnershipException`(엔티티 줄도 같다) — 그 region 이 같은 잠금을 기다릴 수 있다.
- 인자: 값 kind, 레벨 없는 `BlockPos`(서버 `block.Pos`), 엔티티([kinds/entity.md](kinds/entity.md)). 레벨 인자는 아직.
- 먼 region(다른 region 틱 스레드에서 부름)은 지금 엔티티와 같이 거절 — "영역 넘는 엔티티 접근" 결과가 바뀌면 `PortGuards.awaitOwner` 한 곳을 고친다.
- 줄 예: `8-server-commands-stats.ports` `ServerPlayer#getRaidOmenPosition`·`setRaidOmenPosition`·`allowsListing`. 시험: `PortSpecTest`(`playerReceiverRules`·`playerGeneratedShapes`), `PortBridgePlayerTest`.

## 값 kind — text·sound (K4, 2026-12-05)

| kind | NMS | 경계(중립) | 서버 | null |
|---|---|---|---|---|
| `text` | `Component` 인자·반환, `MutableComponent` 반환 | api `text.Text` | api `Text` 그대로 | null |
| `sound` | `SoundEvent` 인자·반환 | `String` 이름 | `String`(서버 소리 이름, minecraft 이름공간은 경로만) | null |

- 글 인자는 `MutableComponent` 만 바꿀 수 있다(플러그인이 직접 구현한 Component 는 `Component.furnace` 가 정직하게 거절). 반환은 새 `MutableComponent`.
- 소리 반환은 등록된 소리면 `SoundEvents` 상수와 같은 객체, 아니면 바닐라처럼 범위 고정 없는 새 소리.
- 줄 예: `2-entity-core.ports` 울음소리 `getAmbientSound` 23종·`Player#getDisplayName`(kind=player), `1-block.ports` `BrushableBlock` 솔질 소리 2·`BaseContainerBlockEntity#getDisplayName`.
- 시험: `PortSpecTest.textAndSoundGeneratedShapes`, `PortBridgeValueKindsTest.soundAndTextLinesMatchTheServer`, `PortBridgePlayerTest.displayNameIsTheServersDecoratedName`.
## kind=menu / check=menu (영역 4 스레드, 2026-12-05)
- 인자: 값 kind·BlockPos·플레이어(다른 플레이어도 그 메뉴 잠금을 쥐고 된다) — [kinds/menu-player.md](kinds/menu-player.md).

- 받는 쪽: 서버가 연 창의 보기(`NmsMenus.View`·`InventoryMenu`, 둘 다 `PortMenuPeer`)가 (주인 플레이어 핸들, 창 번호)를 낸다(`Peers.menu`). 서버 `PortGuards.onMenu` 가 그 플레이어의 열린 창(번호가 같은 것, 인벤토리 창은 0)을 찾아 줄의 서버 클래스인지 확인한다(`PortKinds.menu`).
- 스레드(설계 6.1): 블록에 매이지 않은 창은 지금 스레드에서 메뉴 잠금(`MenuLock.hold`, R2 포함)을 잡고 돈다. 블록에 매인 창은 그 칸 주인 region 스레드에서 잠그고 돈다 — 주인이면 바로, 틱 스레드(전역·다른 region)는 `ThreadOwnershipException`, 아니면 잠금 없이 그 region 에 넘겨 최대 10초 기다린다(R1). 그 사이 창이 닫혔거나 청크가 내려갔으면 `PortRefused`(서버 클릭 처리처럼 닫지는 않는다).
- 거절(정직하게): `new` 로 만든 창(서버 창과 짝 없음 — 다음 PR, 설계 8.2), 닫힌 창.
- 첫 판 인자: 원시형·`String` 만(아이템·플레이어·컨테이너 kind 는 다음 PR). 줄 예: `4-item-inventory.ports` — `AbstractContainerMenu#setData`·`suppressRemoteUpdates`·`resumeRemoteUpdates`. 시험: `PortBridgeMenuTest`, `PortSpecTest`.

## 새 반환·받는 쪽 (영역 5·6 스레드, 2026-12-05 — 설명은 `kinds/` 폴더)
- 반환 BlockState(서버 상태 번호 → shim 상태): [kinds/state-return.md](kinds/state-return.md)
- 반환 RandomSource(옛 LCG 48비트 상태 → shim 난수): [kinds/random-return.md](kinds/random-return.md)
- value:v2 서버 클래스 DimensionType(월드 열쇠): [kinds/value-v2-dimension-type.md](kinds/value-v2-dimension-type.md)
- 반환 BlockPos(Pos → asLong → BlockPos.of)·check=any 자리 인자: [kinds/pos-return.md](kinds/pos-return.md)
- 인자 Orientation(번호 + 1)·check=entity 의 제 ServerLevel: [kinds/orientation.md](kinds/orientation.md)
- 받는 쪽 ItemStack(복사본 → 서버 정적 메서드, write 되쓰기): [kinds/item.md](kinds/item.md)
- 창 컨테이너 거울(kind=container, live getItem)·창 줄의 Slot/Container 인자: [kinds/container.md](kinds/container.md)
- 레벨에 넣기 전 엔티티에게 도는 줄 표시 `detached=read`·`detached=write`: [kinds/detached.md](kinds/detached.md)
