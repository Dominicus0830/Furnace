+++
title = "플레이어"
description = "게임 모드·경험치·허기·비행, 리스폰 지점, 플레이어별 시간·날씨, 접속·킥, 밴·화이트리스트·OP, 행동 허용 여부 묻기."
+++

`Player` 는 `LivingEntity` 이면서 `CommandSender` 입니다. 값을 읽는 메서드는 아무 스레드에서 호출해도 가장 최근 값을 돌려주고, 값을 바꾸는 메서드도 아무 스레드에서 호출할 수 있습니다. 접속 중이 아닌 플레이어는 [엔티티](api:entities#오프라인-플레이어와-프로필)의 `OfflinePlayer` 를 사용합니다.

## 상태 바꾸기

```java
import org.domi.furnace.api.entity.GameMode;
import org.domi.furnace.api.entity.MobEffect;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class LobbySetup extends FurnacePlugin {

    void prepare(Player player) {
        player.setGameMode(GameMode.ADVENTURE);
        player.setHealth(player.maxHealth());
        player.setFoodLevel(20);
        player.setSaturation(5f);
        player.setLevel(0);
        player.setAllowFlight(true);
        player.setInvulnerable(true);
        player.addEffect(MobEffect.of("minecraft:speed", MobEffect.INFINITE, 1));
        player.setItemCooldown("minecraft:ender_pearl", 100);
        player.clearEffects();
    }
}
```

| 주제 | 메서드 |
|---|---|
| 체력·허기 | `setHealth`·`setFoodLevel`·`setSaturation`·`setExhaustion`, 회복·굶주림 주기 `setSaturatedRegenRate`·`setStarvationRate` 등 |
| 경험치 | `giveExperience`·`giveExperienceLevels`·`setLevel`·`setExpProgress`·`totalExperience` |
| 게임 모드·비행 | `setGameMode`·`previousGameMode`·`setAllowFlight`·`setFlying`·`setFlyingFallDamage` |
| 효과·속성 | `addEffect`·`removeEffect`·`clearEffects`·`effects`, `attribute(Attribute.SCALE)` |
| 표시 | `setInvulnerable`·`setGlowingTag`·`setFireTicks`·`addTag`·`removeTag` |
| 체력 표시 비율 | `setHealthScale`·`setHealthScaled`(하트 수를 줄여 보여 주기) |
| 재사용 대기 | `setItemCooldown`·`itemCooldown` |
| 공격 | `attackStrengthScale`·`resetAttackStrength` |
| 잠 | `startSleepInBed`·`wakeUp`·`setSleepingIgnored`(잠자는 인원 계산에서 제외) |
| 탑승 | `addPassenger`·`ejectPassengers`·`leaveVehicle` |
| 워든·크레딧 | `setWardenWarningLevel`·`seenCredits` |

## 리스폰 지점과 마지막 죽은 곳

```java
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.Location;

public final class Checkpoint extends FurnacePlugin {

    void save(Player player) {
        player.setRespawnPoint(player.location(), true);   // 침대가 없어도 여기서 부활
    }

    void showDeath(Player player) {
        player.lastDeathLocation().ifPresent(at ->
                player.sendMessage(Text.text("마지막으로 죽은 곳: " + at.blockPos())));
    }
}
```

죽어 있는 플레이어를 바로 부활시키려면 `requestRespawn()` 을 호출합니다. 파일에 지금 상태를 저장하거나 다시 읽으려면 `saveData()`·`loadData()` 를 사용합니다.

## 한 사람에게만 다른 시간·날씨

서버의 시간과 날씨는 그대로 두고, 한 플레이어의 화면만 바꿉니다. 블록·보더·장비처럼 더 많은 화면 덮어쓰기는 [플레이어별 화면](api:views)에서 설명합니다.

```java
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.entity.PlayerWeather;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class NightClub extends FurnacePlugin {

    void enter(Player player) {
        player.setPlayerTime(18000, false);                 // false = 이 시각에 고정, true = 서버 시간 + 차이
        player.setPlayerWeather(PlayerWeather.DOWNFALL, true);
    }

    void leave(Player player) {
        player.setPlayerTime(0, true);
        player.resetPlayerWeather();
    }
}
```

## 접속 관리

- `kick(reason)` 은 사유를 보여 주고 연결을 끊습니다. 원인을 정하려면 `kick(reason, cause)` 를 사용합니다.
- `ping()`·`address()`·`locale()`·`clientBrand()`·`clientViewDistance()`·`firstPlayed()`·`lastLogin()`·`lastSeen()` 으로 연결 정보를 읽습니다.
- `connection()` 은 접속 단계 이벤트에서 받은 것과 같은 `PlayerConnection` 입니다. 리소스 팩을 보내고 응답을 받을 수 있습니다. 쿠키와 다른 서버로 옮기기(transfer)는 1.20.1 프로토콜에 없어 `UnsupportedOperationException` 이 납니다.
- `sendPluginMessage(channel, data)` 로 플러그인 채널에 메시지를 보냅니다.
- `chat(message)` 는 그 플레이어가 친 것처럼 채팅을 보내고, `performCommand(command)` 는 그 플레이어로서 명령을 실행합니다. `chatInputHandler(line -> …)` 는 다음 채팅 한 줄을 플러그인이 받아 갑니다.

## OP·밴·화이트리스트

`server().access()` 는 OP, 밴, IP 밴, 화이트리스트를 다룹니다. 명령(`/ban`, `/whitelist`)과 같은 파일을 쓰므로 서로의 변경이 보입니다.

```java
import java.time.Duration;
import java.time.Instant;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class TempBan extends FurnacePlugin {

    void ban(Player target) {
        server().access().addPlayerBan(target.uniqueId(), target.name(), "규칙 위반",
                Instant.now().plus(Duration.ofDays(1)), name(), Instant.now());
        target.kick(org.domi.furnace.api.text.Text.text("1일 동안 접속할 수 없습니다"));
    }

    void banAddress(String ip) {
        server().access().banIp(ip, "악성 접속");      // 그 IP 로 접속 중인 플레이어는 내보낸다
    }
}
```

`addPlayerBan` 은 목록에만 기록하고 접속 중인 사람을 내보내지 않습니다(Bukkit 의 `BanList#addBan` 과 같습니다). 화이트리스트는 `setWhitelistEnabled`·`whitelisted()`, OP 목록은 `operators()` 로 다룹니다.

## "여기서 해도 되나" 묻기

`server().protection()` 은 실제로 동작하지 않고, 블록 부수기·놓기·공격이 허용되는지 확인합니다. 게임 모드, 스폰 보호, 월드 보더, PvP, 팀 설정과 다른 플러그인의 보호를 함께 검사하므로, 보호 플러그인마다 따로 연동할 필요가 없습니다.

```java
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.protection.ProtectionResult;
import org.domi.furnace.api.world.BlockPos;

public final class AreaMiner extends FurnacePlugin {

    boolean mayBreak(Player player, BlockPos pos) {
        ProtectionResult result = server().protection().canBreak(player, player.world().dimension(), pos);
        if (!result.allowed()) logger().info(result.rule() + " / " + result.plugin());
        return result.allowed();
    }
}
```

`canPlace(player, world, pos, block)`·`canAttack(player, target)` 도 있습니다. 거리와 캐는 시간은 보지 않습니다. 이 검사에서 발생하는 이벤트는 `isSimulated()` 가 참이므로, 핸들러가 로그를 남기거나 상태를 바꾼다면 이 값을 확인해 걸러야 합니다.

## 관련 레퍼런스

- [엔티티](ref:entity) — `Player`·`OfflinePlayer`·`ProfileData`
- [OP·밴·화이트리스트](ref:access) — `AccessLists`·`BanEntry`·`IpBanEntry`
- [보호](ref:protection) — `Protection`·`ProtectionResult`
- [연결](ref:net) — `PlayerConnection`
