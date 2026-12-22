+++
title = "사용자 아이템·블록·엔티티"
description = "새 아이템·블록·엔티티 종류 등록, 아이템 동작, 마법부여 효과, 발사기 동작, 바닐라 블록에 코드 걸기."
+++

Furnace 는 서버를 수정하지 않고 새 아이템·블록·엔티티 종류를 만드는 API 를 제공합니다. 세 가지 모두 **바닐라 것을 바탕으로** 삼습니다. 클라이언트는 바닐라 그대로이므로 모드를 설치할 필요가 없고, 겉모양은 자원 팩으로 바꿉니다.

| 만드는 것 | 등록하는 곳 | 바탕 |
|---|---|---|
| 아이템 | `server().customItems()` | 바닐라 아이템(예: `minecraft:stick`) |
| 블록 | `server().customBlocks()` | 바닐라 블록 상태(예: 특정 노트 블록 상태) |
| 엔티티 | `server().customEntities()` | 바닐라 엔티티 종류(예: `minecraft:zombie`) |

등록은 플러그인 이름으로 묶입니다. 키는 `이름공간:이름` 이고, 플러그인이 비활성화되면 등록이 해제됩니다. 이미 만든 아이템·블록·엔티티의 데이터는 남아 있다가, 같은 키를 다시 등록하면 동작이 다시 붙습니다.

## 사용자 아이템

이름·모델 번호·최대 개수·동작을 한 번에 등록합니다. 등록한 아이템은 `/give @s 플러그인:이름` 으로도 받을 수 있습니다.

```java
import org.domi.furnace.api.audience.Sound;
import org.domi.furnace.api.item.ItemBehavior;
import org.domi.furnace.api.item.ItemUseContext;
import org.domi.furnace.api.item.ItemUseResult;
import org.domi.furnace.api.item.custom.CustomItemSpec;
import org.domi.furnace.api.item.custom.CustomItemType;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;

public final class WandPlugin extends FurnacePlugin {

    private CustomItemType wand;

    @Override
    public void onEnable() {
        wand = server().customItems().register(this, "wand",
                CustomItemSpec.of("minecraft:stick")
                        .name(Text.text("번개 지팡이", NamedTextColor.AQUA))
                        .lore(Text.text("허공에 대고 쓰면 소리가 납니다", NamedTextColor.GRAY))
                        .model(1001)          // 자원 팩이 이 번호에 그림을 붙인다
                        .maxStackSize(1),
                new ItemBehavior() {
                    @Override
                    public ItemUseResult use(ItemUseContext ctx) {
                        ctx.player().playSound(Sound.sound("minecraft:entity.lightning_bolt.thunder", Sound.Source.PLAYER));
                        return ItemUseResult.SUCCESS;     // PASS 면 바탕 아이템의 바닐라 동작이 이어진다
                    }
                });
    }
}
```

- `server().customItems().typeOf(stack)` 으로 스택이 어느 종류인지, `type.is(stack)` 으로 특정 종류인지 확인합니다. 이름을 모루로 바꾸거나 내구도가 닳아도 같은 종류로 인식합니다.
- `type.stack(amount)` 로 스택을 만듭니다. `Structures`·`Inventory` 등 일반 `ItemStack` 을 받는 모든 곳에 넣을 수 있습니다.
- 조합·연료 같은 바닐라 쓰임은 바탕 아이템 것이 그대로 적용됩니다. 그런 쓰임이 없어야 하면 쓰임이 적은 아이템을 바탕으로 고르세요.
- `CustomItemSpec` 은 그 밖에 `maxDamage`(내구도), `rarity`, `glint`(반짝임), `with`/`without`(임의의 데이터 컴포넌트)를 지원합니다.

## 아이템 동작

`ItemBehavior` 는 아이템에 일어나는 일에 코드를 붙입니다. 사용자 아이템을 등록할 때 함께 넘기거나, `server().itemBehaviors().register(plugin, 키, 동작)` 으로 바닐라 아이템 종류에도 걸 수 있습니다. 한 키에는 동작 하나만 걸리며, 마지막에 등록한 것이 이깁니다.

| 메서드 | 언제 불리나 |
|---|---|
| `use` | 허공에 오른쪽 클릭 |
| `useOn` | 블록에 오른쪽 클릭(문·상자처럼 블록이 먼저 반응하면 불리지 않습니다) |
| `useOnEntity` | 엔티티에 오른쪽 클릭 |
| `useTick`·`releaseUsing`·`finishUsing`·`cancelUsing` | 누르고 있는 동작(`ctx.startUsing(틱)` 으로 시작) |
| `hurtEnemy` | 근접 공격으로 생물을 맞힌 뒤 |
| `mineBlock` | 이 아이템으로 블록을 캔 뒤 |
| `inventoryTick` | 인벤토리에 있는 동안 매 틱 |

`ItemUseResult` 가 `PASS` 이면 바닐라 동작(먹기·활 쏘기·블록 놓기 등)이 이어지고, 그 밖의 값이면 바닐라 동작을 건너뜁니다. 활처럼 눌러서 모으는 아이템은 다음과 같이 만듭니다.

```java
import org.domi.furnace.api.item.ItemBehavior;
import org.domi.furnace.api.item.ItemUseContext;
import org.domi.furnace.api.item.ItemUseResult;
import org.domi.furnace.api.item.ItemUsingContext;
import org.domi.furnace.api.text.Text;

public final class ChargeBehavior implements ItemBehavior {

    @Override
    public ItemUseResult use(ItemUseContext ctx) {
        ctx.startUsing(60);                 // 3초 동안 누를 수 있다
        return ItemUseResult.CONSUME;
    }

    @Override
    public void releaseUsing(ItemUsingContext ctx) {
        ctx.player().sendActionBar(Text.text("충전 " + Math.round(ctx.bowPower() * 100) + "%"));
    }

    @Override
    public void finishUsing(ItemUsingContext ctx) {
        ctx.player().sendActionBar(Text.text("가득 찼습니다"));
    }
}
```

바닐라 아이템에 동작을 걸 때는 `itemBehaviors().tag(stack, "plugin:key")` 로 특정 스택에만 키를 달고, 그 키에 동작을 등록하면 됩니다. 겉모양(이름·모델)은 그대로이고 동작만 바뀝니다. `keyOf(stack)` 으로 키를 읽습니다.

## 마법부여에 효과 걸기

`server().enchantmentBehaviors()` 는 마법부여에 코드 효과를 붙입니다. 바닐라 동작(데이터 팩 효과 포함)은 그대로 적용됩니다. 새 마법부여 자체는 부트스트랩에서 만듭니다([레지스트리와 데이터 팩](api:registries)).

```java
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.EnchantmentBehavior;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

public final class MarkPlugin extends FurnacePlugin {

    @Override
    public void onEnable() {
        server().enchantmentBehaviors().register(this, "minecraft:sharpness", new EnchantmentBehavior() {
            @Override
            public void onAttack(Player attacker, Entity target, ItemStack weapon, int level) {
                attacker.sendActionBar(Text.text("날카로움 " + level + "!"));
            }
        });
    }
}
```

`onAttack` 외에 `onMine`(블록을 캔 뒤)과 `onTick`(손이나 방어구 칸에 있는 동안 매 틱)이 있습니다.

## 발사기 동작

`server().dispenseBehaviors()` 는 특정 아이템이 발사기에서 나올 때 할 일을 정합니다. 돌려준 스택이 그 칸에 남습니다.

```java
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class SaplingDispenser extends FurnacePlugin {

    @Override
    public void onEnable() {
        server().dispenseBehaviors().register(this, "minecraft:oak_sapling", (world, dispenser, slot, stack) -> {
            logger().info("발사기 " + dispenser + " 에서 묘목");
            return stack.withAmount(stack.amount() - 1);   // null 을 돌려주면 그대로 둔다
        });
    }
}
```

## 사용자 블록

사용자 블록은 청크에는 **바닐라 상태**(바탕)로 저장하고, "이 칸은 사용자 블록"이라는 표시(종류와 데이터)는 청크 영속 데이터에 따로 남깁니다. 따라서 Furnace 가 없는 서버에서 월드를 열어도 바탕 블록으로 보일 뿐 월드는 손상되지 않습니다. 보통 노트 블록처럼 상태가 많은 블록의 쓰지 않는 상태를 바탕으로 고르고, 자원 팩이 그 상태에 모양을 입힙니다.

```java
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.item.ItemUseContext;
import org.domi.furnace.api.item.ItemUseResult;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.custom.CustomBlock;
import org.domi.furnace.api.world.custom.CustomBlockBehavior;
import org.domi.furnace.api.world.custom.CustomBlockSpec;
import org.domi.furnace.api.world.custom.CustomBlockType;

public final class RubyOrePlugin extends FurnacePlugin {

    private CustomBlockType rubyOre;

    @Override
    public void onEnable() {
        rubyOre = server().customBlocks().register(this, "ruby_ore",
                CustomBlockSpec.of(BlockData.parse("minecraft:note_block[instrument=banjo,note=3,powered=false]"))
                        .breakAs(BlockData.of("minecraft:iron_ore"))   // 캐는 시간·도구 판정은 철광석처럼
                        .item(ItemStack.of("minecraft:paper")),        // 이 블록을 놓는 아이템의 겉모습
                new CustomBlockBehavior() {
                    @Override
                    public ItemUseResult use(CustomBlock block, ItemUseContext ctx) {
                        ctx.player().sendMessage(Text.text("루비 광석입니다"));
                        return ItemUseResult.SUCCESS;
                    }
                });
    }
}
```

`rubyOre.item()` 이 이 블록을 놓는 아이템입니다. 아이템을 들고 오른쪽 클릭하면 블록이 놓이고, `/give @s 플러그인:ruby_ore` 로도 받을 수 있습니다. 코드에서 놓으려면 `server().customBlocks().place(world, pos, type, data, placer)` 를, 칸의 사용자 블록을 읽으려면 `atNow(world, pos)` 를 사용합니다.

### 명세

| `CustomBlockSpec` | 의미 |
|---|---|
| `of(carrier)` | 바탕 상태. 필수입니다 |
| `appearance` | 클라이언트에게 보낼 상태(충돌·빛 성질이 같은 바닐라 상태여야 합니다) |
| `breakAs`·`hardness` | 캐는 시간과 도구 판정 |
| `item`·`lootTable` | 놓는 아이템과 떨어뜨릴 전리품 |
| `randomlyTicking` | 무작위 틱 받기 |
| `inventory` | 상자처럼 아이템 칸을 가진 블록 |
| `ticking` | 매 틱 `blockTick` 받기 |

동작(`CustomBlockBehavior`)에서 재정의할 수 있는 것은 `placed`·`canSurvive`·`use`·`attack`·`neighborChanged`·`tick`·`randomTick`·`blockTick`·`stepOn`·`drops`·`copied`·`removed`·`canInsert`·`canExtract`·`inventoryChanged` 입니다. 재정의하지 않으면 아무 일도 일어나지 않으며, 바탕 블록의 바닐라 반응(노트 블록의 소리 등)도 일어나지 않습니다. 칸마다 다른 값은 `block.data()`(NBT)에 저장합니다.

### 아이템 칸을 가진 블록

`inventory(...)` 를 지정하면 열기, 깔때기 연결, 비교기 출력, 저장, 부서질 때 내용물 쏟기까지 서버가 처리합니다.

```java
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.menu.MenuType;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockFace;
import org.domi.furnace.api.world.custom.CustomBlock;
import org.domi.furnace.api.world.custom.CustomBlockBehavior;
import org.domi.furnace.api.world.custom.CustomBlockInventory;
import org.domi.furnace.api.world.custom.CustomBlockSpec;

public final class CrusherPlugin extends FurnacePlugin {

    @Override
    public void onEnable() {
        server().customBlocks().register(this, "crusher",
                CustomBlockSpec.of(BlockData.parse("minecraft:note_block[instrument=banjo,note=4,powered=false]"))
                        .item(ItemStack.of("minecraft:paper"))
                        .inventory(CustomBlockInventory.of(MenuType.CHEST_1, Text.text("분쇄기")))
                        .ticking(true),
                new CustomBlockBehavior() {
                    @Override
                    public boolean canInsert(CustomBlock block, int slot, ItemStack stack, BlockFace side) {
                        return slot == 0 && stack.type().equals("minecraft:cobblestone");
                    }

                    @Override
                    public void blockTick(CustomBlock block) {
                        ItemStack input = block.item(0);
                        if (input.isEmpty() || block.world().gameTime() % 20 != 0) return;
                        block.setItem(0, input.withAmount(input.amount() - 1));
                        block.setItem(1, ItemStack.of("minecraft:gravel"));
                    }
                });
    }
}
```

### 바닐라 블록을 다른 모양으로 보이기

자원 팩이 노트 블록 상태 하나를 사용자 블록 모양으로 쓰면, 진짜 노트 블록이 그 상태가 되었을 때도 그 모양으로 보입니다. `customBlocks().showVanillaAs(plugin, Map.of(원래상태, 보일상태))` 로 그냥 놓인 블록을 클라이언트에게 다른 상태로 보여 주면 겹침을 피할 수 있습니다.

## 바닐라 블록에 코드 걸기

새 블록을 만들지 않고 **바닐라 블록의 동작만 바꾸려면** `server().blockHooks()` 를 사용합니다. 무작위 틱, 예약 틱, 이웃 갱신, 오른쪽 클릭, 디딤을 받을 수 있습니다. `true`(`use` 는 `PASS` 가 아닌 값)를 돌려주면 바닐라 반응을 건너뜁니다.

```java
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockHook;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.World;

public final class SlowWheat extends FurnacePlugin {

    @Override
    public void onEnable() {
        server().blockHooks().register(this, "minecraft:wheat", new BlockHook() {
            @Override
            public boolean randomTick(World world, BlockPos pos, BlockData block) {
                return world.lightLevelNow(pos) < 12;    // 어두우면 자라지 않는다
            }
        });
    }
}
```

사용자 블록 칸에는 걸리지 않습니다. 울타리 연결 모양처럼 모양 갱신만 바꾸는 일은 `BlockPhysicsEvent` 로 처리합니다.

## 사용자 엔티티

바닐라 엔티티 종류를 바탕으로, 틱·피해·상호작용·저장을 플러그인이 바꿉니다. 재정의하지 않은 동작은 바닐라 그대로입니다. 클라이언트에게는 바탕 종류로 보이므로, 다른 모습으로 보이려면 [변장](api:views)을 함께 사용합니다.

```java
import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.entity.custom.CustomEntity;
import org.domi.furnace.api.entity.custom.CustomEntityBehavior;
import org.domi.furnace.api.entity.custom.CustomEntityDamage;
import org.domi.furnace.api.entity.custom.CustomEntityType;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.Location;

public final class GuardPlugin extends FurnacePlugin {

    private CustomEntityType guard;

    @Override
    public void onEnable() {
        guard = server().customEntities().register(this, "guard", "minecraft:zombie",
                () -> new CustomEntityBehavior() {          // 엔티티마다 새 객체
                    private int hits;

                    @Override
                    public boolean hurt(CustomEntity entity, CustomEntityDamage damage) {
                        hits++;
                        return entity.hurtDefault(damage, damage.amount() / 2);   // 피해 절반
                    }

                    @Override
                    public boolean interact(CustomEntity entity, Player player, Hand hand) {
                        player.sendMessage(Text.text("지금까지 " + hits + "번 맞았습니다"));
                        return true;
                    }
                });
    }

    void spawnAt(Location at) {
        server().customEntities().spawn(guard, at);
    }
}
```

| `CustomEntityBehavior` | 시점 |
|---|---|
| `attach`·`spawn` | 엔티티에 동작이 붙을 때, 처음 만들 때 |
| `save`·`detach` | 저장 직전, 월드에서 빠질 때 |
| `tick`·`rideTick`·`move` | 매 틱 처리(기본은 바닐라 그대로) |
| `hurt`·`interact` | 피해, 오른쪽 클릭 |
| `handlePortal`·`affectedByFluids`·`dismountsUnderwater` | 차원 이동, 액체 영향, 물속 하차 |

동작에서 저장할 값은 `save` 에서 `data` 에 쓰고 `attach` 에서 읽습니다. 종류 키와 데이터는 엔티티 영속 데이터에 저장되므로 재시작과 차원 이동 뒤에도 유지됩니다. 바닐라 몸통이 필요하면 `tickDefault()`·`hurtDefault(...)`·`moveDefault(...)` 를 호출합니다.

등록 창구의 타입은 `ItemBehaviors`(`server().itemBehaviors()`), `EnchantmentBehaviors`, `DispenseBehaviors` 입니다. 세 곳 모두 플러그인이 꺼지면 걸어 둔 동작이 풀립니다.

## 관련 레퍼런스

- [아이템](ref:item) — `CustomItems`·`ItemBehavior`·`EnchantmentBehavior`·`DispenseBehavior`
- [월드](ref:world) — `CustomBlocks`·`CustomBlockSpec`·`CustomBlockBehavior`·`BlockHooks`
- [엔티티](ref:entity) — `CustomEntities`·`CustomEntityBehavior`·`CustomEntity`
