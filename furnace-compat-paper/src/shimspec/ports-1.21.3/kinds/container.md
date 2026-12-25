# kind=container·Slot/Container 인자 — 서버가 연 창의 컨테이너 거울 (2026-12-05, 설계 8.1 P2b)

## 거울
- `player.containerMenu`·`inventoryMenu` 거울(NmsMenus)의 칸 중 창이 가진 컨테이너 칸은 **서버 컨테이너마다 거울 하나**(`NmsMenus.OwnedContainer`)다. 칸 번호는 서버 컨테이너 안 번호와 같다. 모루 재료 칸과 결과 칸처럼 컨테이너가 여럿인 창도 바닐라처럼 따로 본다. 서버가 `ChunkInternals.MenuLook` 의 `containerGroup`·`containerIndex` 로 알려 준다.
- 거울의 읽기·쓰기는 아래 이식 줄로 서버 컨테이너에 바로 간다(Paper 처럼 쓰기도 된다). 검사는 `menu` 라서 창 줄과 같은 메뉴 잠금·스레드 규칙을 따른다. 블록에 매인 창은 그 칸 region 에서 처리한다.
- `getItem` 은 칸에 묶인 스택(`live`)이다. 고치면 그 칸이 아직 같은 값일 때 서버가 한 번에 바꾼다(`PortKinds.replaceIn` → 서버 `replaceInPlace`). 그새 칸이 바뀌었으면 스택은 칸에서 떨어진다. `setItem` 은 넘긴 객체를 칸에 묶는다(바닐라는 그 객체를 든다).
- 플러그인 보관함 창(Bukkit `createInventory`, `Menu#storage`)은 클릭 밖에서 바뀐 칸을 곧바로 `Menu` 에 되쓴다(`MenuSession.SessionContainer`). 보관함이 아닌 메뉴는 보는 사람마다 사본이라 되쓰지 않는다.
- 옛 길 `ChunkInternals.menuSlotNow`·`replaceMenuSlotNow`(클라이언트에 알린 값, 고치면 던짐)는 지웠다.

## 줄
```
class net.minecraft.world.Container = menu.Container kind=container
  getItem(I)Lnet/minecraft/world/item/ItemStack; -> get check=menu live
  setItem(ILnet/minecraft/world/item/ItemStack;)V -> set check=menu
```
- 받는 쪽은 `PortContainerPeer`(주인 플레이어, 창 번호, 그 컨테이너를 쓰는 칸 하나)다. 서버는 `PortKinds.container(창, 칸, 서버 클래스)` 로 그 칸의 컨테이너를 받는다.
- NMS `Container` 는 인터페이스라 **연결 줄을 만들지 않는다**. 손 거울이 생성 스텁(`ItemInventoryPorts.Container$…`)을 부른다.
- `live` 는 kind=container 의 `(I)ItemStack` 줄에만 쓸 수 있다. 생성기가 짝 `…$replace` 를 함께 만든다.

## 창 줄의 Slot·Container 인자
- `check=menu`(kind=menu) 줄의 `Slot`·`Container` 인자는 받는 창의 칸 번호로 건넌다.
  - Slot: 그 객체의 칸 번호(`Peers.menuSlot`) → 서버 `PortKinds.slot(창, 번호)`.
  - Container: 그 컨테이너를 쓰는 첫 칸 번호(`Peers.menuContainer`) → 서버 `PortKinds.container(창, 번호, menu.Container)`.
- 같은 창의 것만 받는다. 다른 창이나 플러그인이 만든 칸·컨테이너는 `UnsupportedNmsCall` 이다.
- 줄 예: `AbstractContainerMenu#slotsChanged(Container)`. 몸통 복사가 이미 채운 멤버(`canDragTo`·`canTakeItemForPickAll` 의 `return true`)에 줄을 두면 생성이 "line not used" 로 멈춘다 — 하위 창 줄(서버 짝이 다른 몸통)은 러너 관문으로 확인.
- 아직 안 되는 것: 정적 줄의 칸 인자(`canItemQuickReplace` 등 받는 창이 없음), 플러그인이 만든 컨테이너(P2c), `Slot` 받는 쪽 줄, 창의 `getCarried` live.
- 시험: `PortSpecContainerTest`(규칙·생성 몸통), `PortBridgeContainerMirrorTest`(실행), `NmsInventoryMenuTest`(상자 창 칸 쓰기).

## 표지 hand (2026-12-05)

손 shim 이 이미 몸통을 가진 멤버(손 `AbstractContainerMenu` 의 `setCarried`·`incrementStateId`·`stillValid`·`quickMoveStack`)는 연결 줄로 채울 수 없다
(관문 "line not used"). 이런 줄에는 표지 `hand` 를 단다: 생성기는 서버 몸통·api 메서드·호환 스텁은 그대로 만들고 `.ports.links` 에는 줄을 쓰지 않는다.
손 멤버는 서버가 연 창(거울)일 때 `ItemInventoryPorts.<클래스>$<멤버>(this, …)` 를 부르고, 플러그인이 만든 창은 제 필드나 바닐라 규칙(추상 멤버는 재정의
필요)을 따른다. 아무 kind 의 줄에나 달 수 있다.

## 표지 live=<서버 설정자> (2026-12-05)

창이 든 칸 하나를 돌려주는 kind=menu 인자 없는 줄(`getCarried` → 커서 칸)은 `live=setCarried` 로 적는다. 호환은 돌려준 스택을 그 칸에 묶고(`Peers.liveItem`),
고치면 `<스텁>$replace(self, expect, next)` → 서버 `PortKinds.replaceVia(지금 값, 설정자, …)` 가 창 잠금 안에서 지금 값이 expect 일 때만 설정자로 둔다(그새 바뀌었으면
스택이 칸에서 떨어진다 — 바닐라에서 칸에서 빠진 객체와 같다). 손 `setCarried` 도 넘긴 객체를 같은 짝으로 묶는다(바닐라는 넘긴 객체를 그대로 든다).
