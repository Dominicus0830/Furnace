+++
title = "엔티티"
description = "엔티티 생성·검색·이동, 현재 상태 읽고 쓰기, 속성·상태 효과, 탑승, NBT·PDC, 주민, 플레이어와 오프라인 플레이어, 프로필."
+++

엔티티는 특정 region 에 속합니다. 핸들(`Entity`·`Player`)은 아무 스레드에서나 보관하고 전달할 수 있지만, 상태를 변경하는 작업은 그 엔티티가 속한 region 스레드에서 실행됩니다. 이 규칙의 배경은 [스레드와 스케줄러](api:threading#엔티티-핸들은-스냅샷입니다)에서 설명합니다.

## 만들기와 찾기

```java
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

public final class GuardSpawner extends FurnacePlugin {

    void spawnGuard(Player near) {
        var at = near.location().withPosition(near.location().x() + 2, near.location().y(), near.location().z());
        near.world().spawnEntity("minecraft:iron_golem", at).thenAccept(golem ->
                golem.editState(s -> {
                    s.setCustomName(Text.text("경비"));
                    s.setCustomNameVisible(true);
                    return null;
                }));
    }
}
```

| 호출 | 하는 일 |
|---|---|
| `world.spawnEntity(type, location)` | 해당 위치의 region 스레드에서 생성하고 결과를 future 로 반환합니다. 소유 스레드에서는 `spawnEntityNow` 를 사용합니다 |
| `world.nearbyEntities(center, radius)` | 주변의 엔티티를 찾습니다. 소유 스레드에서는 `nearbyEntitiesNow`·`entitiesInBoxNow(box)` 를 사용합니다 |
| `world.entityByUuid(uuid)`·`entityById(id)` | 월드 어디에 있든 찾아 줍니다 |
| `chunk.entities()`·`world.entitiesSnapshot()` | 청크·월드 안의 엔티티 목록 |
| `world.dropItemNow(location, stack, naturally, beforeSpawn)` | 아이템 엔티티를 떨어뜨립니다 |

## 이동과 제거

- `entity.teleport(location)` 은 아무 스레드에서나 호출할 수 있고, 다른 region·다른 월드로도 이동시킬 수 있습니다. 소유 스레드에서는 `teleportNow` 를 사용합니다.
- `entity.remove()` 는 엔티티를 제거합니다.
- `setPose(pose)`·`setNoPhysics(true)` 로 자세와 충돌 판정을 변경합니다.

## 이동 원인과 옵션

`teleport` 에는 원인과 옵션을 실을 수 있습니다. 원인 이름은 `PlayerTeleportEvent` 를 받는 쪽에서 보이고, 옵션은 무엇을 함께 가져갈지 정합니다.

```java
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.world.Location;

public final class Carry {

    /** 승객을 태운 채 옮긴다. */
    static void moveWithRiders(Entity mount, Location to) {
        mount.teleport(to, "PLUGIN", Entity.TP_RETAIN_PASSENGERS);
    }
}
```

| 옵션 | 뜻 |
|---|---|
| `TP_RETAIN_VEHICLE` | 탈것에서 내리지 않습니다 |
| `TP_RETAIN_PASSENGERS` | 승객이 타고 있어도 옮깁니다(같은 월드만) |
| `TP_RETAIN_OPEN_INVENTORY` | 플레이어의 열린 창을 닫지 않습니다 |
| `TP_RELATIVE_X` 등 | 그 축은 목적지 값을 지금 값에 더합니다(플레이어만) |

승객이 타고 있는 엔티티를 옵션 없이 옮기면 `false` 가 반환됩니다. 결과를 확인하세요.

## 멀리서 보이기, 멀어도 움직이기

서버는 플레이어에게서 먼 엔티티를 덜 처리하고, 종류마다 정해진 거리 안의 플레이어에게만 보냅니다. NPC나 보스처럼 예외가 필요한 엔티티는 개별로 바꿀 수 있습니다. 아래 값은 저장되지 않으므로 다시 불러올 때마다 설정합니다.

```java
import org.domi.furnace.api.entity.Entity;

public final class BossSetup {

    static void makeFar(Entity boss) {
        boss.setAlwaysTickActive(true);   // 멀리 있어도 매 틱 움직인다
        boss.setTrackingRange(256);       // 256 블록 안의 플레이어에게 보인다(-1 은 기본값)
        boss.setTrackingInterval(1);      // 위치를 매 틱 보낸다(0 은 기본값)
    }
}
```

## 한 사람에게만 숨기기

`player.hideEntity(plugin, target)` 은 그 플레이어의 화면에서만 엔티티(다른 플레이어 포함)를 숨기고, `showEntity` 로 되돌립니다. `canSee(target)` 으로 확인합니다. 새로 만드는 엔티티를 기본으로 감추고 필요한 사람에게만 보이려면 `server().entityViews().setVisibleByDefault(plugin, target, false)` 를 사용합니다. 플러그인이 꺼지면 그 플러그인의 숨김은 자동으로 풀립니다. 겉모습을 바꾸는 변장은 [플레이어별 화면](api:views)을 참고하세요.

## 현재 상태 읽고 쓰기

핸들에 담긴 위치·이름은 핸들을 만든 시점의 값입니다. 현재 값을 다루려면 `editState` 로 소유 스레드에서 실행하거나, 이미 소유 스레드라면 `stateNow()` 를 사용하세요.

```java
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.LivingEntityState;
import org.domi.furnace.api.entity.MobEffect;

public final class Buffs {

    /** 소유 스레드로 넘어가 상태를 바꾼다. 아무 스레드에서 불러도 된다. */
    static void makeBoss(Entity entity) {
        entity.editState(s -> {
            s.setGlowingTag(true);
            s.setSilent(true);
            if (s instanceof LivingEntityState living) {
                living.addEffect(MobEffect.of("minecraft:resistance", MobEffect.INFINITE, 1));
                living.setCollidable(false);
            }
            return null;
        });
    }
}
```

`EntityState` 로 이름·이름표·소리·중력·무적·발광·투명·충돌 상자를 다룰 수 있습니다. 생물 엔티티(`LivingEntityState`)는 여기에 체력과 상태 효과가 추가됩니다.

탑승은 `passengers()`·`vehicle()`·`addPassenger`·`removePassenger`·`ejectPassengers`·`leaveVehicle` 로 다룹니다.

## 종류별 상태

`editState` 가 넘겨 주는 `EntityState` 는 실제 엔티티 종류에 맞는 하위 인터페이스입니다. `instanceof` 로 확인해 사용합니다.

| 인터페이스 | 대상 | 다룰 수 있는 것 |
|---|---|---|
| `LivingEntityState` | 모든 생물 | 체력, 효과, 속성, 장비 칸과 드롭 확률, 충돌, 소리 |
| `LivingValues` | 모든 생물 | 남은 공기, 무적 시간, 마지막 피해, 넉백 |
| `MobState` | 몹 | AI 켜기(`setAware`), 나이·번식·주인, 주민 직업·거래, 크리퍼·좀비·늑대 등 종류별 값 |
| `ArmorStandState` | 갑옷 거치대 | 작은 크기, 팔·받침대, 6부위 자세, 칸 잠금 |
| `DisplayState` | 블록·아이템·글자 표시, 상호작용 | 변환 행렬, 밝기, 보간, 글자·배경, 상호작용 상자 크기 |
| `ProjectileState` | 화살·삼지창·눈덩이·폭죽·낚시 찌 | 주인, 치명타, 관통, 피해량, 낚시 대기 시간 |
| `VehicleState` | 보트·광산 수레 | 속도, 연료, TNT 심지, 상자 수레 전리품 표, 명령·스포너 수레 |
| `ObjectState` | TNT·아이템·낙하 블록·액자·그림·수정·엔더의 눈 | 심지, 줍기 지연과 주인, 낙하 피해, 액자 아이템 |
| `LeashableState` | 목줄을 맬 수 있는 것 | `leashTo`·`unleash` |
| `AreaEffectCloudState` | 잔류 구름 | 반경, 지속 시간, 물약 효과, 입자 |
| `LightningState` | 번개 | 번쩍임 횟수, 피해 없는 번개인지, 부른 플레이어 |
| `ExperienceOrbState` | 경험치 구슬 | 값과 개수 |
| `ExplosiveState` | TNT·불덩이 | 세기, 불을 내는지 |
| `EvokerFangsState` | 소환사 송곳니 | 솟기까지의 시간, 소환자 |

`EntityValues` 는 모든 상태의 바탕입니다. 바닥에 닿았는지(`onGround`), 물·용암 속인지, 산 틱 수, 떨어진 거리, 얼어붙은 틱, 생긴 곳(`spawnOrigin`)과 생긴 까닭(`entitySpawnReason`)을 읽을 수 있습니다.

```java
import org.domi.furnace.api.entity.DisplayState;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.Location;

public final class Hologram extends FurnacePlugin {

    void place(Location at) {
        var world = server().world(at.world());          // 없는 월드면 null
        if (world == null) return;
        world.spawnEntity("minecraft:text_display", at).thenAccept(display ->
                display.editState(state -> {
                    if (state instanceof DisplayState d) {
                        d.setTextDisplayText(Text.text("상점"));
                        d.setDisplayBillboard(3);                  // 항상 보는 사람을 향한다
                        d.setTextDisplayBackground(0x40000000);
                    }
                    return null;
                }));
    }
}
```

```java
import org.domi.furnace.api.entity.ArmorStandState;
import org.domi.furnace.api.entity.Entity;

public final class Statue {

    static void pose(Entity stand) {
        stand.editState(state -> {
            if (state instanceof ArmorStandState a) {
                a.setArms(true);
                a.setBasePlate(false);
                a.setPose(ArmorStandState.POSE_HEAD + 2, -90f, 0f, 0f);   // 왼팔을 앞으로 뻗는다
                a.setCanMove(false);
            }
            return null;
        });
    }
}
```

플레이어는 `EntityState` 로 다루지 않고 `Player` 핸들의 메서드를 그대로 씁니다. 떨어진 아이템 핸들은 `droppedItem()` 으로 바로 읽을 수 있습니다.

## 원인 추적

`entity.origin()` 은 이 엔티티를 만들었거나 켠 원인의 연쇄를 돌려줍니다. 불붙은 TNT라면 켠 플레이어나 앞선 폭발, 투사체라면 쏜 쪽입니다. [이벤트](api:events)의 원인 추적과 같은 구조입니다.

## 속성

최대 체력·이동 속도·공격력·크기(`SCALE`) 같은 속성은 `Attribute` 로 다룹니다. 1.21.1 의 모든 속성이 포함되어 있습니다.

```java
import org.domi.furnace.api.entity.LivingEntity;
import org.domi.furnace.api.entity.attribute.Attribute;
import org.domi.furnace.api.entity.attribute.AttributeModifier;
import org.domi.furnace.api.item.AttributeModifiers.Operation;

public final class Giants {

    static void enlarge(LivingEntity entity) {
        entity.attribute(Attribute.SCALE).ifPresent(scale ->
                scale.setModifier(new AttributeModifier("giants:size", 1.0, Operation.ADD_MULTIPLIED_BASE)));
        entity.attribute(Attribute.MAX_HEALTH).ifPresent(hp -> hp.setBaseValue(80));
    }
}
```

`AttributeHandle` 로 값을 쓰면 소유 스레드로 넘어가 실행되고, 결과는 future 로 받습니다. 소유 스레드 안에서는 `LivingEntityState.attribute(…)` 가 반환하는 `AttributeInstance` 로 바로 수정할 수 있습니다. 엔티티에 없던 속성은 `registerAttribute` 로 추가합니다.

## NBT 와 영속 데이터

- `readNbt()`·`editNbt(edit)`·`mergeNbt(patch)`: 바닐라 NBT 를 그대로 읽고 씁니다. `/data` 명령과 같은 형식입니다.
- `persistentData()`·`editPersistentData(edit)`: 플러그인이 만든 값을 엔티티에 붙여 함께 저장합니다(Bukkit 의 PersistentDataContainer 와 같습니다). 자세한 내용은 [데이터](api:data)를 참고하세요.

## 몹과 주민

- `Mob` 은 `editAi(...)`·`aiNow()` 로 목표와 브레인을 변경합니다([몹 AI](api:mob-ai)).
- `Merchant` 는 `trades()`·`setTrades(...)` 로 거래 목록을 다룹니다.
- `Villager` 로 직업·등급과 평판을 다룹니다. `reputation(uuid)`·`gossip(uuid)`·`addGossip(...)`·`applyReputationEvent(...)` 는 바닐라의 소문 계산과 똑같이 동작합니다.

## 플레이어

게임 모드, 경험치, 리스폰 지점, 접속 관리는 [플레이어](api:players)에서 자세히 설명합니다.

`Player` 는 `LivingEntity` 이면서 `CommandSender` 입니다. 값을 읽는 메서드는 아무 스레드에서 호출해도 가장 최근 값을 반환합니다. 상태를 바꾸는 호출(`setGameMode`·`setHealth`·`setFoodLevel`·`setLevel`·`giveExperience`·`setAllowFlight`·`setFlying` 등)도 아무 스레드에서 호출해도 됩니다.

- 연결: `ping()`·`address()`·`locale()`·`clientBrand()`·`connection()`·`kick(reason)`.
- 화면: `sendMessage`·제목·소리·보스바([글자와 화면](api:text)), `openMenu(menu)`([메뉴](api:menus)), `inventory()`([아이템](api:items)).
- 거리: `setViewDistance`·`setSendViewDistance`([월드](api:worlds#시야-거리)).
- 레시피 책: `discoverRecipes(keys)`·`undiscoverRecipes(keys)`.
- 다음 채팅 한 줄 입력받기: `chatInputHandler(line -> …)`.

## 오프라인 플레이어와 프로필

접속 중이 아닌 플레이어도 UUID 로 다룹니다.

```java
import java.util.UUID;
import org.domi.furnace.api.persistence.PersistentDataType;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class Rewards extends FurnacePlugin {

    void grant(UUID id, int coins) {
        var offline = server().offlinePlayer(id);
        // 접속 중이면 살아 있는 플레이어에, 아니면 저장 파일(playerdata)에 쓴다
        offline.editPersistentData(pdc -> {
            int had = pdc.getOrDefault("rewards:coins", PersistentDataType.INTEGER, 0);
            pdc.set("rewards:coins", PersistentDataType.INTEGER, had + coins);
        });
    }
}
```

- `OfflinePlayer` 는 `hasPlayedBefore()`·`readNbt()`·`persistentData()`·OP 레벨·밴·화이트리스트를 다룹니다. 저장 파일에 남은 접속 기록(`playHistoryNow()`), 리스폰 지점(`savedRespawnNow()`), 마지막 위치(`savedLocationNow()`)도 읽을 수 있습니다.
- `server().knownPlayers()` 는 이 서버에 접속한 적이 있는 모든 플레이어를 반환합니다.
- 프로필(이름·UUID·스킨)은 `profileByName`·`profileById`(캐시), `fetchProfileByName`·`fetchProfile`(세션 서버에 조회)로 가져옵니다. 서버 설정에서 외부 조회를 끄면 캐시만 사용합니다.

## 자주 쓰는 값 형식

| 형식 | 내용 |
|---|---|
| `Pose` | 엔티티 자세 |
| `VillagerData` | 주민의 종류·직업·레벨 |
| `GossipKind`·`ReputationEvent` | 주민 소문의 종류와 평판 사건 |
| `ProfileProperty` | 스킨(`textures`) 같은 프로필 속성. 서명이 없으면 클라이언트가 거부할 수 있습니다 |
| `EntityDataKey`·`EntityDataType` | 엔티티 메타데이터 칸과 값 형식([가상 엔티티](api:views#가상-엔티티와-npc)·[패킷](api:packets#엔티티-메타데이터)에서 사용) |
| `Particle` | 메타데이터와 패킷에 넣는 입자 값 |
| `MoverType` | 엔티티를 움직인 쪽 |

## 속성 상한 올리기

바닐라는 속성마다 최댓값이 정해져 있습니다. 더 큰 값이 필요하면 `server().attributeLimits()`(`AttributeLimits`)로 상한을 올립니다. 내릴 수는 없고, 여러 플러그인이 올리면 가장 큰 값이 적용됩니다.

```java
import org.domi.furnace.api.entity.attribute.Attribute;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class BigHealth extends FurnacePlugin {

    @Override
    public void onEnable() {
        server().attributeLimits().raise(this, Attribute.MAX_HEALTH, 10000);
    }
}
```

## 관련 레퍼런스

- [엔티티](ref:entity) — `Entity`·`EntityState`·`LivingEntity`·`Player`·`OfflinePlayer`·`Villager`·`Attribute`·`EntityDataKeys`
- [영속 데이터](ref:persistence)·[NBT](ref:nbt)
