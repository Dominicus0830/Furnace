+++
title = "아이템·레시피·전리품"
description = "ItemStack 과 데이터 컴포넌트, 저장 형식, 인벤토리, 제작·양조 레시피, 전리품 표, 발전 과제."
+++

## ItemStack

`ItemStack` 은 불변 값입니다. 종류(`minecraft:diamond_sword`), 개수, 그리고 기본값과 다른 **데이터 컴포넌트**만 가지고 있습니다. 값을 바꾸는 메서드는 원본을 수정하지 않고 항상 새 `ItemStack` 을 돌려줍니다.

```java
import java.util.List;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.api.item.ItemEnchantments;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.item.Rarity;
import org.domi.furnace.api.item.Unbreakable;
import org.domi.furnace.api.persistence.PersistentDataType;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextDecoration;

public final class Swords {

    static ItemStack legendary() {
        return ItemStack.of("minecraft:netherite_sword")
                .with(ItemComponents.CUSTOM_NAME, Text.text("새벽의 검", NamedTextColor.GOLD).decorate(TextDecoration.BOLD))
                .with(ItemComponents.LORE, List.of(Text.text("어둠 속에서 빛난다", NamedTextColor.GRAY)))
                .with(ItemComponents.ENCHANTMENTS, ItemEnchantments.EMPTY.with("minecraft:sharpness", 5))
                .with(ItemComponents.RARITY, Rarity.EPIC)
                .with(ItemComponents.UNBREAKABLE, Unbreakable.DEFAULT)
                // 플러그인이 직접 정한 값. 아이템과 함께 저장되고 복사된다
                .withPersistentData(pdc -> pdc.set("swords:id", PersistentDataType.STRING, "dawn"));
    }

    static boolean isDawn(ItemStack stack) {
        return "dawn".equals(stack.persistentData().get("swords:id", PersistentDataType.STRING));
    }
}
```

- `ItemComponents` 에는 이름·로어·희귀도·최대 개수·내구도·수리 비용·모델 데이터·마법 부여·염색·속성 수정자·툴팁 숨기기·불에 타지 않음 등 타입이 지정된 키가 준비되어 있습니다.
- 목록에 없는 컴포넌트는 `withComponent(id, snbt)` 에 SNBT 문자열을 그대로 넘겨 설정합니다.
- `isSimilar(other)` 는 개수를 제외하고 같은 아이템인지 비교합니다. `damage()` 는 소모된 내구도입니다.
- 마법 부여 이름과 컴포넌트 이름은 바닐라 키를 그대로 사용하며, 마인크래프트 버전이 바뀌어도 달라지지 않습니다.

## 아이템 저장과 옮기기

`ItemStack` 은 DB 에 저장하거나 다른 서버와 주고받을 수 있습니다. 세 형식 모두 버전 번호를 함께 담으므로, 나중에 새 버전 서버에서 읽어도 데이터 픽서가 알맞게 올려 줍니다. `toBytes` 는 Paper 의 `serializeAsBytes` 와 같은 바이트입니다.

```java
import java.util.Map;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;

public final class ItemCodec {

    static byte[] forDatabase(ItemStack stack) {
        return stack.toBytes();                 // ItemStack.fromBytes(bytes) 로 되돌린다
    }

    static NbtCompound forFile(ItemStack stack) {
        return stack.toNbt();                   // ItemStack.fromNbt(tag)
    }

    static Map<String, Object> forWeb(ItemStack stack) {
        return stack.toJson();                  // Gson 등으로 바로 직렬화. ItemStack.fromJson(map)
    }
}
```

빈 스택(`ItemStack.EMPTY`)은 저장 형식으로 만들 수 없습니다.

## 새 아이템 만들기

아이템 종류를 새로 등록하거나 아이템에 동작(사용·공격·틱)을 붙이는 방법은 [사용자 아이템·블록·엔티티](api:custom-content)에서 설명합니다.

## 인벤토리

`Inventory` 는 실제 인벤토리와 연결된 핸들입니다. 읽기와 쓰기는 모두 인벤토리를 소유한 스레드에서 실행되고 결과를 future 로 돌려주므로, 어느 스레드에서든 호출할 수 있습니다.

```java
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

public final class StarterKit extends FurnacePlugin {

    void give(Player player) {
        var inv = player.inventory();
        // 플레이어 슬롯 번호: 0..8 핫바, 9..35 메인 인벤토리, 36..39 신발·바지·갑옷·투구, 40 왼손
        inv.set(0, ItemStack.of("minecraft:stone_sword"));
        inv.set(1, new ItemStack("minecraft:bread", 16));
        inv.contents().thenAccept(all -> {
            long empty = all.stream().filter(ItemStack::isEmpty).count();
            player.sendMessage(Text.text("빈 슬롯 " + empty + "개"));
        });
    }
}
```

- 상자·화로 같은 블록의 인벤토리는 `world.inventoryAt(pos)` 로, 엔티티(상자를 실은 당나귀, 호퍼 달린 광산 수레 등)의 인벤토리는 `entity.container()` 로 얻습니다.
- 인벤토리 이벤트(`InventoryClickEvent`·`InventoryOpenEvent`·`InventoryCloseEvent`·`InventoryMoveItemEvent`·`CraftItemEvent`·`PrepareItemCraftEvent`·`PrepareAnvilEvent`·`EnchantItemEvent`·`FurnaceSmeltEvent`·`BrewEvent` 등)는 이벤트가 일어난 시점의 내용을 `InventorySnapshot` 으로 전달합니다.
- 플러그인이 직접 인벤토리 화면을 만들 때는 [메뉴](api:menus)를 사용합니다.

## 레시피

`server().recipes()` 는 데이터 팩 레시피와 플러그인 레시피를 하나의 목록으로 관리합니다. 제작대, 2×2 제작, 제작기, 화로류, 석재 절단기, 대장장이 작업대가 모두 이 목록을 참조하므로, 레시피를 등록하면 모든 제작 장소에 바로 적용됩니다.

```java
import java.util.List;
import java.util.Map;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.recipe.Recipe;
import org.domi.furnace.api.recipe.RecipeChoice;

public final class ExtraRecipes extends FurnacePlugin {

    @Override
    public void onEnable() {
        var recipes = server().recipes();
        // 모양 있는 제작: 막대 둘 + 아무 원목 → 횃불 16개
        recipes.register(this, "extra:log_torches", new Recipe.Shaped(
                List.of("L", "S", "S"),
                Map.of('L', RecipeChoice.tag("minecraft:logs"), 'S', RecipeChoice.item("minecraft:stick")),
                new ItemStack("minecraft:torch", 16)));
        // 화로: 썩은 살점 → 가죽
        recipes.register(this, "extra:leather", new Recipe.Cooking(Recipe.CookingKind.SMELTING,
                RecipeChoice.item("minecraft:rotten_flesh"), ItemStack.of("minecraft:leather"), 0.1f));
        // 바닐라 레시피 비활성화(restore 로 되돌릴 수 있다)
        recipes.remove("minecraft:tnt");
    }
}
```

- 레시피 종류는 `Shaped`·`Shapeless`·`Cooking`(화로·용광로·훈연기·모닥불)·`Stonecutting`·`SmithingTransform` 입니다.
- 재료는 `RecipeChoice.item(...)`·`tag(...)` 로 지정합니다. `tag` 는 태그에 속한 아이템이라면 무엇이든 재료로 인정합니다.
- 플러그인 레시피는 해당 플러그인이 비활성화되면 함께 제거되고, `/reload` 후에도 유지됩니다.
- 제거한 바닐라 레시피는 `/reload` 후에도 제거된 상태로 유지되며, `restore(key)` 로 되돌릴 수 있습니다.
- 플레이어의 레시피 책에 레시피를 추가하거나 빼려면 `player.discoverRecipes(keys)`·`undiscoverRecipes(keys)` 를 사용합니다.

## 재료를 더 정확히 고르기

`RecipeChoice` 는 아이템·태그 외에도 다음을 지원합니다.

| 만드는 방법 | 맞는 재료 |
|---|---|
| `new RecipeChoice.Any(List.of(...))` | 여러 갈래 중 하나(대장장이 작업대의 비워 둘 수 있는 칸) |
| `new RecipeChoice.Exact(List.of(stack))` | 종류와 컴포넌트가 모두 같은 아이템(개수 무시) |
| `RecipeChoice.matching(base, 조건)` | `base` 중에서 조건을 통과한 아이템(예: 특정 영속 데이터를 가진 것) |

`Matching` 의 조건 함수는 제작·화로가 도는 region 스레드에서 불리므로 상태를 바꾸면 안 됩니다. 레시피 책의 표시와 자동 채우기는 `base` 로 판단합니다.

## 제작 결과 미리 계산하기

`recipes().findCrafting(grid)` 는 3×3 칸 9개(모자라면 빈 칸)에 맞는 레시피와 결과, 남는 아이템(빈 양동이 등)을 돌려줍니다. `canCook(kind, item)`·`cookingTime(kind, item)` 은 화로류가 그 아이템을 구울 수 있는지 확인합니다. 이 밖에 `keys()`·`get(key)` 로 목록을 읽고, `registerPermanent(key, recipe)` 는 플러그인이 꺼져도 남는 레시피를 등록합니다.

## 양조 레시피

`server().brewing()` 은 양조대의 레시피를 더하고 뺍니다. 나중에 등록한 레시피가 먼저 맞춰지고 바닐라 레시피보다도 앞섭니다.

```java
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.recipe.BrewingMix;

public final class Brews extends FurnacePlugin {

    @Override
    public void onEnable() {
        // 병 칸: 물약, 위 칸의 재료: 슬라임 볼 → 결과: 투척용 물약
        server().brewing().register(this, "slime_brew",
                BrewingMix.of("minecraft:potion", "minecraft:slime_ball",
                        ItemStack.of("minecraft:splash_potion")));
    }
}
```

종류만이 아니라 컴포넌트까지 보려면 `new BrewingMix(병 조건, 재료 조건, 결과)` 로 술어를 직접 지정합니다. 키는 `플러그인:이름` 이고, `unregister(plugin, name)` 으로 지웁니다.

## 전리품 표

`server().lootTables()` 는 데이터 팩의 전리품 표를 직접 굴리거나 상자를 채웁니다. 위치 칸의 청크를 가진 region 스레드에서 호출하세요. 다른 스레드에서 부르면 위치·바이옴을 보는 조건은 거짓으로 처리됩니다.

```java
import java.util.List;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.loot.LootContext;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class Treasure extends FurnacePlugin {

    void open(Player player) {
        // 플레이어가 있는 region 스레드에서 호출한다
        List<ItemStack> items = server().lootTables().roll("minecraft:chests/end_city_treasure",
                LootContext.at(player.location()).luck(2));
        for (int i = 0; i < items.size() && i < 9; i++) {
            player.inventory().set(i, items.get(i));
        }
    }
}
```

- `roll(table, context, seed)` 는 같은 씨앗이면 같은 결과를 냅니다. `fill(...)` 은 상자 내용물을 바닐라의 난수 순서대로 채웁니다.
- `register(plugin, table, json)` 은 표를 새로 만들거나 덮어쓰며, 몹 드롭·상자·`/loot` 처럼 그 표를 쓰는 모든 곳에 적용됩니다.
- `modify(plugin, table, json -> …)` 은 기존 표의 JSON 을 고칩니다. `/reload` 때마다 다시 적용되고, `unregister` 로 되돌립니다.

## 발전 과제

`server().advancements()` 는 발전 과제 목록·트리와 플레이어별 진행을 다룹니다. `load(key, json)` 은 발전 과제 JSON 을 더합니다(월드 데이터 팩 폴더에 저장되며 `deleteFile(key)` 로 파일을 지웁니다).

```java
import org.domi.furnace.api.advancement.Advancements;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

public final class Progress extends FurnacePlugin {

    void show(Player player) {
        Advancements.Progress progress = server().advancements().progress(player, "minecraft:story/mine_stone");
        if (progress == null) return;                       // 과제가 없거나 아직 접속 처리 전
        player.sendMessage(Text.text(progress.isDone()
                ? "완료" : "남은 조건: " + progress.remainingCriteria()));
    }

    void grant(Player player) {
        Advancements.Progress progress = server().advancements().progress(player, "minecraft:story/root");
        if (progress != null) progress.remainingCriteria().forEach(progress::award);
    }
}
```

`keys()`·`get(key)`·`children(key)`·`root(key)` 로 목록과 트리를 읽고, `Info.display()` 에서 제목·설명·아이콘·프레임을 읽습니다.

## 컴포넌트를 직접 다루기

`ItemStack` 의 편의 메서드에 없는 컴포넌트는 키(`ItemComponent`)로 읽고 씁니다. 상수는 `ItemComponents` 에 있고, 목록에 없는 컴포넌트는 `raw(id)` 로 만듭니다. 값은 게임 버전과 무관한 API 타입이며, 저장 형식 변환은 서버가 맡습니다.

- `ItemComponentPatch` 는 기본값에서 바뀐 컴포넌트와 지운 컴포넌트를 SNBT 로 담은 묶음입니다. 아이템 없이 따로 보관하고 옮길 수 있습니다.
- `DyedColor`(염색 색)·`Marker`(있고 없음만 뜻하는 컴포넌트) 같은 값 형식이 있습니다.
- 레시피 북에서 묶이는 갈래는 `RecipeCategory` 입니다.
- 마법 부여대의 제안 하나는 `EnchantmentOffer`(단서 마법부여, 레벨, 비용)입니다.

## 관련 레퍼런스

- [아이템](ref:item) — `ItemStack`·`ItemComponents`·`ItemEnchantments`·`AttributeModifiers`
- [인벤토리](ref:inventory) — `Inventory`·`InventorySnapshot`
- [레시피](ref:recipe) — `RecipeRegistry`·`Recipe`·`RecipeChoice`·`BrewingRecipes`
- [전리품](ref:loot) — `LootTables`·`LootContext`
- [발전 과제](ref:advancement) — `Advancements`
