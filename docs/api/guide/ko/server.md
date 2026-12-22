+++
title = "서버 운영"
description = "플러그인·데이터팩 다시 읽기, 종료, TPS, 거리 설정, 콘솔, 서버 링크, 플러그인 관리, 시간 프로파일러, 권한 판정 바꾸기."
+++

`Furnace` 는 서버 전체를 가리키는 객체입니다. 플러그인 안에서는 `server()` 로, 플러그인 밖의 코드에서는 `Furnace.server()` 로 얻습니다.

## 서버 정보와 설정

| 호출 | 내용 |
|---|---|
| `version()`·`minecraftVersion()` | Furnace 버전과 게임 버전 |
| `onlinePlayers()`·`player(id)`·`maxPlayers()`·`motd()` | 접속자 |
| `viewDistance()`·`setViewDistance(n)`·`simulationDistance()`·`setSimulationDistance(n)` | 시야·시뮬레이션 거리(2~32 청크). 접속자에게 바로 반영됩니다 |
| `currentTick()` | 서버가 시작한 뒤 센 틱 번호(저장되지 않습니다) |
| `onlineMode()`·`profileLookups()`·`bungeeCordForwarding()` | 인증·프록시 설정 |
| `isStopping()` | 종료가 시작됐는지. `onDisable` 에서 다시 읽기와 종료를 구별합니다 |

## TPS

Furnace 는 region 마다 따로 틱하므로 서버 전체의 TPS 하나가 없습니다. `tps()` 는 플레이어가 있는 region 의 평균과 가장 느린 region 을 함께 알려 주고, `regionTps(location)` 은 그 위치의 region 만 봅니다. 값이 아직 없으면 NaN 이나 빈 값이 됩니다.

```java
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

public final class TpsCommand extends FurnacePlugin {

    void report(Player player) {
        var tps = server().tps();
        player.sendMessage(Text.text("평균 " + tps.current() + " / 가장 느린 region " + tps.slowestActive()));
        server().regionTps(player.location()).ifPresent(here ->
                player.sendMessage(Text.text("여기 " + here)));
    }
}
```

## 메시지·명령·콘솔

- `broadcast(text)` 는 모든 플레이어와 콘솔에 시스템 메시지를 보냅니다.
- `console()` 은 콘솔의 `CommandSender` 이고, `dispatchCommand(sender, "…")` 는 명령을 실행 대기열에 넣습니다. 어느 스레드에서 불러도 전역 스레드에서 실행됩니다.
- `consoleInputHandler(line -> …)` 를 설정하면 콘솔에 친 다음 줄들이 명령으로 실행되지 않고 처리기에 전달됩니다. `null` 을 넣으면 원래대로 돌아갑니다. 설치 마법사처럼 콘솔에서 값을 물을 때 씁니다.

## 저장, 다시 읽기, 종료

| 호출 | 하는 일 |
|---|---|
| `saveOnlinePlayers()` | 접속 중인 플레이어를 모두 저장합니다. 다 쓰면 완료되는 future 를 반환합니다 |
| `reload()` | 설정 → 데이터 팩 → 플러그인 전체를 다시 읽습니다 |
| `shutdown()`·`shutdown(code)` | 정상 종료합니다. 종료 코드를 주면 실행 스크립트에서 "다시 켜 달라"를 구별할 수 있습니다 |

## 서버 링크

클라이언트 일시정지 메뉴의 "서버 링크"입니다. 바꾼 목록은 그 뒤에 접속하는 사람부터 보입니다.

```java
import java.net.URI;
import java.util.List;
import org.domi.furnace.api.net.ServerLinks;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

public final class Links extends FurnacePlugin {

    @Override
    public void onEnable() {
        server().serverLinks().set(List.of(
                ServerLinks.Link.known(ServerLinks.KnownType.WEBSITE, URI.create("https://example.com")),
                ServerLinks.Link.custom(Text.text("규칙"), URI.create("https://example.com/rules"))));
    }
}
```

## 플러그인 관리

`server().plugins()` 로 다른 플러그인을 켜고 끄거나 다시 읽습니다.

```java
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class Admin extends FurnacePlugin {

    void reloadShop() {
        server().plugins().reload("Shop").thenAccept(messages -> messages.forEach(logger()::info));
    }

    void stopShop() {
        FurnacePlugin shop = server().plugins().plugin("Shop");
        if (shop != null) server().plugins().disable(shop);
    }
}
```

- `plugins()`·`plugin(name)`·`isEnabled(name)`·`enable`·`disable`·`reload(name)`·`reloadAll()`.
- `loadFile(jar)` 는 jar 하나를 불러오기만 합니다(켜지 않습니다).
- `setLogLevel(name, level)` 은 플러그인 로거의 수준을 바꿉니다.
- `devMode()` 는 [개발 모드](api:plugin-basics#개발-모드)인지 알려 줍니다.

## 시간 프로파일러

어느 플러그인이 시간을 쓰는지 잽니다. `/timings` 명령과 같은 데이터이며, 이벤트 처리기·작업·명령·수명 함수는 자동으로 측정됩니다. 더 잘게 보고 싶은 구간은 직접 이름을 붙입니다.

```java
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.profiler.PluginProfiler;
import org.domi.furnace.api.profiler.Timing;

public final class Pathfinder extends FurnacePlugin {

    private Timing search;

    @Override
    public void onEnable() {
        search = server().profiler().timing(this, PluginProfiler.Kind.CUSTOM, "길 찾기");
    }

    void find() {
        long token = search.start();
        try {
            // 측정할 작업
        } finally {
            search.stop(token);           // 시작한 스레드에서 끝낸다
        }
    }
}
```

`profiler().start()`·`stop()`·`reset()` 으로 측정을 켜고 끄며, `report()` 로 플러그인별 자기 시간·호출 수·최대 시간을 읽습니다.

## 권한

`server().permissions()` 는 권한 노드를 등록합니다(기본값 `TRUE`·`FALSE`·`OP`·`NOT_OP`, 자식 노드 포함). 특정 대상에게만 권한을 주려면 `addAttachment(plugin)` 으로 첨부를 만듭니다.

```java
import java.util.Map;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.permission.Permission;
import org.domi.furnace.api.permission.PermissionAttachment;
import org.domi.furnace.api.permission.PermissionDefault;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class Perms extends FurnacePlugin {

    @Override
    public void onEnable() {
        server().permissions().register(new Permission("shop.admin", "상점 관리",
                PermissionDefault.OP, Map.of("shop.use", true)));
    }

    void grant(Player player) {
        PermissionAttachment attachment = player.addAttachment(this);
        attachment.setPermission("shop.use", true);      // 플러그인이 꺼지면 자동으로 지워진다
    }
}
```

권한 플러그인처럼 판정을 통째로 맡으려면 `permissions().setOverride(override)` 를 사용합니다. `PermissionOverride` 가 `null` 을 반환한 노드는 원래 규칙으로 판정합니다. 한 번에 하나만 둘 수 있습니다.

## 그 밖의 타입

- `GlobalWait` — 전역 스레드의 결과를 막고 기다리는 스레드를 표시합니다. 서버와 호환 계층이 교착을 피하는 데 사용하며, 일반 플러그인은 기다리지 말고 future 를 이어 붙이세요([스레드와 스케줄러](api:threading#기다리지-말고-이어-붙이기)).
- `ConnectionClosedException` — 이미 닫힌 연결에 요청했을 때의 예외입니다.

## 관련 레퍼런스

- [서버·플러그인 진입점](ref:core) — `Furnace`
- [연결](ref:net) — `ServerLinks`
- [프로파일러](ref:profiler) — `PluginProfiler`·`Timing`
- [권한](ref:permission) — `Permission`·`PermissionManager`·`PermissionAttachment`·`PermissionOverride`
- [플러그인](ref:plugin) — `PluginManager`
