# 서버 창의 안쪽 메서드 — 석재 절단기·베틀·거래와 나머지 창 (2026-12-23)

대상: 분류표(`remaining-menu-block-2026-12-23.tsv`)의 M 묶음 15개. 모두 **서버가 연 창의 보기에서만** 던진다(플러그인이 만든 창에서는 Paper 몸통이 돈다).
보기에는 Paper 필드가 없으므로 값을 서버 창에서 읽고 쓴다. 코드는 PR 1539 가지(`8c1f02eca`)를, Paper 는 1.21.1 빌드 133 의 바이트코드를 읽었다. 실행해 확인한 것은 없다.

## 1. 순서

| 순서 | 부품 | 풀리는 메서드 | 서버를 고치나 |
|---|---|---|---|
| ① | 서버 메서드를 열고 줄만 잇기 | `StonecutterMenu#setupResultSlot`, `GrindstoneMenu#createResult`, `CartographyTableMenu#setupResultSlot`, `MerchantMenu#playTradeSound`·`setOffers` | 접근 제한만 |
| ② | 값 변환이 있는 손 메서드 | `StonecutterMenu#getRecipes`·`setupRecipeList`, `LoomMenu#getSelectablePatterns` 둘·`setupResultSlot`, `EnchantmentMenu#getEnchantmentList`, `SmithingMenu#findSlotToQuickMoveTo` | 예(작음) |
| ③ | 칸 바뀜 알림 | `StonecutterMenu`·`LoomMenu#registerUpdateListener` | 예(작음) |
| ④ | 거래 목록 | `MerchantMenu#getOffers`·`moveFromInventoryToPaymentSlot` | 예(작음) |
| ⑤ | 서버와 Paper 의 차이 넷(7장) | 0 (동작 고침) | 예 |

①~③은 한 PR, ④는 한 PR, ⑤는 이벤트가 끼므로 따로 낸다. 이을 수 없는 것은 없다.

## 2. 공통 틀

- 보기에서만 던지는 것이므로 **플러그인이 만든 창의 Paper 몸통을 지우면 안 된다.** `menu-listeners-and-sync-2026-12-23.md` 2장 나의 규칙("보기일 때 이식 스텁, 아니면 Paper 몸통")이
  먼저 들어가면 ①은 `.ports` 줄만 쓰면 된다. 그 전이면 지금처럼 줄에 `hand` 를 달고 손 조각에 `furnaceView$이름` 을 쓴다.
- 비공개 메서드는 서버 쪽을 `public` 으로 바꾸고 줄 왼쪽을 `#지문(서술자)` 로 쓴다. 석재 절단기의 `setupResultSlot` 은 패키지 전용이다.
- 모두 `PortGuards.onMenu` 를 지난다. 블록에 매인 창이므로 그 블록의 지역에서, 메뉴 잠금 안에서 돈다.
- 아이템 인자는 값으로 넘어간다. Paper 는 넘긴 객체를 고치지 않는다(다섯 창 모두 확인).

## 3. ① 줄만 잇기

| Paper | 서버 | Paper 와 같은가 |
|---|---|---|
| `StonecutterMenu#setupResultSlot()` | 같은 이름 | 같음. 결과 칸을 정하고 바뀐 것을 보낸다 |
| `GrindstoneMenu#createResult()` | 같은 이름 | 7장 나가 다르다 |
| `CartographyTableMenu#setupResultSlot(지도, 덧붙임, 지금 결과)` | 같은 이름 | 같음. 지도 자료가 없으면 아무 일도 안 한다 |
| `MerchantMenu#playTradeSound()` | 같은 이름(빈 몸통) | 같음. Paper 는 `playLocalSound` 를 부르는데 서버 월드에서 그 메서드는 빈 몸통이다. 서버 주석의 "주민이 생기면" 은 지운다 |
| `MerchantMenu#setOffers(목록)` | 없음, 손 빈 몸통 | 같음. Paper 는 상인의 `overrideOffers` 로 넘기는데 주민·떠돌이 상인·플러그인 상인 모두 빈 몸통이다. 거래를 바꾸려면 `getOffers()` 의 목록을 고친다 |

`setOffers` 를 "목록을 바꾼다"로 구현하면 Paper 와 달라진다.
`Merchant` 를 직접 구현한 플러그인 상인은 플러그인이 만든 창에서만 나오므로 여기에 오지 않는다.

## 4. ② 값 변환

### 석재 절단기 레시피
- **`getRecipes()`**: Paper 는 창이 쓰는 목록 객체를 그대로 준다. 플러그인이 `clear()`·`remove()` 를 하면 고를 수 있는 레시피가 바뀐다. 그래서 복사본이 아니라 **살아 있는 목록 보기**를 준다.
  보기 하나에 같은 객체다.
  - 읽기: 서버 `StonecutterMenu.recipeIds()`(새 메서드) → `RecipeManager#byKey`. 서버 레시피 표(`NmsRecipeManager`)가 같은 이름에 같은 `RecipeHolder` 를 주므로 Paper 처럼 객체가 같다.
    앞서 바꾼 결과를 이름 목록과 함께 기억해 두고, 이름 목록이 같으면 다시 만들지 않는다.
  - 쓰기: 새 이름 목록을 서버 `setRecipeIds` 로 넣는다. 서버 표에 없는 `RecipeHolder` 를 넣으면 까닭을 적어 거절한다. 고른 번호와 결과 칸은 건드리지 않는다(Paper 도 그렇다).
  - 창을 연 뒤 `/reload` 로 레시피가 사라지면 Paper 창은 옛 객체를 계속 쓴다. 기억해 둔 객체를 그 자리에 쓰고, 기억이 없으면 거절한다. 자리를 건너뛰면 고른 번호가 어긋난다.
- **`setupRecipeList(container, stack)`**: Paper 는 비었는지를 `stack` 으로, 레시피 찾기를 `container` 의 칸 0으로 한다. 손 몸통이
  `stack.isEmpty() ? 빈 아이템 : container.getItem(0)` 을 서버 한 인자 메서드에 넘긴다.

### 베틀 무늬
- **`getSelectablePatterns()`**: 서버 `selectablePatterns()`(이름 목록) → 무늬 레지스트리의 `Holder`. `NmsDataDrivenRegistries` 가 `banner_pattern` 을 이미 다룬다. 레지스트리의 `Holder` 는
  같은 객체라 Paper 처럼 `indexOf` 가 된다. Paper 가 주는 목록도 못 고치는 목록이므로 `List.copyOf` 로 준다.
- **`getSelectablePatterns(stack)`**: 서버의 같은 이름(공개로 바꿈). 순서는 태그 순서이고 서버가 이미 그 순서로 보낸다.
- **`setupResultSlot(holder)`**: `holder` 의 이름 → 서버 `setupResultSlot(이름)`. 레지스트리에 없는 무늬(직접 만든 `Holder`)는 거절한다. 서버 배너 값이 무늬를 이름으로만 든다.

### 마법 부여대
- **`getEnchantmentList(registryAccess, stack, slot, cost)`**: 서버 같은 이름(공개로 바꿈) → `EnchantmentInstance(Holder, level)` 목록. 몸통이 부를 때마다 씨앗을 새로 넣으므로 서버 난수기를
  써도 다음 결과가 바뀌지 않는다. 책일 때 하나를 빼는 난수도 서버 몸통에 있다. `registryAccess` 는 쓰지 않는다(서버 레지스트리 하나뿐이다).
  Paper 는 마지막에 고칠 수 있는 목록을 준다. `new ArrayList` 로 준다. 태그가 아예 없을 때만 Paper 는 못 고치는 빈 목록을 준다.

### 대장장이 작업대
- **`findSlotToQuickMoveTo(stack)`**: 서버 `firstFreeAccepting`(-1 = 없음) → `OptionalInt`. 7장 라를 같이 고친다.

## 5. ③ 칸 바뀜 알림

`registerUpdateListener(Runnable)` 은 화면용이지만 서버 창에서도 불린다. 이미 있던 것을 **갈아 끼운다**(쌓이지 않는다).

| 창 | 부르는 때(바이트코드) |
|---|---|
| 석재 절단기 | 재료 칸 컨테이너의 `setChanged` 마다, `slotsChanged` 가 끝난 뒤 |
| 베틀 | 재료 세 칸 컨테이너의 `setChanged` 마다 `slotsChanged` 뒤. **결과 칸 컨테이너의 `setChanged` 에서도** |

- 서버 두 창에 `private Runnable updateListener` 하나와 설정자를 둔다. 기본은 null 이고 있을 때만 부른다. 베틀의 결과 컨테이너는 지금 이름 없는 하위가 아니므로 `setChanged` 를 재정의한다.
- `null` 을 받으면 Paper 는 다음 칸 변화에서 NPE 가 난다. 서버 클릭 처리 안에서 나는 예외라 따라 하지 않고 등록할 때 바로 `NullPointerException` 을 던진다.
- 부르는 자리는 메뉴 잠금 안이다. 플러그인 코드가 던진 예외는 다른 창 갈고리와 같은 길로 간다.
- 결과 칸을 다시 넣는 알림은 끝없이 되풀이될 수 있다. Paper 도 같으므로 막지 않는다.

## 6. ④ 거래 목록

**`getOffers()`** 는 창의 상인에게 묻는다. 플러그인이 `menu.getOffers() == villager.getOffers()` 를 기대하므로 새 목록을 만들지 않는다.

1. 서버 창의 `trader()` 를 호환 쪽 값으로 바꾼다. `PluginMenuPort` 에 `Object merchant(Player owner, int id)` 를 더한다. 엔티티면 API 엔티티, 플러그인 상인이면 `CustomMerchant` 를 준다.
2. 엔티티면 그 NMS 손잡이의 `AbstractVillager#getOffers()`. 지금 있는 `NmsLinkedOffers` 목록이 그대로 나온다.
3. 플러그인 상인이면 그 상인에 묶인 목록 하나를 쓴다. `NmsLinkedOffers` 는 주인이 `Mob` 으로 박혀 있으므로, 주인 쪽 일 넷(읽기·쓰기·버리기·갈고리)을 작은 인터페이스로 빼고
   `CustomMerchant` 구현을 더한다. 읽기·쓰기는 `trades()`·`setTrades()` 로 된다. 목록은 상인마다 하나를 `CraftMerchantCustom` 에 둔다.
4. 플러그인이 목록을 고친 뒤 서버가 거래를 읽을 때 되써야 한다. 갈고리 `setOffersPull` 은 주민 쪽에만 있고 `PluginMerchant` 는 기본 빈 몸통이다. `PluginMerchant.offers()` 가 읽기 전에
   갈고리를 부르게 한다. 갈고리가 없으면 null 검사 하나다.

거래 도중 서버가 올린 사용 횟수는 다음에 목록을 읽을 때 따라온다. 플러그인이 예전에 꺼내 둔 `MerchantOffer` 객체는 따라오지 않는다. 주민 쪽에 이미 있는 한계와 같다.

**`moveFromInventoryToPaymentSlot(slot, cost)`**: 서버 메서드의 값 인자를 `Predicate<ItemStack>` 으로 바꾸고 지금 부르는 두 곳은 `cost::test` 를 넘긴다. 쓰지 않는 셋째 인자는 지운다.
호환 쪽은 NMS `ItemCost#test` 를 감싸 넘긴다. NMS 값을 서버 `ItemCost` 로 바꾸면 컴포넌트 조건의 일부만 걸린 값이 달라지므로 바꾸지 않는다. 고리 전체가 메뉴 잠금 한 번 안에서 돌아야
아이템이 늘거나 줄지 않으므로 호환 쪽에서 칸마다 옮기지 않는다. 칸 번호가 0·1이 아니면 거절한다(Paper 는 배열 밖 예외 또는 결과 칸 덮어쓰기).

## 7. ⑤ 읽다가 찾은 차이

**가. 레시피·무늬 고르기 이벤트 둘.** Paper 는 석재 절단기 버튼에서 `PlayerStonecutterRecipeSelectEvent`, 베틀 버튼에서 `PlayerLoomPatternSelectEvent` 를 낸다. Furnace 에는 두 이벤트 클래스가 없다
(`2026-12-18-missing-paper-events-1.md` 에 인벤토리 형이 없어 미뤘다고 적혀 있다). 규칙:
- 고른 번호를 먼저 창에 넣고 바뀜 표시를 지운다. 이벤트를 낸다. 취소면 창 전체를 다시 보내고 거짓을 돌려준다. **번호는 되돌리지 않는다.**
- 이벤트가 다른 레시피(무늬)를 주면 목록에서 같은 이름의 번호로 바꾼다. 목록에 없으면 석재 절단기는 처음 번호를
  그대로 쓰고, 베틀은 번호를 -1로 두고 **이벤트가 준 무늬로** 결과를 만든다.
- 취소가 아니면 창 전체를 다시 보낸 뒤 번호를 넣고 결과를 만든다.
- 낼 자리는 서버 `clickMenuButton` 이고, 듣는 플러그인이 없으면 지금 길 그대로다. 새 이벤트를 더하는 절차(기록 플러그인, 취소 규약 표)를 따른다.

**나. 숫돌 결과를 만들 때 창 전체 보내기.** Paper 는 결과를 정한 뒤 창 전체를 다시 보낸다. 클라이언트가 결과를 스스로 그려 보기 때문이다. 플러그인이 결과를 비우면 서버가 보기에 결과 칸은
빈 채 그대로라, 바뀐 것만 보내는 지금 길로는 **클라이언트에 없는 결과가 남아 보인다.** 플러그인 이벤트가 결과를 바꿨을 때만이 아니라 늘 보내는 것이 Paper 와 같다. 패킷은 숫돌 칸이 바뀔 때마다 하나다.
모루도 같다. Paper 는 결과를 다 정한 끝에서 창 전체를 보내고, 서버 `AnvilMenu` 에는 그 줄이 없다. 둘을 같이 고친다.

**다. `slotsChanged` 의 인자.** 서버 베틀은 넘어온 컨테이너가 제 재료 칸이 아니면 아무 일도 안 한다. Paper 는 인자를 보지 않는다. 플러그인이 `menu.slotsChanged(아무 컨테이너)` 로 결과를 다시 만들게
하는 흔한 쓰임이 안 듣는다. 베틀의 검사를 지운다.

**라. 대장장이 작업대의 빠른 옮기기.** Paper 는 레시피마다 "이 아이템이 맞는 **첫** 자리" 하나만 보고 그 칸이 비었는지 본다. 서버는 첫 자리가 차 있으면 같은 레시피의 다음 자리도 본다.
한 아이템이 거푸집이면서 재료인 데이터 팩 레시피에서 갈린다. 맞는 자리를 찾으면 비었든 아니든 다음 레시피로 넘어가게 고친다. 바닐라 레시피에서는 차이가 없다.

## 8. 속도

창 안쪽 메서드라 매 틱 도는 길에 닿지 않는다. 더해지는 것은 칸이 바뀔 때의 null 검사 하나(③), 거래 목록을 읽을 때의 null 검사 하나(④)다. 7장 나는 숫돌 칸이 바뀔 때 창 내용 패킷 하나다.

## 9. 시험

`fullShellsTest` 의 probe(서버가 연 창은 블록을 눌러 연다)로 부르고, 같은 시험 플러그인을 `tools/plugin-compare` 로 Paper 와 Furnace 에서 돌려 콘솔 줄을 견준다.
비공개 메서드는 시험 플러그인이 반사로 부른다.

| 시험 | 볼 것 |
|---|---|
| 돌 놓은 석재 절단기의 `getRecipes()` | 레시피 이름과 순서가 Paper 와 같고, 원소가 `RecipeManager#byKey` 와 같은 객체 |
| 목록에서 하나 지우고 버튼 누르기 | 지운 뒤의 번호로 결과가 나온다 |
| 무늬 아이템 없이·있이 베틀의 두 `getSelectablePatterns` | 이름·순서가 같다 |
| 알림 등록 뒤 재료 놓기·결과 꺼내기·다시 등록 | 부른 횟수가 Paper 와 같고(베틀 결과 칸 포함), 앞 알림은 안 불린다 |
| 주민과 플러그인 상인 창의 `getOffers()` | 상인의 목록과 같은 객체. 결과 아이템을 고치고 거래하면 고친 것이 나온다 |
| `setOffers(새 목록)` | 아무것도 안 바뀐다 |
| 지불 칸으로 옮기기: 조건이 일부만 걸린 값, 가득 찬 칸 | 아이템 합계가 그대로 |
| 마법 부여대 `getEnchantmentList` 세 칸 | 같은 씨앗에서 Paper 와 같은 목록. 부른 뒤에도 창의 단서가 같다 |
| 같은 메서드를 플러그인이 만든 창에서 | 지금처럼 Paper 몸통이 돈다(퇴행 없음) |

서버 시험: 숫돌 결과를 비우는 이벤트 뒤 창 내용 패킷, 대장장이 작업대의 두 자리에 맞는 레시피, 베틀 `slotsChanged` 에 다른 컨테이너.
