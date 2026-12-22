+++
title = "플레이어별 화면"
description = "한 사람에게만 다르게 보이는 블록·바이옴·보더·장비, 엔티티 숨기기와 변장, 가상 엔티티·NPC·가짜 탭 줄."
+++

서버의 실제 상태는 그대로 두고, 특정 플레이어의 화면만 바꿉니다. 패킷을 직접 만들 필요가 없고, 모든 메서드를 어느 스레드에서나 호출할 수 있습니다. 플러그인이 비활성화되면 그 플러그인이 바꾼 화면은 모두 원래대로 돌아갑니다.

## 블록·바이옴·보더·장비

`server().playerViews()` 에서 시작합니다.

```java
import org.domi.furnace.api.entity.EquipmentSlot;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;

public final class ParkourPreview extends FurnacePlugin {

    void preview(Player player, Player rival) {
        var views = server().playerViews();
        var world = player.world();
        // 이 플레이어에게만 보이는 유리 다리
        views.fillBlocks(this, player, world, new BlockPos(0, 70, 0), new BlockPos(0, 70, 20),
                BlockData.of("minecraft:glass"));
        // 이 플레이어에게만 이 구역이 눈 덮인 평원으로 보인다(하늘색·안개·물 색이 바뀐다)
        views.fillBiome(this, player, world, new BlockPos(-8, 60, -8), new BlockPos(8, 90, 28), "minecraft:snowy_plains");
        // 이 플레이어에게만 보이는 작은 보더
        var border = views.border(this, player);
        border.center(0, 10);
        border.size(48);
        // 이 플레이어 화면에서만 상대 머리에 금 투구가 보인다
        views.setEquipment(this, player, rival, EquipmentSlot.HEAD, ItemStack.of("minecraft:golden_helmet"));
    }

    void reset(Player player) {
        server().playerViews().clearLayers(this, player);
        server().playerViews().resetBorder(player);
    }
}
```

| 기능 | 메서드 | 참고 |
|---|---|---|
| 블록 | `setBlock`·`setBlocks`·`fillBlocks`·`clearBlock(s)` | 플레이어가 해당 블록과 상호작용하면 서버의 실제 블록을 기준으로 처리합니다 |
| 바이옴 | `setBiome`·`fillBiome`·`clearBiome` | 4×4×4 블록 단위로 적용됩니다(바이옴 격자) |
| 보더 | `border(plugin, viewer)` → `PlayerBorder` | 중심·크기·축소·경고 거리·피해량을 설정합니다. `enforce(true)` 로 설정하면 서버도 이 보더를 기준으로 이동을 막고 피해를 줍니다 |
| 장비 | `setEquipment(plugin, viewer, target, slot, item)` | 다른 엔티티의 손에 든 아이템과 갑옷이 해당 플레이어에게만 다르게 보입니다. 플레이어 자신의 장비는 클라이언트가 인벤토리를 기준으로 그리므로 바꿀 수 없습니다 |

가상 블록과 바이옴은 **층(layer)** 으로 관리됩니다. Bukkit 의 `sendBlockChange` 와 달리, 플레이어가 청크를 다시 받거나(시야 밖에 나갔다 돌아오기, 차원 이동) 실제 블록이 바뀌어도 층을 지우기 전까지 유지됩니다. 다만 층은 플레이어가 접속해 있는 동안에만 유지됩니다.

플레이어가 현재 보고 있는 값은 `virtualBlock`·`virtualBiome`·`virtualEquipment` 로 읽을 수 있습니다.

## 엔티티 숨기기와 변장

`server().entityViews()` 는 실제 엔티티와 플레이어를 보는 플레이어별로 숨기거나 다른 모습으로 보이게 합니다.

```java
import org.domi.furnace.api.entity.Disguise;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

public final class HideAndSeek extends FurnacePlugin {

    void startRound(Player hider, Player seeker) {
        var views = server().entityViews();
        // 술래 화면에서는 숨는 플레이어가 고양이로 보인다
        views.disguise(this, hider, seeker, Disguise.as("minecraft:cat").withCustomName(Text.text("야옹")));
        // 다른 플레이어에게는 숨는 플레이어가 아예 보이지 않게 한다
        server().onlinePlayers().stream()
                .filter(p -> p != hider && p != seeker)
                .forEach(p -> views.hide(this, p, hider));
    }

    void endRound(Player hider) {
        server().entityViews().undisguise(hider);
    }
}
```

- 플레이어를 숨기면 탭 목록에서도 사라집니다(Bukkit 의 `hidePlayer` 와 같습니다). 여러 플러그인이 숨겼다면 모든 플러그인이 숨김을 풀어야 다시 보입니다.
- `setVisibleByDefault(plugin, entity, false)` 는 모든 플레이어에게서 엔티티를 숨기고, `show` 로 지정한 플레이어에게만 보여 줍니다.
- `Disguise.player(name, skin)` 은 지정한 이름과 스킨을 가진 다른 플레이어처럼 보이게 합니다.
- 변장은 겉모습만 바꿉니다. 충돌 범위와 피격 판정은 그대로입니다.

## 가상 엔티티와 NPC

월드에는 존재하지 않고, 가까이 있는 플레이어의 화면에만 패킷으로 나타나는 엔티티입니다. 홀로그램, 상점 NPC, 안내 표지 등에 사용합니다. 서버의 틱·저장·충돌 처리 대상이 아니므로 많이 만들어도 서버 부담이 적습니다.

```java
import java.util.List;
import org.domi.furnace.api.entity.data.EntityDataKeys;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.Location;

public final class ShopNpc extends FurnacePlugin {

    @Override
    public void onEnable() {
        var at = new Location("minecraft:overworld", 0.5, 65, 0.5);
        var npc = server().virtualEntities().spawnPlayer(this, "상인", List.of(), at);
        npc.setListed(false);                                    // 탭 목록에는 표시하지 않는다
        npc.onInteract(click -> click.player().sendMessage(Text.text("어서 오세요")));

        var label = server().virtualEntities().spawn(this, "minecraft:text_display", at.withPosition(0.5, 67.3, 0.5));
        label.set(EntityDataKeys.TextDisplay.TEXT, Text.text("상점"));
    }
}
```

- `spawn(plugin, type, location)` 은 종류와 관계없이 엔티티를 만들고, `spawnPlayer(plugin, name, skin, location)` 은 플레이어 모양의 NPC 를 만듭니다.
- 모습은 `setCustomName`·`setGlowing`·`setInvisible`·`setEquipment` 같은 편의 메서드로 바꿉니다. 엔티티 메타데이터 키를 모아 둔 `EntityDataKeys`(바닐라 1.21.1 의 모든 항목 포함)를 사용해 바꿀 수도 있습니다.
- `show`·`hide`·`setVisibleByDefault` 로 이 엔티티를 볼 수 있는 플레이어를 정하고, `onInteract` 로 클릭 이벤트를 받습니다.
- `server().virtualEntities().tabList(player).add(…)` 로 해당 플레이어의 탭 목록에 가짜 줄을 추가합니다.
- 플러그인이 비활성화되면 가상 엔티티와 가짜 줄이 모두 사라집니다.

`onInteract` 는 `VirtualInteraction`(누른 플레이어, 대상, 공격인지, 웅크렸는지)을 받습니다.

## 관련 레퍼런스

- [화면](ref:view) — `PlayerViews`·`PlayerBorder`
- [엔티티](ref:entity) — `EntityViews`·`Disguise`·`EntityDataKeys`
- [가상 엔티티](ref:virtual) — `VirtualEntities`·`VirtualEntity`·`VirtualPlayer`·`VirtualTabList`
