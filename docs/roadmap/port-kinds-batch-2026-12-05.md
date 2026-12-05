# 이식 다리 — 받는 틀(kind) 묶음 설계 (2026-12-05)

근거: 공유 폴더 `furnace/research-2026-12-05/faster-porting.md` 3장(C1·C2). 이식 다리 설계 `port-bridge-2026-11-27.md` 3·4·6장의 kind 표를
"처음 쓰는 PR 에서 하나씩" 대신 수요표 순서로 한 번에 정한다. 소유 검사(`PortGuards`)·메뉴 잠금(`MenuLockScope`) 규칙은 바꾸지 않는다.

## 1. 수요(직접 셈)

G4 짝 목록(`furnace/plans/g4-port-pairs-2026-11-27/`)의 "같은 이름 짝" 5,481개에서 인자·**반환**을 함께 봤다(연구 문서는 반환을 세지 않아 2,096 — 지금
생성기는 반환으로 원시형·String·UUID·값 레코드만 받으므로 실제로는 2,051). 받는 쪽(인스턴스) kind·`check=` 제약은 세지 않았다(위쪽 상한).

| 묶음 | 홀로 더하면 열리는 짝 | 탐욕 순서 누계 |
|---|---:|---:|
| 엔티티 인자(Entity·LivingEntity·Mob·Player … 하위 형식) | +495 | 2,546 |
| NBT(CompoundTag 인자·반환) | +217 | 2,764 |
| 아이템(ItemStack 인자·반환) | +117 | 2,909 |
| 반환 state·pos(+FluidState) | +86 | 3,011 |
| 방향(Direction 인자·반환) | +65 | 3,183 |
| 벡터(Vec3·AABB) | +59 | 3,271 |
| 엔티티 반환 | +42 | 3,344 |
| DamageSource 인자 | +42 | 3,392 |
| SoundEvent 반환 | +47 | 3,449 |
| 글(Component) | +36 | 3,486 |

서버 쪽 형식(짝 서버 메서드의 같은 자리)도 셌다 — kind 의 서버 형식은 이것으로 고른다: Direction → `int`(173/175, 서버 `block.Dir` 번호 = 바닐라 서수),
CompoundTag → `net.io.nbt.NbtCompound`(218), ItemStack → `entity.ItemStack`(170), Vec3 인자 → `double[]`(21/26), Vec3 반환 → `double[]` 26·`entity.Vec3` 12,
BlockState 반환 → `int`(148), BlockPos 반환 → `block.Pos`(31), Component → `api.text.Text`(19+26), SoundEvent 반환 → `String`(53), InteractionResult 반환 → 서버 열거형 `block.InteractionResult`(51).

## 2. 새 kind (모두 값 — 스레드 소유가 없어 어느 `check=` 줄에서도 쓴다)

| kind | NMS | 중립(경계) | 서버 | null | PR |
|---|---|---|---|---|---|
| `dir` | `Direction` 인자·반환 | `int` 서수 | `int`(`Dir` 번호) | −1 | K1 |
| `enum` | `enum <NMS> = <서버 열거형>` 으로 선언한 열거형 인자·반환 | `String` 상수 이름 | 서버 열거형 `valueOf` | null | K1 |
| `state` 반환 | `BlockState` | `int` | `int` | (번호 범위 밖 → 거절) | K1 |
| `pos` 반환 | `BlockPos` | api `world.BlockPos` | `block.Pos` | null | K1 |
| `vec3` | `Vec3` 인자·반환 | api `math.Vector3d` | 인자 `double[3]`(새 배열), 반환 `double[]`·`entity.Vec3` 둘 다(겹친 `PortKinds.vec3`) | null | K1 |
| `nbt` | `CompoundTag` 인자·반환 | api `nbt.NbtCompound`(깊은 사본) | `net.io.nbt.NbtCompound` | null | K2 |
| `item` | `ItemStack` 인자, 반환 `copy` | api `item.ItemStack`(값) | `entity.ItemStack` | 빈 스택 | K3 |
| `text` | `Component` 인자·반환 | api `text.Text` | api `Text`(서버도 씀) | null | K4 |
| `sound` | `SoundEvent` 반환 | `String` 이름 | `String` | null | K4 |

- **열거형 자동(C2)**: 줄 파일에 `enum net.minecraft.world.InteractionResult = block.InteractionResult` 한 줄. 생성기가 양쪽 `valueOf` 변환을 만든다. 상수 이름이 어긋나면 그 상수가 실제로 건널 때 거절(`PortRefused`)되는데, 그 전에 시험 `PortEnumNamesTest` 가 모든 선언의 양쪽 상수 이름·순서를 비교해 빌드에서 잡는다. 호환 쪽은 NMS 열거형을 이름으로 쓰므로 컴파일 때 보이는 손 shim 열거형이어야 한다(값 레코드와 같은 제약).
- **인자의 서버 형식은 하나**: 생성기는 서버 서술자를 모른다(설계 [검토 8]). 그래서 인자 kind 하나는 서버 형식 하나로 바꾼다(위 표). 다른 서버 형식을 받는 메서드(예: `entity.Vec3` 를 받는 서버 메서드)는 javac 가 생성 코드 컴파일에서 멈춘다 — 그 줄은 서버 쪽에 표 형식 겹치기를 더하거나 쓰지 않는다. 반환은 겹친 `PortKinds.<kind>(…)` 로 여러 서버 형식을 받는다.
- **`inout`(V3) — NBT 만**: 바닐라가 인자 묶음 태그에 써 넣는 멤버(`addAdditionalSaveData`, `saveAdditional` …)는 인자에 `inout=<번호>` 를 단다. 서버 구현이 부른 뒤 서버 태그를 중립 사본에 되쓰고, 호환 스텁이 그 사본을 NMS 태그에 되쓴다(먼저 비우고 — 바닐라는 기존 키를 남기고 덮어쓰므로 **들어올 때 있던 키도 사본에 실려 왕복하니** 결과가 같다). 넘겨 기다리는 길에서도 되쓰기는 부른 스레드에서, 완료 뒤(happens-before)다. 읽기만 하는 멤버(`readAdditionalSaveData`, `load`)는 `inout` 없이 — 줄을 쓰는 스레드가 javap 로 확인.
- **아이템(K3)**: 인자는 V1 복사(서버 `ItemStack` 은 불변이라 바닐라가 인자 스택을 줄이는 멤버(`shrink`)는 같은 결과를 못 낸다 — 그런 줄은 쓰지 않는다, 줄 쓰는 스레드가 javap 확인). 반환은 `copy` 만. `live`(바닐라가 든 객체를 돌려줌)는 메뉴 거울(P2b, 아이템 스레드)과 함께 — 지금은 생성기가 거절.
- **엔티티 인자·반환(K5)**: PR 734 의 `check=pos` 엔티티 인자를 `check=entity` 줄(같은 region)·플레이어 인자·엔티티 반환으로 넓히는 일. PR 734 병합과, "다른 region 엔티티를 틱 스레드에서 받으면 거절할지"(지금 거절 — 교착 없음) 결정 뒤에 한다.
- 빼 둔 것: `FluidState`·`AABB`·`DamageSource` 는 호환 컴파일 때 보이는 손 shim 이 없거나(FluidState·AABB 는 껍데기만) 서버 형식이 여럿이다 — 처음 쓰는 영역이 손 shim 과 함께.

## 3. 생성물 모양

- api: 위 중립 형식만(4.1 집합 그대로 — `World`·`Vector3d`·`BlockPos`·`NbtCompound`·`ItemStack`·`Text` 는 api 값 형식).
- 서버: 인자 `PortKinds.<kind>(a, W)` → 서버 형식, 반환 `PortKinds.<kind>Out(…)`(겹치기). 첫 호출은 그대로 `PortGuards.*`.
- 호환: 인자 `Peers.<kind>(a, W)`(형식이 다르면 `UnsupportedNmsCall`), 반환 `Peers.<kind>Of(…)`.
- 시험: kind 마다 `PortSpecTest`(문법·거절) + 왕복 시험(서버 직접 호출과 같은 값), 열거형은 `PortEnumNamesTest`.

## 4. PR

K1 방향·열거형·state/pos 반환·벡터 → K2 NBT(+inout) → K3 아이템 → K4 글·소리 → K5 엔티티(결정·PR 734 뒤). 각 PR 에 그 kind 를 쓰는 실제 줄 몇 개를 같이 넣는다(바닐라 javap·서버 몸통을 줄마다 견줌).

## 플레이어 절 — 받는 쪽 kind=player (추가 범위, 2026-12-05)

ServerPlayer 채움 카드 56장(네트워크 스레드)이 기다린다. 서버 플레이어(`entity.Player`)는 서버 `Entity` 하위가 아니라 따로 있어 entity kind 로 받을 수 없다.

- 받는 쪽: api 플레이어 핸들(`PlayerHandle`) → 서버 `entity.Player`. 주인 = `ownerRegion` 스레드(`isOnOwnerThread`), 전역 빌림 구간은 `RegionBorrow.claim`.
- 검사 `entity`: 주인이면 바로 / 틱 스레드면 거절(엔티티와 같음, 먼 region 결정 따름) / 아니면 `Internals#withEntity`(플레이어 대기열 `runOnOwner`)로 넘겨 기다림.
  끊긴 플레이어는 남은 객체로 바로(Paper 의 남은 ServerPlayer 와 같음).
- 줄 표지 `menulock`(check=entity 위, 창 받는 쪽 check=menu 와 다름): 위와 같이 주인 스레드로 간 뒤 생성 몸통이 `menuLock().hold()`(MenuLock 도우미만 — 맨 synchronized 없음). 잠금 → 기다림 순서가 생기지 않는다(R1).
- 공통: 메뉴 잠금을 쥔 스레드는 기다리지 않고 거절(클릭 처리 중 플러그인 코드가 다른 region 을 기다리면 그 region 이 같은 잠금을 기다릴 수 있다).
- 인자: 값 kind + 레벨 없는 BlockPos. `mayInteract(Level, BlockPos)` 같은 레벨 인자 줄은 K5 와 함께.
