+++
title = "플러그인 기본"
description = "설명 파일, 메인 클래스와 수명, 설정 파일, 작업 예약, 라이브러리, 부트스트랩, 개발 모드."
+++

Furnace 플러그인은 jar 파일 하나에 **설명 파일**과 **메인 클래스**를 담아 배포합니다. 메인 클래스는 `FurnacePlugin` 을 상속하며, 서버는 정해진 순서로 생명주기 메서드를 호출합니다. 처음 만드는 과정은 [첫 플러그인](guide:first-plugin)에서 설명합니다.

## 설명 파일

jar 루트에 있는 `furnace-plugin.yml` 이 플러그인의 정보를 담습니다. 같은 내용을 `furnace-plugin.toml` 이나 `furnace-plugin.json` 으로 작성해도 됩니다.

```yaml
name: Warps
version: 1.2.0
main: com.example.warps.WarpsPlugin
api-version: "1.0"
description: 이름 붙인 위치로 이동합니다
authors: [Alex]
website: https://example.com
depend: [Economy]
softdepend: [LuckPerms]
commands:
  warp:
    description: 워프로 이동합니다
    aliases: [w]
    permission: warps.use
permissions:
  warps.use:
    default: true
  warps.admin:
    default: op
    children:
      warps.use: true
```

| 키 | 의미 |
|---|---|
| `name`·`version`·`main` | 필수 항목입니다. 이름으로 `bukkit`·`minecraft`·`mojang`·`spigot`·`paper` 같은 예약어는 사용할 수 없습니다 |
| `api-version` | 이 플러그인이 요구하는 Furnace API 버전입니다(아래 [API 버전](#api-버전) 참고) |
| `depend` | 반드시 있어야 하는 플러그인입니다. 없으면 이 플러그인은 활성화되지 않으며, 해당 플러그인이 먼저 활성화됩니다 |
| `softdepend` | 있으면 먼저 활성화되는 선택적 의존 플러그인입니다 |
| `loadbefore` | 이 플러그인보다 나중에 활성화되어야 하는 플러그인입니다 |
| `prefix` | 로그에 표시할 이름입니다 |
| `commands` | 명령의 설명·별칭·권한·사용법입니다. 명령 실행 코드는 코드에서 등록합니다([명령](api:commands)) |
| `permissions` | 권한 노드와 기본값(`true`·`false`·`op`·`not op`), 하위 노드입니다 |
| `bootstrapper` | 부트스트랩 클래스입니다(아래 [부트스트랩](#부트스트랩) 참고) |
| `libraries` | 서버가 내려받아 연결해 줄 Maven 라이브러리입니다(아래 [라이브러리](#라이브러리) 참고) |

## 수명

| 단계 | 호출 시점 | 스레드 |
|---|---|---|
| 생성 | 인자 없는 생성자로 메인 클래스의 인스턴스를 만듭니다 | — |
| `onLoad()` | 모든 플러그인을 로드한 직후, 월드를 로드하기 전 | 전역 스레드 |
| `onEnable()` | 의존 관계 순서대로 플러그인을 활성화할 때 | 전역 스레드 |
| `onDisable()` | 플러그인을 비활성화할 때. 서버 종료 중이라면 region 이 멈추기 전에 호출됩니다 | `/stop` 을 실행한 스레드 또는 종료 스레드 |

`onDisable()` 이 호출되는 동안에는 접속자가 아직 접속해 있고 region 도 실행 중입니다. 따라서 메시지를 보내거나, `server().scheduler().region(...)` 으로 월드 정리 작업을 예약하고 그 결과를 기다려도 됩니다.

플러그인이 다시 로드되는 중인지 서버가 종료되는 중인지는 `server().isStopping()` 으로 구분합니다.

### 자동 정리

플러그인이 비활성화되면 서버가 이벤트 구독·예약 작업·명령·권한 첨부·플러그인 채널·청크 티켓을 자동으로 해제합니다. 그 밖에 닫아야 하는 자원은 `own(...)` 으로 등록해 두면, `onDisable()` 이 끝난 뒤 등록한 순서의 역순으로 닫힙니다.

## 작업 예약과 설정 파일

```java
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

public final class AnnouncerPlugin extends FurnacePlugin {

    @Override
    public void onEnable() {
        // jar 안의 config.yml 을 plugins/Announcer/config.yml 로 (없을 때만) 복사
        saveDefaultConfig();
        var cfg = config().root();
        String message = cfg.getString("message", "서버에 오신 것을 환영합니다");
        long period = cfg.getInt("interval-minutes", 5) * 60L * 20L;

        // 전역 스레드에서 반복. 플러그인이 꺼지면 자동으로 취소된다
        tasks().runGlobalRepeating(() -> server().broadcast(Text.text(message)), period, period);
        logger().info("공지를 " + period + "틱마다 보냅니다");
    }
}
```

- `config()` 는 `config.yml` 을 읽고, 없으면 `config.toml`·`config.json` 을 찾습니다. jar 안에 같은 이름의 파일이 있으면 그 파일이 기본값이 되고, 값은 `root()` 에서 경로(`a.b.c`)로 읽습니다. `reloadConfig()` 로 다시 읽고 `saveConfig()` 로 저장합니다.
- 설정 파일은 `configFolder()`(`plugins/<이름>/`)에, 플러그인이 생성하는 데이터는 `dataFolder()` 에 저장합니다. 서버 설정 `plugins.data-root` 를 지정하면 데이터 폴더만 다른 위치로 분리됩니다.
- `tasks()` 의 `runGlobal`·`runRegion`·`runAsync` 로 예약한 작업은 플러그인이 비활성화될 때 함께 취소됩니다. 어떤 스레드를 사용해야 하는지는 [스레드와 스케줄러](api:threading)에서 설명합니다.
- `logger()` 는 `[이름] 메시지` 형식으로 서버 로그에 기록합니다. 플러그인별 로그 수준은 `plugins.log-level.<이름>` 으로 지정합니다.
- 설정 API 는 YAML·TOML·JSON 을 같은 형태(`ConfigSection`)로 다루며, 주석을 유지한 채 원자적으로 저장합니다([데이터](api:data#설정-파일)).

## API 버전

서버는 `api-version` 을 서버의 API 버전(`ApiVersion.CURRENT`)과 비교합니다. 플러그인이 서버보다 새로운 API 를 요구하면 로드하지 않습니다. `api-version` 을 적지 않았거나 지원하는 최저 버전보다 낮으면 경고를 출력합니다. API 버전은 Minecraft 버전과 별개로 관리합니다.

제거 예정인 API 에는 `@DeprecatedApi(since, removeIn, replacement)` 가 붙습니다. 대체 API 가 먼저 제공되고, 기존 API 는 그 뒤로 최소 두 번의 마이너 버전 동안 유지됩니다. 폐기된 이벤트에 핸들러를 등록하면 서버가 경고를 한 번 출력합니다.

## 라이브러리

라이브러리를 jar 에 통째로 포함하지 않고, 설명 파일에 Maven 좌표만 적어 둘 수도 있습니다.

```yaml
libraries:
  - com.google.code.gson:gson:2.11.0
  - coordinate: org.xerial:sqlite-jdbc:3.46.0.0
    sha256: "9f0c…(64자리 소문자 16진수)"
```

서버 설정 `plugins.libraries.enabled=true` 일 때만 Maven Central 에서 라이브러리를 내려받아 해당 플러그인의 클래스로더에 연결합니다.

내려받은 jar 는 설명 파일의 `sha256`, 처음 내려받을 때 기록해 둔 잠금 파일, Maven Central 의 체크섬 순서로 검증합니다. 하나라도 일치하지 않으면 그 플러그인을 로드하지 않습니다. 관련 설정은 [서버 설정](guide:configuration#플러그인)에서 확인할 수 있습니다.

## 부트스트랩

레지스트리가 고정되기 전에 해야 하는 작업(데이터 팩 등록, 바이옴·차원 타입·마법부여 등록, 월드 생성 훅 등록)은 부트스트랩에서 처리합니다. 설명 파일에 `bootstrapper: com.example.MyBootstrap` 을 적고 `PluginBootstrap` 을 구현하세요.

```java
import org.domi.furnace.api.plugin.bootstrap.BootstrapContext;
import org.domi.furnace.api.plugin.bootstrap.PluginBootstrap;
import org.domi.furnace.api.plugin.lifecycle.LifecycleEvents;

public final class MyBootstrap implements PluginBootstrap {

    @Override
    public void bootstrap(BootstrapContext context) {
        // jar 안의 datapack/ 폴더(pack.mcmeta 포함)를 데이터 팩으로 알린다
        context.lifecycle().register(LifecycleEvents.DATAPACK_DISCOVERY,
                packs -> packs.discover("datapack", "core"));
        // 태그에 항목 더하기
        context.lifecycle().register(LifecycleEvents.GAME_REGISTRIES,
                game -> game.addToTag("minecraft:block", "minecraft:mineable/pickaxe", "minecraft:glass"));
    }
}
```

부트스트랩 단계에서는 서버 파사드(`Furnace`)를 아직 사용할 수 없습니다. 예외가 발생하면 그 플러그인은 로드되지 않으며, 부트스트랩에서 등록한 항목도 모두 취소됩니다. 등록할 수 있는 항목은 [레지스트리와 데이터 팩](api:registries)과 [월드 생성](api:worldgen)에서 설명합니다.

## 개발 모드

플러그인 하나는 서버를 끄지 않고 다시 불러올 수 있습니다. 코드를 고치면서 반복할 때는 `furnace.properties` 에서 `plugins.dev-mode=true` 를 켜세요. jar 의 사본을 불러오므로 서버가 켜진 채로 원본 jar 를 덮어쓸 수 있습니다.

- 콘솔이나 권한 레벨 3 이상에서 `/reload plugin <이름>`(또는 `/plugins reload <이름>`)을 실행하거나, 코드에서 `server().plugins().reload(name)` 을 호출합니다.
- `plugins.dev-mode.auto-reload=true` 를 함께 설정하면 `plugins/*.jar` 파일이 바뀔 때 자동으로 다시 불러옵니다. 파일 복사가 끝날 때까지 기다린 뒤 불러옵니다.
- 대상 플러그인과 함께, 그 플러그인을 `depend`·`softdepend` 로 지정했거나 실제로 그 클래스를 사용하는 플러그인도 다시 불러옵니다. 관계없는 플러그인에는 영향이 없습니다.
- 이전 클래스로더가 회수되지 않으면(다른 플러그인의 static 필드, 종료되지 않은 스레드 등) 경고를 출력합니다.

개발 모드는 운영 서버에서 켜지 마세요.

## 플러그인 채널

클라이언트 모드나 프록시와 플러그인 메시지를 주고받으려면 채널을 등록하세요.

```java
import org.domi.furnace.api.event.Listener;
import org.domi.furnace.api.event.Subscribe;
import org.domi.furnace.api.event.player.PluginMessageEvent;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class ChannelPlugin extends FurnacePlugin implements Listener {

    @Override
    public void onEnable() {
        server().registerPluginChannel(this, "example:sync");
        server().events().register(this, this);
    }

    @Subscribe
    public void onMessage(PluginMessageEvent e) {
        if (e.channel().equals("example:sync")) {
            logger().info(e.player().name() + " 에게서 " + e.data().length + "바이트");
        }
    }
}
```

## 그 밖의 형식

- 부트스트랩 이전 단계의 정보는 `PluginContext`, 부트스트랩 훅의 등록 창구는 `LifecycleEventManager`·`LifecycleEventType`·`LifecycleEventHandler`, 데이터 팩 등록 창구는 `DatapackRegistrar` 입니다.
- `PluginFormat` 은 다른 플러그인 형식(예: Bukkit·Paper)을 읽는 어댑터가 구현하는 창구이고, `ClassTransformer` 는 그 어댑터가 클래스를 올리기 전에 바꿀 때 씁니다. `CompatGap` 은 호환 계층이 모은 "아직 없는 기능" 기록입니다. 일반 플러그인은 사용할 일이 없습니다.

## 관련 레퍼런스

- [플러그인](ref:plugin) — `FurnacePlugin`·`PluginDescription`·`PluginTasks`·부트스트랩·수명주기 훅
- [서버·플러그인 진입점](ref:core) — `Furnace`·`ApiVersion`·`DeprecatedApi`
- [설정 파일](ref:config)
