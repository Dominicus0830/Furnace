+++
title = "이벤트"
description = "이벤트 핸들러 등록, 우선순위와 취소, 이벤트가 호출되는 스레드, 원인 체인, 접속 단계 이벤트."
+++

서버에서 일어나는 일(블록 부수기, 몹 생성, 채팅, 접속 등)은 이벤트로 플러그인에 알려집니다. 핸들러는 이벤트의 내용을 읽고, 수정하고, 취소할 수 있습니다. 어떤 이벤트가 있는지는 [이벤트 전체 목록](api:event-list)에서 볼 수 있습니다.

## 핸들러 등록

등록하는 방법은 두 가지입니다. `Listener` 를 구현하고 메서드에 `@Subscribe` 를 붙이는 방법과, 람다로 바로 구독하는 방법입니다.

```java
import org.domi.furnace.api.event.EventPriority;
import org.domi.furnace.api.event.Listener;
import org.domi.furnace.api.event.Subscribe;
import org.domi.furnace.api.event.block.BlockPlaceEvent;
import org.domi.furnace.api.event.player.PlayerJoinEvent;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.NamedTextColor;

public final class WelcomePlugin extends FurnacePlugin implements Listener {

    @Override
    public void onEnable() {
        // 1) @Subscribe 메서드를 한꺼번에 등록
        server().events().register(this, this);

        // 2) 람다로 등록. 우선순위와 "취소된 이벤트는 받지 않기"를 직접 지정한다
        server().events().subscribe(this, BlockPlaceEvent.class, EventPriority.HIGH, true, e -> {
            if (e.placedType().equals("minecraft:tnt")) e.setCancelled(true);
        });
    }

    @Subscribe(priority = EventPriority.LOW)
    public void onJoin(PlayerJoinEvent e) {
        e.joinMessage(Text.text("+ " + e.player().name(), NamedTextColor.GREEN));
    }
}
```

- 상위 타입으로 등록하면 하위 이벤트도 받습니다. 예를 들어 `PlayerEvent` 로 등록하면 모든 플레이어 이벤트를 받습니다.
- 플러그인이 비활성화되면 등록이 모두 해제됩니다. 직접 해제하려면 `subscribe` 가 반환한 `EventSubscription.unsubscribe()` 를 호출합니다.
- 핸들러가 하나도 없는 이벤트는 서버가 이벤트 객체를 만들지 않습니다. 따라서 사용하지 않는 이벤트에는 비용이 들지 않습니다.

## 우선순위와 취소

핸들러는 `LOWEST` → `LOW` → `NORMAL` → `HIGH` → `HIGHEST` → `MONITOR` 순서로 호출됩니다(Bukkit 과 같습니다). `MONITOR` 는 결과를 관찰만 하는 단계이며, 이 단계의 핸들러가 취소 상태를 바꾸면 서버가 경고를 출력합니다.

`Cancellable` 이벤트를 취소하면 **그 동작으로 발생할 상태 변경이 하나도 일어나지 않습니다.** 블록·아이템·체력·허기·내구도가 모두 그대로 유지됩니다.

클라이언트 화면에 먼저 표시된 결과(설치한 블록, 줄어든 아이템 등)는 서버가 자동으로 원래대로 되돌립니다. 따라서 플러그인에서 인벤토리를 다시 보내는 코드를 작성할 필요가 없습니다.

## 어느 스레드에서 호출되나

| 이벤트 | 스레드 | 핸들러에서 할 수 있는 것 |
|---|---|---|
| 블록·엔티티·인벤토리·월드 이벤트(대부분), 리스폰·언어 변경·리소스 팩 응답 | 해당 블록·엔티티를 소유한 region 스레드 | 해당 위치의 블록·엔티티를 동기 API 로 바로 읽고 쓸 수 있습니다 |
| 서버 이벤트(명령, 플러그인 활성화·비활성화 등) | 전역 스레드 | 전역 상태를 다룰 수 있습니다. 월드는 스케줄러로 넘깁니다 |
| 입장·퇴장(`PlayerAdmitEvent`·`PlayerCreateEvent`·`PlayerSpawnLocationEvent`·`PlayerJoinEvent`·`PlayerQuitEvent`), 플러그인 채널·메시지, 채팅 명령 | 전역 스레드 | 월드는 스케줄러로 넘기거나 `openRegionAccess` 구간에서 바로 다룹니다 |
| 핸드셰이크·로그인 검사(`PlayerHandshakeEvent`·`PlayerLoginEvent`) | 해당 플레이어의 연결 스레드 | 월드·엔티티는 스케줄러로 넘깁니다 |
| 이름이 `Async` 로 시작하는 이벤트 | 그 밖의 스레드 | 블로킹 작업(DB 등)을 실행해도 됩니다. 월드·엔티티는 스케줄러로 넘깁니다 |

각 이벤트가 호출되는 스레드는 [이벤트 레퍼런스](ref:event)의 설명에 나와 있습니다. 이 규칙이 생긴 배경은 [스레드와 스케줄러](api:threading)에서 설명합니다.

## 원인 체인

블록이 부서지거나 엔티티가 피해를 받을 때 "누가 이 일을 일으켰는가"를 추적할 수 있습니다. `Caused` 를 구현한 이벤트는 `causeChain()` 을 제공합니다. 체인의 맨 앞이 가장 직접적인 원인이고, 맨 뒤가 가장 근본적인 원인입니다.

예를 들어 플레이어가 TNT 를 점화하고 그 TNT 가 다른 TNT 를 터뜨렸다면, 두 번째 폭발의 원인 체인은 `TNT 폭발 ← TNT 폭발 ← 플레이어 점화` 입니다.

```java
import org.domi.furnace.api.event.Listener;
import org.domi.furnace.api.event.Subscribe;
import org.domi.furnace.api.event.entity.EntityExplodeEvent;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class GriefLog extends FurnacePlugin implements Listener {

    @Override
    public void onEnable() {
        server().events().register(this, this);
    }

    @Subscribe(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        // 폭발을 일으킨 가장 가까운 플레이어(없으면 자연 발생)
        e.causeChain().player().ifPresent(p ->
                logger().info(p.name() + " 의 폭발로 블록 " + e.blocks().size() + "개가 부서집니다: " + e.causeChain()));
    }
}
```

원인을 기록하는 데에는 비용이 들기 때문에, 서버는 원인 정보가 담긴 이벤트를 구독한 핸들러가 있을 때만 원인을 추적합니다.

## 접속 단계 이벤트

플레이어 한 명이 접속하는 동안 아래 이벤트가 순서대로 호출됩니다. 모든 이벤트가 같은 `PlayerConnection` 객체를 제공하므로, 단계 사이에 정보를 이어서 사용할 수 있습니다.

| 순서 | 이벤트 | 스레드 | 용도 |
|---|---|---|---|
| 1 | `PlayerHandshakeEvent` | 연결 스레드 | 접속 주소(가상 호스트)·버전으로 걸러내기 |
| 2 | `AsyncPlayerPreLoginEvent` | 접속 전용 스레드 | 인증 후 DB 조회, 접속 거부 |
| 3 | `PlayerLoginEvent` | 연결 스레드 | 밴·화이트리스트·인원 제한 검사 결과 변경 |
| 4 | `PlayerAdmitEvent` | 전역 스레드 | Player 객체가 처음 생긴 시점. 권한을 보고 검사 결과 변경(만석일 때 들여보내기 등) |
| 5 | `AsyncPlayerConfigureEvent` | 접속 전용 스레드 | 로그인 성공 직전. 데이터 미리 읽기, 접속 거부(30초 안에 끝내야 합니다) |
| 6 | `PlayerCreateEvent` | 전역 스레드 | 저장 데이터를 읽고 월드에 들어가기 직전. 여기서 부여한 권한은 처음 전송되는 명령 목록부터 반영됩니다 |
| 7 | `PlayerSpawnLocationEvent` | 전역 스레드 | 처음 나타날 위치·차원 변경 |
| 8 | `PlayerJoinEvent` | 전역 스레드 | 입장 메시지 변경 |

2번과 5번은 블로킹 작업을 해도 되는 전용 스레드에서 호출됩니다. 따라서 DB 응답을 기다려도 다른 접속이 지연되지 않습니다.

```java
import org.domi.furnace.api.event.Listener;
import org.domi.furnace.api.event.Subscribe;
import org.domi.furnace.api.event.player.AsyncPlayerPreLoginEvent;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

public final class MaintenanceGate extends FurnacePlugin implements Listener {

    @Override
    public void onEnable() {
        server().events().register(this, this);
    }

    @Subscribe
    public void onPreLogin(AsyncPlayerPreLoginEvent e) {
        // 이 스레드는 블로킹해도 된다. 실제로는 DB 에서 허용 목록을 읽는다
        boolean allowed = isStaff(e.uniqueId());
        if (!allowed) {
            e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_WHITELIST, Text.text("점검 중입니다"));
        }
    }

    private boolean isStaff(java.util.UUID id) {
        return false;
    }
}
```

퇴장 이유는 `PlayerQuitEvent.reason()` 으로 확인합니다. 플레이어가 직접 나간 경우, 킥, 시간 초과, 잘못된 패킷, 서버 종료를 구분할 수 있습니다.

## 채팅

`AsyncChatEvent` 는 채팅 전용 스레드에서 호출되며, 한 플레이어의 채팅은 보낸 순서대로 하나씩 처리됩니다. 이 이벤트로 다음 작업을 할 수 있습니다.

- 메시지 변경: `message(Text)`
- 받는 사람 지정: `recipients()`
- 받는 사람마다 다른 서식 적용: `renderer(...)`

서식을 바꾸면 서명 없는 메시지로 전송됩니다.

## 이벤트에 값 붙이기

같은 이벤트를 받는 여러 핸들러가 무거운 계산 결과를 공유하려면 `EventSlot` 을 사용하세요. 키 객체가 곧 접근 권한이므로 다른 플러그인의 값과 섞이지 않으며, 값은 이벤트 객체와 함께 사라집니다.

```java
import org.domi.furnace.api.event.EventSlot;
import org.domi.furnace.api.event.block.BlockBreakEvent;

public final class Shared {

    static final EventSlot<String> REGION = new EventSlot<>("region-name");

    static String regionOf(BlockBreakEvent e) {
        return REGION.computeIfAbsent(e, ev -> "arena-" + (ev.pos().x() >> 9));   // 처음 한 번만 계산한다
    }
}
```

취소된 이벤트라면 `cancelledBy()` 로 어느 플러그인이 취소했는지 알 수 있습니다. 보호 검사처럼 실제 동작 없이 "해도 되는가"만 묻는 이벤트는 `isSimulated()` 가 참이며, `MONITOR` 핸들러는 불리지 않습니다. 기록을 남기거나 상태를 바꾸는 핸들러는 이 값을 확인하세요([플레이어](api:players#여기서-해도-되나-묻기)).

## 직접 만든 이벤트

`Event` 를 상속해 이벤트를 만들고 `server().events().call(event)` 로 발생시킵니다. 취소할 수 있게 하려면 `Cancellable` 을 구현합니다. 어느 스레드에서든 발생시킬 수 있는 이벤트라면 생성자에서 `super(true)` 를 호출해 비동기 이벤트로 지정합니다.

```java
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class Arena extends FurnacePlugin {

    public static final class ArenaJoinEvent extends Event implements Cancellable {
        private final Player player;
        private boolean cancelled;

        public ArenaJoinEvent(Player player) { this.player = player; }

        public Player player() { return player; }

        @Override public boolean isCancelled() { return cancelled; }

        @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
    }

    boolean join(Player player) {
        ArenaJoinEvent event = new ArenaJoinEvent(player);
        server().events().call(event);
        return !event.isCancelled();
    }
}
```

## 관련 레퍼런스

- [이벤트](ref:event) — 모든 이벤트(블록·엔티티·인벤토리·플레이어·서버·탈것·월드)와 원인 체인
- [연결](ref:net) — `PlayerConnection`·`ConnectionPhase`·`QuitReason`
