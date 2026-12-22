+++
title = "메뉴"
description = "상자 모양 GUI, 클릭 처리, 보관함 메뉴, 제목 바꾸기, 바닐라 작업 창, 상인 거래 창."
+++

`Menu` 는 상자·발사기·깔때기 모양의 화면에 아이템을 배치하고 슬롯마다 클릭 핸들러를 지정할 수 있는 GUI 입니다. 플레이어의 실제 인벤토리나 블록과는 별개이므로, 클릭을 막는 코드나 가짜 상자 블록이 필요하지 않습니다.

## 만들고 열기

```java
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.menu.Menu;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;

public final class ShopMenu extends FurnacePlugin {

    private Menu shop;

    @Override
    public void onEnable() {
        var diamond = ItemStack.of("minecraft:diamond")
                .with(ItemComponents.CUSTOM_NAME, Text.text("다이아몬드 · 100원", NamedTextColor.AQUA));
        shop = Menu.chest(Text.text("상점"), 3)
                .fillEmpty(ItemStack.of("minecraft:gray_stained_glass_pane"))
                .button(13, diamond, click -> {
                    click.player().sendMessage(Text.text("구매했습니다"));
                    click.close();
                })
                .onClose(p -> p.sendMessage(Text.text("또 오세요")));
    }

    void open(Player player) {
        player.openMenu(shop);
    }
}
```

- 모양은 `Menu.chest(title, rows)`(1~6줄) 또는 `Menu.of(MenuType.DISPENSER|HOPPER, title)` 로 정합니다. 화면 아래쪽에는 항상 플레이어 인벤토리가 표시됩니다.
- 구성하기: `set(slot, item)`·`fillEmpty(item)`·`border(item)`·`clear(...)`.
- 하나의 `Menu` 를 여러 사람이 열면 모두 같은 내용을 봅니다. 내용을 바꾸면 보고 있는 화면에도 즉시 반영됩니다.
- 메뉴는 어느 스레드에서든 만들고 수정할 수 있습니다.
- 핸들러는 해당 플레이어의 연결 스레드에서 호출됩니다. 월드를 다루는 작업은 스케줄러로 넘기세요([스레드와 스케줄러](api:threading)).

## 클릭

메뉴 안의 클릭은 기본적으로 **취소**됩니다. 아이템을 꺼내거나 넣을 수 없습니다.

| `MenuClick` | 의미 |
|---|---|
| `player()`·`slot()`·`inMenu()`·`isOutside()` | 누가 어느 슬롯을 눌렀는지 알려 줍니다. 아래쪽 플레이어 인벤토리를 눌렀다면 `inMenu()` 가 `false` 입니다 |
| `kind()` | `LEFT`·`RIGHT`·`SHIFT_LEFT`·`SHIFT_RIGHT`·`MIDDLE`·`NUMBER_KEY`·`SWAP_OFFHAND`·`DROP`·`DOUBLE_CLICK`·`DRAG` 등 |
| `clicked()`·`cursor()` | 클릭한 슬롯의 아이템, 커서에 들고 있는 아이템 |
| `allow()`·`deny()` | 바닐라처럼 아이템 이동을 허용 / 다시 막기 |
| `close()` | 메뉴 닫기 |

슬롯별로는 `button(slot, item, handler)`·`onClick(slot, handler)` 를, 메뉴 전체에는 `onClick(handler)` 를 지정합니다. 메뉴가 열릴 때와 닫힐 때는 각각 `onOpen`·`onClose` 로 처리합니다.

## 보관함 메뉴

`storage(true)` 로 만든 메뉴는 상자처럼 동작합니다(Bukkit 의 `createInventory` 와 같습니다). 허용된 클릭이 메뉴의 슬롯을 실제로 바꾸고, 메뉴를 보는 사람 모두가 같은 슬롯을 공유합니다.

클릭은 한 번에 하나씩 처리되므로, 두 사람이 같은 아이템을 동시에 꺼내서 복제되는 일은 없습니다.

```java
import org.domi.furnace.api.menu.Menu;
import org.domi.furnace.api.text.Text;

public final class TeamChest {

    static final Menu SHARED = Menu.chest(Text.text("팀 상자"), 6)
            .storage(true)
            .onClick(click -> click.allow());     // 모든 클릭을 상자처럼 허용
}
```

## 제목 바꾸기

- `menu.setTitle(text)`: 메뉴를 보고 있는 모든 사람의 제목을 바꿉니다. 같은 창을 다시 전송하므로 화면이 닫히지 않습니다.
- `player.retitleMenu(text)`: 한 사람의 창 제목만 바꿉니다(Paper 의 `InventoryView#setTitle` 과 같습니다). 창을 닫으면 바꾼 제목은 원래대로 돌아갑니다.

## 바닐라 작업 창 열기

제작대·모루 같은 바닐라 작업 창은 `player.openBlockMenu(kind, x, y, z, force)` 로 엽니다. `force` 가 `false` 이면 그 칸에 실제 블록이 있어야 열립니다. `FURNACE`·`BREWING_STAND` 같은 창은 블록 없이 서버가 임시 블록 엔티티를 붙여 엽니다.

```java
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.menu.BlockMenu;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

public final class PortableTools extends FurnacePlugin {

    void anvil(Player player) {
        var at = player.location().blockPos();
        player.openBlockMenu(BlockMenu.ANVIL, at.x(), at.y(), at.z(), true, Text.text("휴대용 모루"));
    }
}
```

| `BlockMenu` 값 | |
|---|---|
| 블록에 매인 창 | `CRAFTING_TABLE`·`ANVIL`·`LOOM`·`GRINDSTONE`·`STONECUTTER`·`CARTOGRAPHY_TABLE`·`SMITHING_TABLE`·`ENCHANTING_TABLE` |
| 블록 없이 여는 창 | `FURNACE`·`BLAST_FURNACE`·`SMOKER`·`BREWING_STAND`·`BEACON`·`LECTERN`·`CRAFTER` |

## 상인 거래 창

엔티티 없이 거래 목록만 가진 상인을 만들 수 있습니다. 실제 주민·떠돌이 상인의 거래 목록도 바꿀 수 있습니다.

```java
import java.util.List;
import org.domi.furnace.api.entity.CustomMerchant;
import org.domi.furnace.api.entity.MerchantRecipe;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

public final class Trader extends FurnacePlugin {

    void open(Player player) {
        CustomMerchant merchant = server().createMerchant(Text.text("여행 상인"));
        merchant.setTrades(List.of(MerchantRecipe.of(
                new ItemStack("minecraft:emerald", 4), ItemStack.EMPTY,
                ItemStack.of("minecraft:saddle"), 3)));      // 최대 3번
        player.openMerchant(merchant, false);                 // 다른 사람이 거래 중이면 열지 않는다
    }
}
```

`player.openEnderChest(owner)` 는 다른 플레이어의 엔더 상자를, `player.openBook(book)` 은 서명된 책 아이템의 화면을 엽니다.

거래 창의 상대와 진행 상태는 `MerchantLink` 로 볼 수 있습니다. 상대가 실제 주민이면 `entity`, 플러그인 상인이면 `custom` 중 하나만 있습니다.

## 관련 레퍼런스

- [메뉴](ref:menu) — `Menu`·`MenuClick`·`MenuType`·`ClickKind`
