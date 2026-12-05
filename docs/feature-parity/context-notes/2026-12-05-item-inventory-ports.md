# 아이템·인벤토리 이식 줄 — 막힌 곳 분석 (2026-12-05)

G4 영역 4 짝 목록(265줄)을 줄마다 서버 메서드 서명으로 훑은 결과:

- **지금 kind 만으로 되는 줄**: 받는 쪽이 없고 원시형만 받는 정적 메서드. `AnvilMenu.calculateIncreasedRepairCost`(이미 있음)와 이번에 더한 `AbstractContainerMenu.getQuickcraftType/Header/Mask`(서버 몸통 `>>2&3`, `&3`, `header&3 | (type&3)<<2` = 바닐라 비트 식). 그 밖에 이런 정적 줄은 없다.
- **원시형만 받는 인스턴스 줄(약 60개)**: `CrafterMenu.isPowered`·`BeaconMenu.setData`·`MerchantOffer` 읽기·쓰기 24개·`Enchantment` 숫자 읽기 5개 등. 받는 쪽 객체가 아직 서버 객체와 이어지지 않아 못 연다.
  - 메뉴 받는 쪽: 서버가 연 창은 `NmsMenus.View` 하나(`AbstractContainerMenu` 직접 상속)라 `instanceof BeaconMenu` 가 거짓이고, 플러그인이 만든 창은 서버 창이 아니다 → 설계 P2b(클래스별 거울·`menu` 검사)와 P2c(플러그인 창)가 먼저다.
  - `MerchantOffer`·`Enchantment`: 호환 쪽 shim 이 거의 없다(`Enchantment` 는 이름만 든 껍데기, `MerchantOffer` 는 껍데기 생성 전). 데이터 팩으로 바뀌는 값이라 "이름으로 서버 등록부에서 찾는" 값 kind 가 필요.
- **ItemStack·Player·Container 를 받는 줄(나머지 약 190개)**: 아이템 값 변환(V1/V3)·`MenuPlayer`·컨테이너 kind 가 필요 — P2b.
- 결론: 이 영역의 큰 몫은 P2b(메뉴 거울 + player/item/container kind) 뒤에 한꺼번에 생성할 수 있다. 줄 생성 도구는 그때 이 짝 목록에서 서명 모양이 같은 것끼리 묶어 만든다.

## 창 거울(종류 클래스 객체) — 12-05
- 서버가 연 창의 보기는 이제 종류 표(`shimspec/kind-menus-1.21.1.txt`, M 줄 — 바닐라 MenuType 등록 순서·생성자 참조에서 옮김)의 바닐라 창 클래스(ChestMenu·AnvilMenu …)의 객체다. `NmsMenus.view` 가 `NmsKinds.create(클래스, …, new Mirror(…))` 로 만들고, `AbstractContainerMenu(ShimCtor)` 가 표지의 Mirror 를 받아 번호·종류·칸을 채운다. 거울 동작(getCarried·getStateId·getBukkitView 등)은 손 shim 의 AbstractContainerMenu 가 쥔다.
- 표에 없는 창은 예전 `View`(일반 창)로 남는다. 레시피 책 창 4종(crafting·furnace·blast_furnace·smoker)은 RecipeBookMenu#recipeMatches 가 형식 변수라 생성기가 던지는 몸통을 못 만든다 — 빠짐(손 몸통 필요).
- 손 shim 의 stillValid·quickMoveStack 은 추상이 아니라 던지는 몸통(생성기가 손 shim 상위의 추상 메서드를 모른다).
- 다음: 종류별 이식 줄은 서버에 ChestMenu 같은 클래스가 없어 `PortKinds.menu(…)` 로는 안 된다 — 바닐라 몸통을 채움(fill)으로 넣어야 한다(getRowCount 는 칸 수에서 (칸-36)/9).

## 레시피 책 창 4종·화로 getter — 12-05
- RecipeBookMenu#recipeMatches 를 추상에서 던지는 몸통(조각 RecipeBookMenu.java)으로 바꿔 crafting·furnace·blast_furnace·smoker 가 M 표에 들어갔다(25종 전부). 시험 NmsMenuKindsTest.
- 화로(isLit·getBurnProgress·getLitProgress)는 서버 창에 바닐라 몸통을 채워 줄로 연결.
- 초안(PR 738 의 item 인자가 병합되면 넣는다): AbstractContainerMenu#setItem(IILItemStack;)V, AbstractFurnaceMenu#isFuel, EnchantmentHelper 정적 6줄(ItemStack·ServerLevel 인자), ElytraItem#isFlyEnabled, ItemStack#hashItemAndComponents, MapItem#lockMap. AnvilMenu·SmithingMenu#isValidBlock 은 블록 상태 인자.
- shouldMoveToInventory 는 RecipeBookMenu(명세 추상)가 가진 멤버라 하위 껍데기에 줄이 안 붙는다("line not used") — RecipeBookMenu 줄로 클래스별 값을 가르는 방법이 필요해 뒤로 미뤘다. 교훈: 줄을 넣으면 port-check 말고 :furnace-compat-paper:generateFullShells 도 로컬에서 돌려 "line not used" 를 먼저 잡는다.
- 플레이어 인자 줄(PR 777 뒤): removed·clickMenuButton·onTake·mayPickup 넣음. stillValid·quickMoveStack 은 손 shim AbstractContainerMenu 가 던지는 몸통을 가져 하위 껍데기에 줄이 안 붙는다("line not used") — 25종 전부에 줄을 두려면 손 shim 을 추상으로 되돌리고 줄을 넣어야 한다(뒤로). Horse·상자 계열 removed 는 서버 짝 없음.
