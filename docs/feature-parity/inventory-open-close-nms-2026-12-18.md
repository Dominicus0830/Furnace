# NMS 로 부르는 창 열기·닫기 이벤트 설계 (2026-12-18)

플러그인이 NMS 로 부르는 Paper 창 열기·닫기 조각을 Furnace 서버 창과 잇는 방법. 기준은 Paper 1.21.1 서버 바이트코드(`javap -c`).
관련: 플러그인이 `new AnvilMenu(...)` 로 만든 창을 서버 창으로 쓰는 일은 `furnace/designs/port-bridge-2026-11-27.md` 8.2 가 맡는다(이 문서 밖).

## 1. Paper 의 조각

| 조각 | Paper 몸통 |
|---|---|
| `CraftEventFactory.handleInventoryCloseEvent(p, 까닭)` | `InventoryCloseEvent(containerMenu.getBukkitView(), 까닭)` 내기 → `containerMenu.transferTo(inventoryMenu, p)`(보는 사람 장부). **창은 닫지 않는다** |
| `ServerPlayer.doCloseContainer()` | `containerMenu.removed(p)` → `inventoryMenu.transferState(containerMenu)` → `containerMenu = inventoryMenu`. **이벤트·패킷 없음** |
| `ServerPlayer.closeContainer(까닭)` | handleInventoryCloseEvent(까닭) → 닫기 패킷(그때의 `containerMenu.containerId`) → doCloseContainer. 인자 없는 것은 UNKNOWN |
| `ServerPlayer.closeUnloadedInventory(까닭)` | handleInventoryCloseEvent(까닭) → 닫기 패킷 → `containerMenu = inventoryMenu`(removed·transferState 없음) |
| `ServerGamePacketListenerImpl.handleContainerClose(패킷, 까닭)` | 주 스레드 확인 → `isImmobile()`(죽음·잠)이면 끝 → handleInventoryCloseEvent(까닭) → doCloseContainer(패킷 없음). 패킷의 창 번호는 보지 않는다. 인자 하나짜리는 PLAYER |
| `CraftEventFactory.callInventoryOpenEventWithTitle(p, menu, 취소)` | 열린 창이 인벤토리 창이 아니면 `handleContainerClose(새 닫기 패킷, OPEN_NEW)` → `containerMenu.transferTo(menu, p)` → `InventoryOpenEvent(menu.getBukkitView())`·`setCancelled(취소)`·내기 → 취소면 `menu.transferTo(containerMenu, p)` 뒤 `(null, null)`, 아니면 `(titleOverride(), menu)` |
| `ServerPlayer.openMenu` | 위 결과의 제목 덮개가 있으면 그것을, 없으면 창 제목을 열기 패킷에 쓴다 |

## 2. Furnace 의 짝 (결정 — 코디네이터 확정, 도미니코 위임)

- **D1 이벤트 길.** NMS 로 부른 닫기 이벤트는 서버가 스스로 닫을 때와 같은 서버 이벤트(`api.event.inventory.InventoryCloseEvent` → Bukkit 다리)로 낸다. Paper 에는 이벤트 길이 하나뿐이라, 같은 창 닫기가 Furnace 처리기와 Bukkit 처리기에 함께 보여야 Paper 와 같은 관측이 된다. 그래서 다른 `CraftEventFactory` 메서드(Bukkit 처리기에만 보냄)와 달리 서버를 거친다. 월드에 없는 플레이어(바닐라 생성자로 만든 것)는 서버 창이 없어 Paper 순서 그대로 Bukkit 처리기에만 낸다.
- **D2 서버 닫기 나누기.** 서버의 닫기를 조각으로 나눴다(`ConnectionHandler.nmsCloseContainer`, 다리 `ChunkInternals.closeMenuNow(까닭, close, packet, removed, skipIfImmobile)`): 이벤트만 / 이벤트 없이 닫기 / 이벤트+패킷+닫기 / removed 없이 닫기. 서버 자신의 닫기 길(이벤트+닫기)은 그대로다. 이전에는 `doCloseContainer` 도 이벤트를 냈고 `closeContainer(까닭)` 은 까닭을 버리고 플러그인 메뉴만 닫았다 — AnvilGUI 꼴(`handleInventoryCloseEvent` + `doCloseContainer`)이 이벤트를 두 번 받았다.
- **D3 보는 사람 장부(transferTo).** Furnace 에서 서버 창의 보는 사람은 서버가 실제로 열고 닫을 때 정한다(`getViewers` 는 서버 장부를 읽는다). `transferTo` 는 Paper 처럼 두 창의 Bukkit 보기를 만들고(플러그인이 만든 창이면 `UnsupportedNmsCall`) 따로 옮기지 않는다. "이벤트만" 조각은 플러그인 메뉴 세션을 끝내지 않는다 — 세션을 먼저 끝내면 아직 열린 창의 클릭이 끊긴 세션으로 간다. 그 사이(이벤트 뒤 닫기 전) 그 메뉴의 `getViewers` 에 그 사람이 남는 것이 Paper 와 다른 점이다.
- **D4 스레드.** 조각은 메뉴 잠금 안에서 한 번에 돈다(`PortGuards.onMenu`): 블록에 매이지 않은 창은 지금 스레드, 매인 창은 그 칸의 주인 region(지금 스레드가 주인이면 바로, 작업 스레드면 넘겨 기다림). 다른 region 의 틱 스레드면 기다리지 않고 그 region 에 넘긴다 — 교착 대신 플러그인이 실패하지 않는 쪽. 이때만 부른 뒤 곧바로 읽은 `containerMenu` 가 아직 옛 창일 수 있다.
- **D5 이벤트 뒤의 창.** Paper 처럼 이벤트 뒤의 지금 창(처리기가 다른 창을 열었으면 그 창)을 닫는다.
- **D6 죽음·잠.** `handleContainerClose` 만 Paper 처럼 죽었거나 자는 플레이어를 무시한다. (서버 자신의 클라이언트 닫기 처리는 바닐라대로 이 검사가 없다 — Paper 와 다른 점, 아래 남은 일.)
- **D7 열기.** `callInventoryOpenEvent`·`…WithTitle` 은 Paper 순서대로 옮긴다: 열린 창 닫기는 `handleContainerClose(…, OPEN_NEW)` 조각, 열기 이벤트는 넘겨받은 창의 Bukkit 보기로 **Bukkit 처리기에만** 낸다(그 창은 서버가 모르는 NMS 창이라 서버 이벤트를 만들 수 없다). 서버가 스스로 여는 창은 지금처럼 서버 이벤트 → Bukkit 다리이고, Bukkit `InventoryOpenEvent` 를 Paper 소스로 바꾸며 `titleOverride` 를 서버 이벤트에 되돌려 열기 패킷 제목에 쓴다(Paper: 말 인벤토리에는 효과 없음).
- **D8 서버가 여는 모든 창에 열기 이벤트.** 전에는 블록 용기(상자·화로·깔때기·발사기·셜커·신호기·독서대·엔더 상자)·엔티티 용기(상자 배·수레)·말 인벤토리를 열 때 `InventoryOpenEvent` 가 나지 않았다. Paper 처럼 메뉴를 만든 뒤 이벤트를 내고, 취소되면 그 메뉴의 `removed`(빈 커서라 용기의 `stopOpen` 만 — Paper 의 `stopOpen`)로 되돌린다. 열린 창을 닫는 차례(Furnace 는 새 메뉴를 만들기 전에 알림과 함께 닫는다, Paper 는 이벤트 안에서 알림 없이 닫는다)는 그대로다 — 남은 일.

## 3. 남은 일

- 플러그인이 만든 NMS 창을 서버 창으로(`containerMenu = 창`, `initMenu`, 클릭) — port-bridge 8.2.
- 서버의 클라이언트 닫기 처리에 Paper `isImmobile` 검사, Paper 청크 내림 닫기(`closeUnloadedInventory`, removed 없음)와 서버의 UNLOADED 닫기(removed 있음) 차이 — 서버 쪽 결정 필요.
- 블록·엔티티 보관함의 `getViewers`(지금 빈 목록).
- 서버가 여는 창에서 열린 창을 닫는 차례·알림(D8).
