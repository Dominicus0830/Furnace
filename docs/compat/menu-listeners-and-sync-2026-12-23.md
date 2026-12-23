# 창 리스너·동기화 — 듣는 이, 보내는 이, 제작기 창 설계 (2026-12-23)

대상: 분류표(`remaining-menu-block-2026-12-23.tsv`)의 N 묶음 가운데 "안 이음"이 아닌 22개와, 제작기 창 생성자가 풀리면 같이 풀리는 E 묶음의
`CrafterBlockEntity#createMenu` 하나. 코드는 PR 1539 가지(`8c1f02eca`)를, Paper 는 1.21.1 빌드 133 의 바이트코드를 읽었다. 서버를 띄워 확인한 것은 없다.
"읽어서 확인"이라고 적은 문제는 첫 시험으로 먼저 재현한다.

원칙은 `plugin-built-menus-2026-12-21.md` 와 같다. 서버 창이 있으면 값의 주인은 서버 창이고, 아직 서버 창이 없는 플러그인 창은 제 필드가 주인이다.
창 상태는 그 플레이어의 메뉴 잠금 안에서만 만진다.

## 1. 순서

| 순서 | 부품 | 풀리는 메서드 | 서버를 고치나 |
|---|---|---|---|
| ① | 플러그인이 만든 바닐라 창의 버튼·닫기 (**지금 있는 결함**) | 0 (동작 고침) | 아니오 |
| ② | 창 자신의 동기화 상태 | `matchesRemote` `triggerSlotListeners` `updateDataSlotListeners` `synchronizeSlotToRemote` `synchronizeDataSlotToRemote` `synchronizeCarriedToRemote` `transferState` `initializeContents` | 예(작음) |
| ③ | 듣는 이 | `addSlotListener` `removeSlotListener` | 예(작음) |
| ④ | 보내는 이 | `setSynchronizer`, 필드 `ServerPlayer.containerSynchronizer` | 예(작음) |
| ⑤ | 제작기 창 | `CrafterMenu` 생성자 둘·`addSlots`·`getContainer`, `CrafterBlockEntity#createMenu` | 아니오 |
| ⑥ | 나머지 | `doClick` `MenuType#create` `ItemCombinerMenu#createContainer`·`getSlotToQuickMoveTo` `TransientCraftingContainer#getLocation` `StackedContentsCompatible#fillStackedContents` | 아니오 |
| ⑦ | 서버와 Paper 의 차이 둘 | 0 (동작 고침) | 예(작음) |

①은 아이템이 사라질 수 있는 문제라 먼저, 따로 낸다. ②~④는 한 PR(서로 기댄다), ⑤와 ⑥은 한 PR, ⑦은 서버만 바뀌므로 따로 낸다.
이을 수 없는 것은 `ItemCombinerMenu#createResultSlot` 하나다(9장).

## 2. ① 플러그인이 만든 바닐라 창의 버튼과 닫기

읽어서 확인한 것 셋이다.

1. `NmsPluginMenus.overrides(type)` 는 `net.minecraft.` 로 시작하는 클래스를 만나면 멈춘다. 그래서 `new CraftingMenu(…)`·`new StonecutterMenu(…)` 처럼
   **바닐라 클래스 그대로인 창은 재정의 비트가 0** 이다.
2. 그러면 `PluginDrivenMenu.removed` 는 갈고리를 부르지 않고 서버 뿌리 몸통만 돈다. 뿌리 몸통은 커서의 아이템만 돌려준다. Paper 는 이 창들의 `removed` 에서
   재료 칸의 아이템을 플레이어에게 돌려준다. 즉 **플러그인이 연 제작대에 재료를 놓고 닫으면 재료가 사라진다.**
   `clickMenuButton` 도 서버 뿌리 몸통으로 가서 늘 거짓이다. 석재 절단기·베틀·마법 부여대·독서대의 버튼이 아무 일도 안 한다.
3. 비트만 켜면 이번에는 던진다. 이 클래스들의 `removed`·`clickMenuButton` 은 `.ports` 줄이 덮고 있고, 그 줄은 서버의 `StonecutterMenu` 를 찾는데 실제 서버 창은
   `PluginDrivenMenu` 라 `PortKinds.menu` 가 거절한다.

고칠 곳 둘:

**가. 재정의 비트.** `overrides` 의 고리를 `AbstractContainerMenu` 바로 아래까지 돌린다. 바닐라 클래스가 선언한 `removed`·`clickMenuButton`·`canTakeItemForPickAll`·
`broadcastChanges` 도 비트를 켠다. `slotsChanged` 도 켠다. 빈칸 보고(`reportGap`)는 지금처럼 플러그인 클래스에만 한다. 모루 짝(`HooksImpl`)은 지금 규칙 그대로 둔다.
`HOOKS` 표를 쓰는 곳이 둘이므로 함수를 나눠 모루 쪽 비트가 바뀌지 않게 한다.

**나. 이식 줄과 Paper 몸통을 함께 둔다.** 생성기에 규칙 하나를 더한다. `ServerViewMenus.is(클래스)` 인 창의 `kind=menu` 인스턴스 줄은, Paper 몸통을 복사할 수 있으면
연결 줄로 덮지 않고 가드의 "보기일 때" 가지로 쓴다:

```
if (this.furnaceServerView()) return ItemInventoryPorts.<클래스>$<메서드>(this, 인자…);
<Paper 몸통>
```

- 지금의 `furnaceView$` 는 "보기일 때 손 메서드", 이것은 "보기일 때 이식 스텁"이다. `ServerViewMenus.guard` 에 표지 하나(`VIEW_PORT`)를 더하면 된다.
- Paper 몸통을 복사할 수 없으면 지금처럼 연결 줄이 덮는다. 그래서 **던지는 수가 늘지 않는다.** 바뀐 메서드 목록을 생성기 보고에 찍어 PR 에 붙인다.
- 이 규칙이 들어가면 `hand` 표지와 `furnaceView$` 짝을 손으로 쓰던 줄은 단순해진다. 기존 줄은 고치지 않는다. 새 줄부터 쓴다.
- `AbstractContainerMenu` 는 손 클래스라 대상이 아니다. 거기 줄은 플러그인 창에서도 `PluginDrivenMenu` 의 서버 몸통으로 가는 것이 맞다.
- `super.removed(player)` 는 지금처럼 뿌리의 이식 줄 → `PluginDrivenMenu.fromPort` → 서버 뿌리 몸통이다. 커서 돌려주기가 한 번만 일어나는지 시험한다.

이미 이 규칙이 필요한 줄: 창 getter 묶음(2026-12-05), 플레이어 인자 묶음, 제작기 줄 넷(6장). 예를 들어 플러그인이 만든 화로 창의 `getBurnProgress` 도 지금은 거절된다.

## 3. ② 창 자신의 동기화 상태

손 `AbstractContainerMenu` 에 비공개 묶음 하나를 둔다. 필드 이름을 Paper 와 같게 흩어 두지 않고 객체 하나(`NmsMenuSync`)로 모으는 까닭은, 서버 창 보기에는
이 상태가 필요 없어 만들지 않기 위해서다.

```
NmsMenuSync: lastSlots, remoteSlots(NonNullList<ItemStack>), remoteCarried, remoteDataSlots(IntList),
             suppress, listeners(List<ContainerListener>), synchronizer
```

- **아직 서버 창이 없는 플러그인 창**: `addSlot`·`addDataSlot` 이 칸을 늘리고, `broadcastChanges`·`broadcastFullState`·`sendAllDataToRemote`·`setRemoteSlot`·
  `setRemoteCarried`·`suppressRemoteUpdates`·`resumeRemoteUpdates` 가 이 상태로 돈다. 지금은 "보낼 곳이 없다"며 건너뛰는데, 듣는 이가 생기면 건너뛸 수 없다.
  순서는 Paper 와 같다: 칸마다 (듣는 이에게 알리기 → 보내기), 커서, 데이터 칸마다 (바뀜 표시면 알리기 → 보내기).
- **서버 창이 있는 창**: 모두 서버 창에 묻는다.

비공개 메서드 여섯은 반사로만 부를 수 있다. 손으로 쓰고, 몸통은 "제 상태면 위 규칙, 서버 창이면 서버의 같은 메서드"다.

| 메서드 | 서버 창일 때 |
|---|---|
| `triggerSlotListeners(i, stack, supplier)` | 서버 같은 이름. `supplier` 는 서버가 다르다고 판정했을 때만 부른다 |
| `synchronizeSlotToRemote(i, stack, supplier)` | 〃 |
| `synchronizeDataSlotToRemote`·`updateDataSlotListeners` | 서버 같은 이름 |
| `synchronizeCarriedToRemote` | 〃 |
| `matchesRemote(a, b)` | 서버에 묻지 않는다. 두 인자와 보내는 이의 플레이어 설정(8장 나)만 본다 |

서버 쪽은 이 다섯(표의 `matchesRemote` 빼고)을 `public` 으로 바꾸고 `.ports` 에 `#지문` 줄을 더한다. `Supplier` 가 든 둘은 이식 줄로 못 건너므로 `PluginMenuPort` 에 손 메서드로 둔다.

**`transferState(other)`**
- 둘 다 서버 창: 서버 `transferState` 를 부른다. 컨테이너가 같은지는 서버 객체로만 알 수 있다(보기마다 컨테이너 거울을 새로 만들기 때문에 호환 쪽 비교는 틀린다).
  두 창의 주인이 다르면 거절한다(잠금 둘).
- 하나라도 제 상태: 호환 쪽에서 `(container 같은 객체, getContainerSlot)` 으로 짝을 찾고 `lastSlots`·`remoteSlots` 두 값만 옮긴다. 서버 창 쪽은 `syncState` 로 읽고
  `setSyncSlot` 으로 쓴다. 플레이어 인벤토리 칸은 두 창이 같은 `Inventory` 객체를 쓰므로 짝이 맞는다.

**`initializeContents(stateId, items, carried)`**: 칸마다 `getSlot(i).set`, 그다음 커서, 상태 번호. 서버 창이면 셋을 메뉴 잠금 한 번 안에서 한다(`PluginMenuPort.initializeContents`).
사이에 매 틱 동기화가 끼면 반쯤 바뀐 창이 나간다.

**서버 창에 붙을 때(`drive`)**: 지금은 커서만 옮긴다. 상태 번호, `lastSlots`, `remoteSlots`, `remoteCarried`, 데이터 칸 값, `suppress`, 듣는 이, 보내는 이를 모두 옮긴다
(`adoptSync`). 옮기는 동안 아무것도 알리지 않는다. 이 순서가 중요한 까닭: Paper 는 듣는 이를 이미 단 창에 `initMenu` 를 하면 이미 알린 칸을 다시 알리지 않는다.

**공개 필드 넷**(`lastSlots`·`remoteSlots`·`remoteDataSlots`·`dataSlots`)도 Paper 에서는 플러그인이 바로 읽는다. 지금은 필드가 없어 링크 때 빈칸이 된다.
명세의 `=> … port` 줄로 잇는다. 제 상태면 그 목록, 서버 창이면 읽고 쓰기가 서버로 가는 목록 보기(`NonNullList` 하위)를 준다.

## 4. ③ 듣는 이

`PluginMenuPort` 에 더한다:

```
interface ListenerHook { void slotChanged(int slot, ItemStack before, ItemStack after); void dataChanged(int id, int value); }
void addListener(Player owner, int id, ListenerHook hook);
void removeListener(Player owner, int id, ListenerHook hook);
```

- 서버는 `ListenerHook` 을 감싼 `MenuListener` 하나를 `addSlotListener` 에 넘긴다. 이미 단 듣는 이인지는 서버 목록의 `contains` 가 본다. 그래서 감싼 객체의 `equals`·`hashCode` 는
  **플러그인 듣는 이의 것**에 넘긴다(Paper 의 `List.contains` 와 같다).
- 호환 쪽 갈고리는 네 인자 `slotChanged(menu, slot, before, after)` 를 부른다. Paper 가 그렇게 부르고, 재정의하지 않았으면 기본 메서드가 세 인자로 넘긴다. 세 인자를 바로 부르면
  네 인자만 재정의한 플러그인이 못 듣는다.
- `menu` 인자는 **플러그인이 `addSlotListener` 를 부른 그 객체**다. 창이 닫히면 서버 창과 함께 사라지므로 따로 치울 것이 없다.
- 스택은 값 복사다. Paper 도 알릴 때 복사본을 준다.
- `addSlotListener` 는 새로 달았을 때만 바로 `broadcastChanges` 를 한 번 한다. 서버 몸통이 이미 그렇다.
- 듣는 이가 던진 예외는 다른 창 갈고리(`DrivenHooks`)와 같은 길로 간다. 여기서 따로 잡지 않는다.
- 부르는 스레드는 그 창의 변화를 알아챈 스레드(플레이어 지역 또는 블록 지역)이고 메뉴 잠금을 쥐고 있다. 다른 갈고리와 같다.

## 5. ④ 보내는 이

```
interface SyncHook { void initial(ItemStack[] items, ItemStack carried, int[] data); void offHand();
                     void slot(int slot, ItemStack stack); void carried(ItemStack stack); void data(int id, int value); }
void setSynchronizer(Player owner, int id, SyncHook hook);        // null = 보내지 않음
void setServerSynchronizer(Player owner, int id);                 // 그 연결 자신의 것
```

- 플러그인이 자기 보내는 이를 넣으면 **서버는 그 창의 패킷을 직접 보내지 않는다.** Paper 와 같다. 보내는 일은 플러그인 몫이다.
- `null` 을 넣으면 아무것도 안 보낸다. `setSynchronizer` 는 끝에 늘 `sendAllDataToRemote` 를 한다.
- `ServerPlayer.containerSynchronizer`(Paper 에서 공개 필드)를 더한다. 흔한 쓰임은 이것을 감싸 몇 칸만 바꿔 보내는 것이다. 값은 손 클래스 `NmsServerSynchronizer` 로, 메서드 다섯이
  Paper 와 같은 패킷을 만들어 `connection.send` 로 보낸다(상태 번호는 `menu.incrementStateId()`, 커서는 창 번호 -1·칸 -1, 왼손은 인벤토리 창의 칸 45).
- `setSynchronizer` 가 이 객체를 **그대로** 받으면 `setServerSynchronizer` 로 간다. 값 변환 없이 지금 서버 길 그대로다.
- 비공개 `containerListener` 는 만들지 않는다. 반사로만 닿고, `initMenu` 가 이미 서버의 것을 단다.
- `initMenu(menu)` 는 지금처럼 서버의 것 둘을 단다. 플러그인이 먼저 넣은 보내는 이는 Paper 처럼 이때 바뀐다.
- `player()` 는 기본 메서드라 null 을 돌려줄 수 있다. 8장 나의 판정은 null 이면 보통 비교를 한다.

## 6. ⑤ 제작기 창

막는 것은 생성자 끝의 `addSlotListener(this)` 하나다. ③이 되면 Paper 몸통이 풀린다. 다만 지금 있는 줄이 플러그인 창을 막는다.

- `CrafterMenu` 의 이식 줄 넷(`setSlotState`·`isPowered`·`isSlotDisabled`·결과 다시 고르기 `#d1ca0c5e1a`)은 2장 나 규칙으로 바꾼다. 안 바꾸면 생성자 안의 결과 고르기가
  "서버 창과 짝이 없다"며 던져 **생성자가 끝나지 않는다.**
- `getContainer()` 는 제 필드를 준다. 서버 창 보기에서는 `furnaceView$getContainer` 로 칸 0의 컨테이너(거울)를 준다. 거울은 `Container` 이고 Paper 반환형도 `Container` 라 맞는다.
- 결과 고르기는 `CrafterBlock.getPotentialResults` → `RecipeCache.get` 을 지난다. 이 길이 껍데기에서 살아 있는지 먼저 본다. 막혀 있으면 서버의 레시피 찾기로 잇는다.
  `RecipeCache` 를 복사해 살릴 때는 그 안의 캐시를 여러 스레드가 만질 수 있으므로 플레이어 지역마다가 아니라 부를 때마다 새로 찾는다.
- `CrafterBlockEntity#createMenu` 는 생성자가 살면 풀린다. 블록 엔티티가 월드에 묶인 것이면 `containerData` 는 이미 이어진 값이다. 열쇠 켜기·끄기가 서버 블록 엔티티에 닿는지 시험한다.
- 결과 칸(45번)은 보이기만 하는 칸이다. `PluginDrivenMenu.ProxySlot` 이 `mayPickup`·`mayPlace` 를 물으므로 따로 할 일이 없다.

## 7. ⑥ 나머지

- **`doClick`**: 반사로만 부른다. `clicked` 와 같은 손 몸통으로 보낸다(Paper 의 `clicked` 는 `doClick` 을 예외 보고로 감싼 것뿐이다). 단, 플러그인의 `clicked` 재정의를 다시 타지 않게 서버의
  `superClicked` 를 쓴다. 같이 고칠 것: 붙지 않은 플러그인 창의 `clicked` 는 지금 던진다. 접속한 플레이어가 인자로 오므로 `NmsPluginMenus.drive` 로 서버 창을 만들어 돌리면 된다.
  `containerMenu` 에는 넣지 않는다. 보내는 이가 없으니 패킷도 안 나간다. Paper 와 같은 결과다. 그 창이 이미 다른 플레이어의 것이면 거절한다.
- **`MenuType#create(id, inventory)`**: 이름 → 두 인자 생성자 표(`NmsMenuFactories`)를 손으로 둔다. 상자 여섯은 줄 수만 다른 공장이다. 생성자는 전체 껍데기에만 있으므로 `MethodHandle` 로
  처음 부를 때 찾는다. 서버에만 있는 이름이면 `UnsupportedNmsCall`. 대장장이 작업대는 손 상위 생성자가 모루만 받으므로 지금처럼 까닭을 적어 거절된다.
- **`ItemCombinerMenu#getSlotToQuickMoveTo`**: Paper 는 입력 칸이 비었으면 0, 아니면 첫 입력 칸 번호를 준다. 바닐라 두 창 모두 첫 입력 칸이 0이라 결과는 늘 0이다. 손 몸통으로
  0을 돌려준다. 대장장이 작업대는 제 재정의가 따로 있다.
- **`ItemCombinerMenu#createContainer(n)`**: 새 `SimpleContainer` 를 만들고 바뀌면 이 창의 `slotsChanged` 를 부른다. 이름 없는 안쪽 클래스를 손 조각에 두면 서명 관문에 걸리므로
  호환 패키지에 이름 있는 클래스로 둔다.
- **`TransientCraftingContainer#getLocation`**: `CraftingMenu.access` 를 다른 클래스가 읽어 막힌다. 그 필드를 명세 `=> bound` 줄로 바꾼다. 묶임 판정은 `furnaceServerView()` 다.
  플러그인 창은 제 필드, 서버 창 보기는 서버 창의 블록 자리로 만든 `ContainerLevelAccess`(없으면 `NULL`)다. 이벤트 공장이 같은 필드를 읽는 곳도 같이 풀린다.
- **`StackedContentsCompatible#fillStackedContents`**: Paper 에서도 추상이다. 명세에 이름만 적어 추상으로 선언한다. 손 shim 이 구현하는 하위(`SimpleContainer`, 화로 블록 엔티티, 제작 칸)에
  몸통이 있는지 확인한다.

## 8. ⑦ 서버와 Paper 의 차이 둘

**가. 왼손 칸.** Paper 는 창 내용 전체를 보낸 뒤 늘 인벤토리 창의 칸 45(왼손)를 `container_set_slot` 으로 한 번 더 보낸다. Furnace 의 `sendAllDataToRemote` 에는 이것이 없다.
창을 연 동안 클라이언트의 왼손 칸이 어긋났을 때 Paper 에서는 고쳐지고 Furnace 에서는 남는다.
`MenuSynchronizer` 에 `default void sendOffHandSlotChange() {}` 를 더하고 `sendAllDataToRemote` 끝에서 부른다. `ServerMenus` 는 창 번호 0, `inventoryMenu().incrementStateId()`,
칸 45 로 보낸다. 인벤토리 창의 상태 번호가 하나 더 오르므로 번호를 단언하는 시험을 같이 고친다.

**나. 느슨한 비교.** Paper 는 플레이어마다 `simplifyContainerDesyncCheck` 를 둔다. 켜면 "클라이언트가 아는 것과 같은가"를 종류와 개수만으로 본다. 처음 값은 설정
`unsupported-settings.simplify-remote-item-matching`(기본 꺼짐)이다. Furnace 에는 이 설정 필드만 있고 아무도 읽지 않으며, `CraftPlayer` 의 두 메서드도 없다.
서버 `Player` 에 `volatile boolean` 하나를 두고 `MenuSynchronizer.looseMatch()` 로 읽는다. 자리는 `synchronizeSlotToRemote`·`synchronizeCarriedToRemote` 에서 보통 비교가 **다르다고 한 뒤**다.
보통 비교에서 같으면 느슨한 비교에서도 늘 같으므로 순서를 바꿔도 결과가 같고, 칸이 안 바뀐 틱에는 비용이 없다.

## 9. 잇지 않는 것

- **`ItemCombinerMenu#createResultSlot`**: 비공개이고 Paper 생성자 안에서 한 번만 부른다. 이 클래스의 플러그인 창은 만들 때 이미 서버 창과 짝이 되어 칸이 정해져 있다.
  나중에 부르면 Paper 는 결과 칸을 하나 더 단다. 그 칸은 서버 창에 닿지 않아 클라이언트와 칸 수가 어긋난다. 까닭을 적어 던진 채로 둔다.
- 연 뒤에 더한 칸·데이터 칸을 서버 창에 붙이는 것: 바닐라 클라이언트의 칸 수는 창 종류가 정한다.

## 10. 속도

- 매 틱 도는 서버 `broadcastChanges` 는 바뀌지 않는다. 듣는 이는 목록 하나를 도는 것 그대로이고, 값 변환은 플러그인이 단 듣는 이가 있고 칸이 바뀌었을 때만 한다.
- 서버 창 보기는 `NmsMenuSync` 를 만들지 않는다. 플러그인이 만든 창은 첫 칸을 달 때 만든다.
- 8장 가는 창을 열 때 패킷 하나다. 8장 나는 칸이 바뀐 때에만 불 하나를 읽는다.
- 확인: 창 연 봇 100명으로 `broadcastChanges` 를 PR 앞뒤로 잰다(`tools/bench/ab.py`). 3% 안이어야 한다.

## 11. 시험

Paper 와 견주기는 `tools/plugin-compare` 로 한다. 시험 플러그인 하나가 아래를 차례로 하고 받은 알림을 콘솔에 한 줄씩 찍는다. 같은 jar 를 두 서버에 넣고 `diff.txt` 가 비어야 한다.
`fullShellsTest` 의 probe 는 같은 흐름을 Paper 에서 얻은 줄과 견준다.

| 시험 | 볼 것 |
|---|---|
| 제작대·석재 절단기·베틀·숫돌을 `new` 로 만들어 열고, 재료를 놓고 닫기 | 재료가 인벤토리로 돌아온다. 커서 아이템이 두 번 돌아오지 않는다. **고치기 전에는 실패해야 한다** |
| 같은 창에서 버튼 누르기(0x0D 패킷) | 결과 칸이 채워진다 |
| 끊김·죽음으로 닫기 | 재료가 땅에 떨어진다 |
| 듣는 이를 연 창에 달기 → 칸 바꾸기 → 떼기 → 바꾸기 | 달 때 한 번, 바꿀 때 한 번(앞·뒤 값), 뗀 뒤 0번. 두 번 달아도 한 번 |
| 네 인자만 재정의한 듣는 이, 세 인자만 재정의한 듣는 이 | 둘 다 듣는다 |
| 듣는 이를 단 뒤 `initMenu` | 이미 알린 칸을 다시 알리지 않는다 |
| `containerSynchronizer` 를 감싸 칸 3만 바꿔 보내기 | 클라이언트가 받은 칸 3만 다르다. 나머지 패킷 순서·상태 번호가 Paper 와 같다 |
| `setSynchronizer(null)` 뒤 칸 바꾸기 | 패킷 0개 |
| `transferState`: 서버 창 → 인벤토리 창, 플러그인 창 → 인벤토리 창 | 같은 칸을 다시 보내지 않는다 |
| `new CrafterMenu(id, inv)` 에 재료 놓기, 월드의 제작기 `createMenu` | 결과 미리보기, 잠근 칸에 못 놓음, 잠금이 블록에 닿음 |
| `MenuType` 25종 `create` | 대장장이 작업대만 거절, 나머지는 칸 수·클래스가 Paper 와 같음 |
| 창 열기 패킷 순서 | 내용 → 데이터 칸 → 왼손 칸 |

서버 시험(껍데기 없이): `sendAllDataToRemote` 뒤 왼손 패킷, 느슨한 비교 켬·끔, 두 창 `transferState`.
