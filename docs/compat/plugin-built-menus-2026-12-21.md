# 플러그인이 만든 바닐라 창 — 명세 창 클래스의 Paper 필드와 서버 창 보기 가드 (2026-12-21)

## 문제
명세로 만든 창 클래스(`ChestMenu`·`FurnaceMenu`·`HopperMenu` …, kind-menus 표의 바닐라 클래스)의 객체는 지금까지 **서버가 연 창의 보기**뿐이었다
(`ShimCtor` 생성자, 칸은 서버 창을 비춤). 그래서 전체 껍데기 합치기는 이 클래스들에 Paper 인스턴스 필드(`container`·`containerRows`·`bukkitEntity` …)를
넣지 않았고(보기 객체에서는 비어 있다), 그 필드를 쓰는 Paper 몸통 — 생성자·`oneRow`/`threeRows` 같은 공장·블록 엔티티 `createMenu`·`getContainer`·`removed`
— 이 모두 "field missing from the shim world" 로 던졌다(러너 12-21 뿌리 목록: `ChestMenu.bukkitEntity` 14, `AbstractFurnaceMenu.bukkitEntity` 12 …).

필드만 넣으면 보기 객체가 빈 필드를 읽는다(`getContainer()` 가 null, `removed` 가 NPE). 반대로 손 상위(`AbstractContainerMenu`)가 보기 객체를 위해
서버 창으로 돌리는 `stillValid`·`quickMoveStack` 을 Paper 몸통으로 덮으면 보기 객체의 시프트 클릭이 서버 창 대신 거울 칸에서 돈다.

## 해법 (생성기 `ServerViewMenus`)
대상: `AbstractContainerMenu` 하위이고 호환 쪽 클래스에 `ShimCtor` 생성자만 있는 클래스. 손으로 Paper 생성자를 쓴 `AnvilMenu`·`ItemCombinerMenu`·
`InventoryMenu`·`RecipeBookMenu` 는 빠진다(그쪽은 손 몸통이 서버 창 짝을 맡는다).

1. **필드** — `ShellMerge` 가 Paper 인스턴스 필드를 그대로(접근·final) 더한다. 값은 Paper 생성자가 넣고, 보기 객체에서는 비어 있다.
2. **필드 쓰기 규칙** — `BodyCopies` 는 그 필드를 이 클래스(·대상 하위 클래스)와 그 안쪽 클래스(`X$n` — Paper 생성자 안에서만 생긴다)의 몸통에서만 허용한다.
   다른 클래스가 읽으면 "used from another class" 로 막는다(보기 객체를 받을 수 있어서). Paper 생성자가 모두 살아 있어야 한다(`needCtorsOf`).
3. **보기 가드** — 필드를 쓰는 인스턴스 메서드(생성자·람다 제외) 맨 앞에 `if (this.furnaceServerView()) …` 를 끼운다:
   - 손 상위가 몸통을 가진 메서드(`stillValid`·`quickMoveStack` 등)면 `return super.m(…)` — 보기 객체는 지금처럼 서버 창으로 돈다.
   - 아니면 껍데기와 같은 `NmsShell.unsupported("C#m")` 던지기 — 보기 객체의 동작은 바뀌지 않는다.
4. **다시 선언한 메서드** — Paper 가 이 클래스에서 다시 선언했지만 손 상위가 이미 가진 메서드는 전에 합치기가 건너뛰었다. 이제 "상위로 넘기기" 몸통
   (껍데기 표지)으로 더하고, 몸통 복사가 되면 Paper 몸통 + 가드(상위로)로 바뀐다. 복사가 안 되면 상위로 넘기기라 동작은 전과 같다.

`AbstractContainerMenu.furnaceServerView()` 는 손 shim 의 `mirror != null`(서버가 연 창의 보기, 플러그인 모루의 짝 포함)이다. 플러그인이 만든 창이 서버 창에
붙은 뒤(`furnaceDriven`)에도 거짓이라 Paper 몸통으로 돈다 — 서버 창 갈고리가 플러그인 창의 `stillValid`·`quickMoveStack` 을 부른다.

## 결과 (로컬, 기준 a30ae5186 + PR 1282)
- 던지는 메서드 4,904 → 4,854(−50). 살아난 것: `ChestMenu` 생성자·공장·`removed`·`getContainer`, Shulker·Hopper·Dispenser·Crafting·Grindstone·
  Cartography·Smithing·Merchant 창 생성자, 블록 엔티티·수레 `createMenu`, 작업대 블록 `getMenuProvider` 람다 등. 가드 30곳, 상위로 넘기기 몸통 35곳(그 가운데
  14곳이 Paper 몸통으로 바뀜 — 메서드 총수가 그만큼 는다).
- 시험: `o3/PluginChestShellTest`(`ShimPluginChestProbe`) — 보기 객체 `stillValid` 는 서버 창, `getContainer` 는 던짐; `new ChestMenu(…)` 는 칸 45·
  `getContainer`·Paper `stillValid`, 서버 창에 붙여 시프트 클릭(Paper `quickMoveStack`)·닫기.
- 같이 고침: 서버 창에 붙은 플러그인 창의 Bukkit 보기가 `getBukkitView` 를 못 쓰면 위쪽 칸 수를 종류 기본값(상자 27)으로 냈다 → 그 창의 칸 수(`CompatInventories.openView`).

## 남은 뿌리 (다음 차례)
- ~~`AbstractContainerMenu.dataSlots` 22~~ → 3단계(아래)에서 풀림.
- `AbstractContainerMenu` 의 다른 손 필드(`remoteSlots`·`synchronizer`·`containerListeners`·`suppressRemoteUpdates` …): 동기화는 서버 창 몫이라 Paper 몸통을 살리지 않는다.
- `getBukkitView` 공변 몸통(Paper `new CraftInventoryView(HumanEntity, Inventory, AbstractContainerMenu)`): 호환 `CraftInventoryView` 생성자 꼴이 달라 막힘.
- `CraftingMenu.access` 를 다른 클래스(이벤트 공장)가 읽는 것 1, `ItemCombinerMenu.resultSlots`·`access`(손 필드) 3.

## 3단계: 데이터 칸 (2026-12-21)
- 호환 손 `AbstractContainerMenu.addDataSlot` 이 플러그인이 만든 창의 칸 목록(`furnaceDataSlots`)에 단다. Paper `addDataSlots(ContainerData)` 는 이것을 불러 몸통 복사로 산다.
  서버 창 보기에서 부르면, 또 서버 창에 붙은 뒤에 부르면 `UnsupportedNmsCall`(뒤에 단 칸은 클라이언트에 닿지 않는다 — 바닐라는 생성자에서만 단다).
- API `PluginMenuPort.DrivenHooks` 에 `dataSlotCount`·`dataGet`·`dataSet`(기본 0칸). 서버 `PluginDrivenMenu` 가 만들 때 칸 수만큼 `DataSlot.of(get, set)` 을 달아
  바닐라 `broadcastChanges`·`sendAllDataToRemote` 가 값을 물어 `container_set_data` 로 보낸다. `setData`(이식 줄)도 이 칸에 닿는다.
- 결과: 같은 기준(a 기준 + 1285)에서 던짐 4,806 → 4,778(−28): 화로·용광로·훈연기·신호기·독서대·베틀 생성자, addDataSlot(s), 베틀·석재 절단기 칸 등.
- 시험: `ShimPluginChestProbe` 3) — `new FurnaceMenu(id, inv)` 의 데이터 칸 4개, 붙인 뒤 칸 2 값을 바꾸면 그 칸 하나만 `container_set_data(id, 2, 37)` 로 간다, 연 뒤 addDataSlot 은 던짐.
