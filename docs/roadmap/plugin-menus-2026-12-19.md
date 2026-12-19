# 플러그인이 만든 창을 서버 창에 붙이기 (설계·구현, 2026-12-19)

> 지시(코디네이터 12-19): AnvilGUI 식 플러그인(`nextContainerCounter` → `OpenScreen` 패킷 → `containerMenu = menu` → `initMenu`)이 NMS `AnvilMenu` 생성자와
> `AbstractContainerMenu#initMenu` 로 만든 창을 서버의 바닐라 모루(`server.menu.AnvilMenu` — 결과 계산·이름 바꾸기·PrepareAnvilEvent 완성)에 붙인다.
> 이어서 일반 플러그인 창의 `initMenu`. 동작 기준은 Paper 1.21.1(빌드 133) 바이트코드.
>
> 바탕 설계: `docs/roadmap/port-bridge-2026-11-27.md` 7장(갈고리 하위 클래스)·8.2절(플러그인이 만든 창, 검토 3). 이 문서는 그 설계를 **모루 한 종류에 손 다리로**
> 구현한 기록이다. 생성기 `hook` 문법(7.2의 `$Port` 자동 생성)은 갈고리 클래스가 하나뿐이라 아직 만들지 않았다 — 둘째 종류가 생기면 이 손 다리를 생성기로 옮긴다.

## 1. 실제 플러그인이 하는 일 (jar 로 확인)

| 플러그인 | 흐름 |
|---|---|
| AnvilGUI 1.21_R1 (NexusCore 2.3.0 에 묶임) | `new AnvilContainer(player, nextContainerCounter(), title)` — `super(id, inv, ContainerLevelAccess.create(world, BlockPos(0,0,0)))`, `checkReachable = false`, `setTitle`. 재정의: `createResult`(결과 칸 = 왼쪽 칸 복사, `cost.set(0)`, `sendAllDataToRemote`, `broadcastChanges`), `removed`·`clearContainer` 빈 몸통. 읽기: `containerId`, `itemName`. 열기: `getBukkitView().getTopInventory().setItem(0, …)` → `OpenScreen` 보냄 → `containerMenu = container` → `initMenu(container)`. 이벤트 처리기는 `event.getInventory().equals(inventory)` 로 제 창을 알아본다. 닫기: `CraftEventFactory.handleInventoryCloseEvent` + `doCloseContainer`, `containerMenu = inventoryMenu`, `ClientboundContainerClosePacket` |
| AxGraves(axapi) `openAnvilInput` | 재정의 없는 `new AnvilMenu(nextContainerCounter(), inv, ContainerLevelAccess.create(level, 플레이어 자리))`, `checkReachable = false`, `setTitle`, `getBukkitView().getTopInventory().setItem(0, …)`, `OpenScreen(menu.containerId, menu.getType(), menu.getTitle())`, `containerMenu = menu`, `initMenu(menu)` |
| InvSee++ | `AbstractContainerMenu` 를 직접 상속한 창(플러그인 `Container`·`Slot` 하위 클래스, `clicked` 재정의) — 2단계(6장) |

## 2. 짝(서버 창) 만들기

- 호환 `ItemCombinerMenu(MenuType, int, Inventory, ContainerLevelAccess)` 생성자(손 조각)가 **서버 창을 먼저 만든다**: 손 다리 `api.internal.port.PluginMenuPort.newAnvil(플레이어, 번호, 월드, 자리, 갈고리, 재정의 비트)`.
  서버 구현 `server.port.PluginMenus` 가 `HookedAnvilMenu extends server.menu.AnvilMenu` 를 그 플레이어 연결의 `MenuPlayer`·인벤토리로 만든다.
  지금은 모루(`MenuType.ANVIL`)만 — 다른 종류(대장장이 작업대)의 플러그인 생성자는 `UnsupportedNmsCall`(정직하게, 이유 적음).
- **열쇠**: 짝은 서버 창 번호(플러그인이 받은 진짜 번호)와 별도로 음수 열쇠를 받는다. 이식 줄은 (플레이어, 창 번호)로 창을 찾는데
  (`PortGuards.openMenu`·`ChunkInternalsImpl.openMenu`), 음수면 그 플레이어의 짝을 찾는다 — 붙이기 전(`setItem(0, …)` 이 열기 전에 온다)·닫힌 뒤에도
  모든 창·컨테이너 이식 줄과 칸 거울(`NmsMenus.OwnedContainer`)이 그대로 쓰인다. 서버 등록부는 약한 참조(호환 객체가 짝을 강하게 쥔다).
- 호환 객체는 서버 창의 보기(거울)와 같은 길을 쓴다: `Mirror(Live(플레이어, 열쇠, 모습))` 로 칸을 만들고, 공개 `containerId` 만 진짜 번호.
  그래서 칸 읽기·쓰기, `getCarried`, `broadcastChanges`, `sendAllDataToRemote` 가 서버 창으로 간다.
- 월드에 없는 플레이어(바닐라 생성자로 만든 가짜 `ServerPlayer`)의 인벤토리로 만든 모루는 연결이 없어 서버 창을 만들 수 없다 → `UnsupportedNmsCall`.

## 3. 붙이기·블록 매임·스레드

- `player.containerMenu = x`(필드 리다이렉트 쓰기): 짝이면 서버 `p.setContainerMenu(짝)` 만(Paper 도 필드 대입뿐 — 닫기·이벤트·패킷 없음). 인벤토리 창 보기면
  서버 인벤토리 창으로, 지금 창의 보기면 그대로, 닫힌 서버 창의 보기면 `UnsupportedNmsCall`, 짝 없는 플러그인 창(2단계 전)은 예전처럼 보기 칸에만.
- `ServerPlayer#initMenu(x)`: 그 서버 창에 연결의 `addSlotListener`·`setSynchronizer`(첫 `container_set_content` — Paper `initMenu` 순서). 서버가 연 창의 보기에도 된다.
- **블록 매임(검토 3 — 매임이 기본, `checkReachable` 거짓일 때만 풂)은 붙일 때 한 번 정한다**: `checkReachable` 이 참이고, 접근에 자리가 있고, 그 월드가
  플레이어 월드면 블록 매인 창(`containerBlockPos()` = 자리 — 서버가 연 모루와 똑같이 그 칸 region 에서 처리). 그 칸에 모루가 없거나 멀면 다음 틱의 유효성
  판정(그 칸 region)이 닫는다 — Paper `stillValid`(블록·거리)와 같다. 나머지는 매이지 않은 창(`null` — 클릭·이름 바꾸기·닫기가 플레이어 쪽 메뉴 잠금에서).
  AnvilGUI·AxGraves 는 `checkReachable = false` 라 늘 매이지 않음.
- 매이지 않은 창의 `stillValid`: `checkReachable` 거짓이면 참(Paper). 붙인 뒤 참으로 바꾸면 자리가 없으면 참(Paper `NULL.evaluate` 기본값),
  자리가 있으면 거리만 본다(**가정·차이**: Paper 는 그 칸 블록도 본다 — 매이지 않은 창은 그 칸 주인 스레드가 아니라 읽지 않는다).
- 모루 깎기(`onTake` → `access.execute`): 매인 창은 서버 모루와 같은 몸통. 매이지 않았지만 자리가 있으면 그 칸 region 에 넘기고 **기다리지 않는다**(검토 3 —
  12% 깎임·`AnvilDamagedEvent`·소리 1029/1030 이 그 자리에서). 자리가 없으면(`NULL`) 아무것도 안 한다(Paper 와 같다).
- 서버 `handleRenameItem` 이 매이지 않은 모루에서 `containerBlockPos()` null 로 터지던 것을 고친다(플레이어 쪽 잠금에서 처리).

## 4. 갈고리(플러그인 재정의)

- 재정의 비트: 호환이 `ClassValue` 로 플러그인 하위 클래스 사슬(`net.minecraft` 손 shim 아래 전부)을 한 번 훑는다. 갈고리 멤버:
  `createResult`·`slotsChanged`·`removed`·`clearContainer`·`stillValid`·`mayPickup`·`onTake`·`quickMoveStack`·`setItemName`·`clicked`·`isValidBlock`·`broadcastChanges`·`canTakeItemForPickAll`·`canDragTo`.
  그 밖의 재정의(서버가 가상 호출하는 짝이 없는 것)는 `NmsGaps` 에 `override` 로 보고한다.
- 서버 `HookedAnvilMenu` 의 각 멤버: 비트가 켜졌으면 갈고리(→ 호환이 인자를 NMS 형식으로 바꿔 플러그인 객체를 가상 호출), 아니면 서버 몸통.
- 플러그인의 `super.x()` 와 재정의 없는 직접 호출은 손 shim 몸통 → `PluginMenuPort.superX(…)` → 서버 `superX()`(갈고리를 다시 타지 않음 — 무한 되부름 없음,
  바닐라 `invokespecial` 과 같은 뜻). 그 안의 다른 가상 호출(예: `setItemName` 안의 `createResult`)은 다시 갈고리로 — Paper 와 같다.
- 갈고리는 서버가 이미 메뉴 잠금을 쥔 스레드(매인 창이면 그 칸 region)에서 불린다. 플러그인 코드가 그 안에서 칸을 만지면 같은 스레드의 재진입 잠금이라 교착이 없다.
- 인자: 플레이어 → 그 플레이어의 NMS `ServerPlayer`, 컨테이너 → 입력 칸 거울(그 밖이면 결과 칸 거울), 아이템 → 값 복사본, 블록 상태 → 상태 번호로 만든 NMS 상태.

## 5. 필드·제목·Bukkit 보기

- 필드 리다이렉트(`=>` 줄, 대상 `NmsPluginMenus`): `AbstractContainerMenu.checkReachable`(쓰기 됨), `AnvilMenu.itemName`·`repairItemCountCost`·`maximumRepairCost`·
  `bypassEnchantmentLevelRestriction`(쓰기 됨), `cost`(final — 서버 비용 칸에 묶인 같은 `DataSlot` 객체를 늘 돌려줌). 짝이면 그 짝, 서버가 연 모루의 보기면 그 서버 창.
  서버 `AnvilMenu` 에 Paper 의 `bypassEnchantmentLevelRestriction` 을 더한다(참이면 마법 부여 최대 레벨을 넘어도 합침 — Paper `createResult` 와 같은 자리).
- `getTitle`·`setTitle`: Paper 처럼 한 번만 정할 수 있다(`title already set`)·안 정했으면 `title not set`. 호환 객체가 든다.
- `getBukkitView()`: 짝 모루는 늘 같은 `CraftAnvilView`(위쪽은 칸 0~2 를 서버 창에서 바로 읽고 쓰는 살아 있는 인벤토리, 이름·비용은 서버 값).
  Paper `CraftInventory.equals` 는 감싼 NMS 컨테이너가 같으면 같다 — Furnace 모루 인벤토리는 **서버 창 객체가 같으면 같다**(이벤트 사본 창도 그 서버 창을 기억한다).
  그래서 클릭·끌기·닫기·PrepareAnvil 이벤트의 `getInventory().equals(플러그인이 든 인벤토리)` 가 Paper 처럼 참이다.

### 구현하며 정한 것(2026-12-19)

- `ItemCombinerMenu` 조각의 `access` 필드: 2인자 생성자(`AnvilMenu(int, Inventory)`)는 바닐라의 `ContainerLevelAccess.NULL` 대신 `null` 을 든다
  (`NULL` 은 `ref` 정적 값이라 껍데기 없는 빌드에서 던진다). 이 필드를 읽는 바닐라 몸통은 서버 짝이 대신 돌리므로 동작은 같다. 플러그인이 `access` 를 직접 읽는 일은 표본에 없다.
- `resultSlots` 필드는 두지 않는다(결과 칸은 서버 짝의 칸 2 를 비추는 `Slot` 으로만 닿는다).
- 재정의 멤버(`createResult`·`slotsChanged`·`removed`·`clearContainer`·`stillValid`·`mayPickup`·`onTake`·`isValidBlock`·`clicked` 등)는 `ItemCombinerMenu` 가 아니라
  `AnvilMenu` 조각에 둔다. 상위 `ItemCombinerMenu` 에 두면 전체 껍데기 생성기가 "상위가 이미 가진 멤버"로 보고 하위 `SmithingMenu` 에 Paper 재정의(이식 줄 포함)를
  넣지 않아 대장장이 작업대 보기가 퇴행한다. 그래서 짝은 지금 모루만이고, `ItemCombinerMenu` 를 직접 상속한 플러그인 창은 2단계 몫.
- 붙이기 전(`containerMenu` 에 넣기 전)에 서버가 쏜 `PrepareAnvilEvent` 의 인벤토리는 플러그인 창과 `equals` 가 거짓이다(그때 열린 서버 창이 다르다 — Paper 는 붙이기 전엔 이벤트 자체가 없다).
- 다른 월드를 가리키는 접근 자리는 매이지 않은 창으로 본다(모루 닳기 없음, `stillValid` 참).
- 시험: 가벼운 빌드 `NmsPluginAnvilMenuTest`(AnvilGUI 꼴·맨 모루), 전체 껍데기 `PluginAnvilShellTest`(`ContainerLevelAccess.create` 를 쓰는 실제 순서와 `sendAllDataToRemote`).

## 6. 2단계 — 일반 플러그인 창의 initMenu (InvSee++ 꼴)

플러그인이 `AbstractContainerMenu` 를 직접 상속하고 제 `Container`·`Slot` 을 쓰면 서버에 같은 창이 없다(InvSee++ `MainNmsContainer`: `GENERIC_9x6`, 칸 하위 클래스,
제 컨테이너, `clicked` 재정의 + super). 열기 순서는 모루와 같다(번호표 → 창 → `OpenScreen` → `containerMenu =` → `initMenu`).

- **서버 짝 `PluginDrivenMenu`**(서버 `AbstractContainerMenu` 하위, 음수 열쇠로 모루 짝과 같은 표에 약하게 등록). 붙일 때 호환 창의 칸 목록을 한 번 읽어
  칸마다 (컨테이너 번호, 그 안 번호)를 보내고(바닐라도 생성자에서 칸을 다 단다), 서버는 `ProxyContainer`·`ProxySlot` 을 단다. 칸 읽기·쓰기·판정
  (`getItem`·`set`·`setByPlayer`·`mayPlace`·`mayPickup`·`remove`·`tryRemove`·`safeTake`·`safeInsert`·`onTake`·`onQuickCraft`·`onSwapCraft`·최대 수 등)은
  모두 플러그인 `Slot`/`Container` 객체의 가상 호출(`PluginMenuPort.DrivenHooks`) — 재정의가 없으면 호환 `Slot` 조각의 바닐라 몸통.
- 서버가 돌리는 것: 바닐라 `doClick`·빠른 이동 루프·커서·상태 번호·동기화(`broadcastChanges`·`sendAllDataToRemote`). 커서·상태 번호의 진실은 서버 창이고, 호환
  `getCarried`·`setCarried`·`getStateId`·`incrementStateId` 는 서버 창을 읽고 쓴다(붙기 전에 든 커서는 붙일 때 서버로 옮긴다).
- 창 멤버 갈고리: `clicked`·`removed`·`slotsChanged`·`clickMenuButton`·`broadcastChanges`·`canTakeItemForPickAll`·`canDragTo` 는 플러그인이 재정의했을 때만,
  `stillValid`·`quickMoveStack` 은 바닐라에서 추상이라 늘 플러그인. 호환 쪽에서 들어온 호출(이식 줄 `PortGuards.onMenu`)은 늘 플러그인 재정의의 super 이거나
  재정의 없는 바탕 호출이므로, 그 이름의 멤버 첫 진입은 서버 몸통(`fromPort`) — 플러그인이 제 재정의를 직접 불러도 재정의가 두 번 돌지 않는다. 그 몸통이 부르는
  다른 멤버(예: `doClick` 안의 `quickMoveStack`·`canDragTo`)는 갈고리 그대로.
- 손 `AbstractContainerMenu` 에 `removed`·`slotsChanged`·`clickMenuButton`·`canTakeItemForPickAll`·`canDragTo` 를 선언하지 않는다(바닐라 하위 창도 덮는 멤버라
  손에 두면 전체 껍데기 생성기가 하위 창의 Paper 재정의를 빼먹는다 — 4장 함정). 그래서 갈고리는 플러그인 클래스의 가장 아래 선언을 반사로 찾아 부른다.
  `clicked`·`moveItemStackTo` 는 바닐라에서 `AbstractContainerMenu` 만 선언해 손에 둔다(`clicked` = 서버 클릭 몸통, `moveItemStackTo` = 바닐라 그대로 호환 객체 위에서).
- 붙이는 때: `containerMenu` 쓰기와 `initMenu` 중 먼저 오는 쪽(Paper 는 이 필드로 매 틱 `broadcastChanges`·`stillValid` 를 돈다). 블록 매임은 없다.
- Bukkit 보기: 붙은 창의 클릭·끌기·열기·닫기 이벤트와 `getOpenInventory` 는 Paper `CraftEventFactory` 처럼 그 창의 `getBukkitView()`(재정의하지 않았으면 서버 창 보기).
- 함께 채운 기초: `MenuType` 바닐라 상수 25개(등록 이름의 객체 — 전에는 전체 껍데기에서도 값이 없어 `null`), `OpenScreen` 패킷의 창 종류 보내기(전에는
  "value shim is still an empty shell" 로 거절 — 모루 1단계의 AnvilGUI·AxGraves 여는 패킷도 같은 막힘이었다).
- 아직 아닌 것: InvSee 의 `CraftInventory(Container)` 생성자·`getInventory()`(플러그인 NMS 컨테이너를 Bukkit 인벤토리로 감싸기, 지금 던짐)와 `FakeCraftPlayer` 등
  InvSee 의 다른 막힘은 이 설계 밖. 플러그인이 `ItemCombinerMenu`·모루 아닌 결합 창(`SmithingMenu` 등)을 만드는 경우는 표본 플러그인에 없어 지금처럼
  `UnsupportedNmsCall`.

## 7. 시험

- 전체 껍데기 로더(`@Tag("full-shells")`): AnvilGUI 꼴 하위 클래스(재정의 3개)·AxGraves 꼴 맨 모루 — 열기 순서 그대로, 클라이언트 이름 바꾸기 → 플러그인 `createResult` 가
  결과 칸을 채움, 클릭 이벤트 `equals`, 닫기 때 `removed` 갈고리(아이템 안 돌려줌)·맨 모루는 돌려줌, `itemName`·`cost` 필드, 매이지 않은 창이 스폰에서 먼 곳에서도 열려 있음.
- 일반 플러그인 창: 가벼운 빌드 `NmsPluginDrivenMenuTest`(OpenScreen 창 종류, 시프트 클릭 → 플러그인 `quickMoveStack`, 집기·놓기, 칸 `mayPlace` 재정의, 닫기 `removed`),
  전체 껍데기 `PluginDrivenShellTest`(`super.removed` 가 서버 몸통으로, 직접 부른 재정의가 한 번만, `ResultSlot` 등의 `onTake` 재정의가 껍데기에 남음, `MenuType` 상수).
