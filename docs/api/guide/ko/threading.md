+++
title = "스레드와 스케줄러"
description = "데이터를 소유한 스레드가 무엇인지, 작업을 알맞은 스레드로 넘기는 방법, 동기·비동기 API 를 고르는 기준."
+++

Furnace 는 월드를 region 으로 나눠 여러 스레드에서 동시에 틱을 처리합니다. 그래서 플러그인이 지켜야 할 규칙은 하나입니다. **블록과 엔티티는 그것을 소유한 스레드에서만 다룹니다.** 규칙을 어기면 데이터가 조용히 손상되는 대신 그 자리에서 `ThreadOwnershipException` 이 발생합니다.

## 스레드 종류

| 스레드 | 소유하는 것 | 여기서 실행되는 것 |
|---|---|---|
| **region 스레드** | 해당 region 의 청크·블록·엔티티·플레이어 | 블록·엔티티 이벤트, region 작업 |
| **전역 스레드** | 시간·날씨·월드 경계·명령 대기열 | `onLoad`·`onEnable`, 명령 실행, 접속·입장·퇴장 이벤트, 전역 작업 |
| **연결 스레드** | 해당 플레이어의 네트워크 연결 | 핸드셰이크·로그인 검사 이벤트, 패킷 리스너 |
| **비동기 실행기** | 없음 | 파일·DB·HTTP 처럼 오래 걸려서 다른 작업을 막을 수 있는 작업 |

region 에는 고정된 스레드가 없습니다. 틱마다 워커 스레드 하나가 그 region 을 맡아 처리합니다. 따라서 "어느 스레드인가"가 아니라 "지금 그 region 을 처리하고 있는 스레드인가"를 확인해야 합니다.

## 작업을 보낼 곳

| 하려는 작업 | 사용할 것 |
|---|---|
| 특정 위치 주변의 블록·엔티티 | `world.scheduler(pos)` 또는 `server().scheduler().region(RegionPos)` |
| 엔티티 하나(엔티티가 움직여도 따라감) | `entity.entityScheduler()` |
| 월드 전체·플러그인 상태 | `server().scheduler().global()` |
| 파일·DB·HTTP | `server().asyncExecutor()` 또는 `tasks().runAsync(...)` |

모든 스케줄러는 같은 인터페이스(`TaskScheduler`)를 사용합니다.

- `execute` 와 `submit` 은 결과를 `CompletableFuture` 로 반환합니다.
- `runLater`·`runAtFixedRate` 는 작업을 취소할 수 있는 핸들을 반환합니다.
- 지연 시간의 단위는 틱입니다.

```java
import org.domi.furnace.api.command.CommandSender;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.World;

public final class PillarPlugin extends FurnacePlugin {

    @Override
    public void onEnable() {
        // 명령은 전역 스레드에서 실행된다
        server().commands().register(this, "pillar", (CommandSender sender, String[] args) -> {
            if (!(sender instanceof Player player)) return;
            World world = player.world();
            BlockPos base = player.location().blockPos().offset(2, 0, 0);

            // 해당 위치를 소유한 region 스레드로 넘긴다. 이 안에서는 동기 API 를 쓸 수 있다
            world.scheduler(base).execute(() -> {
                for (int y = 0; y < 5; y++) {
                    world.block(base.offset(0, y, 0)).set(BlockData.of("minecraft:gold_block"));
                }
            }).thenRun(() -> player.sendMessage(Text.text("기둥을 세웠습니다")));
        });
    }
}
```

## 비동기 API 와 Now API

월드와 엔티티 API 는 대부분 두 가지 형태로 제공됩니다.

| 형태 | 예 | 호출할 수 있는 스레드 |
|---|---|---|
| 비동기 | `world.setBlock(pos, data)`, `entity.teleport(to)` | 아무 스레드. 소유 스레드에서 실행되며, 결과는 `CompletableFuture` 로 받습니다 |
| 동기(`…Now`, `Block.set`) | `world.blockNow(pos)`, `entity.teleportNow(to)` | 소유 스레드에서만. 결과를 바로 반환합니다 |

이벤트 핸들러는 대개 해당 블록이나 엔티티의 소유 스레드에서 실행되므로 동기 API 를 바로 사용할 수 있습니다. 소유 스레드인지 확실하지 않다면 비동기 API 를 사용하세요.

```java
import org.domi.furnace.api.event.Listener;
import org.domi.furnace.api.event.Subscribe;
import org.domi.furnace.api.event.block.BlockBreakEvent;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class BedrockGuard extends FurnacePlugin implements Listener {

    @Override
    public void onEnable() {
        server().events().register(this, this);
    }

    @Subscribe
    public void onBreak(BlockBreakEvent e) {
        // 블록 이벤트는 해당 블록을 소유한 region 스레드에서 호출된다. 바로 아래 블록도 동기 API 로 읽을 수 있다
        if (e.liveBlock().relative(0, -1, 0).type().equals("minecraft:bedrock")) {
            e.setCancelled(true);   // 기반암 바로 위 블록은 부수지 못하게 한다
        }
    }
}
```

## 엔티티 핸들은 스냅샷입니다

`Entity`·`Player` 핸들은 만들어진 순간의 값(위치·이름 등)을 담고 있습니다. 현재 값이 필요하면 다음 중 하나를 사용하세요.

- `refresh()` 로 새 핸들을 받습니다.
- 소유 스레드에서 `stateNow()` 로 현재 상태를 읽거나 변경합니다.

엔티티를 계속 따라가며 처리하는 작업은 `entityScheduler()` 를 사용하세요. 엔티티가 다른 region 으로 이동하면 작업도 함께 이동하고, 엔티티가 사라지면 `retired` 콜백이 호출됩니다.

```java
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.sched.ScheduledTask;

public final class Glow {

    /** 엔티티를 5초 동안 빛나게 한다. 엔티티가 어느 region 에 있든 그 region 의 스레드에서 실행된다. */
    public static ScheduledTask glowFor5s(Entity entity) {
        entity.entityScheduler().execute(
                () -> entity.stateNow().ifPresent(s -> s.setGlowingTag(true)),
                () -> { }, 0);
        return entity.entityScheduler().runDelayed(
                () -> entity.stateNow().ifPresent(s -> s.setGlowingTag(false)),
                () -> { }, 100);
    }
}
```

## 기다리지 말고 이어 붙이기

틱 스레드(전역·region)에서 다른 스레드의 결과를 `get()`·`join()` 으로 기다리면, 서로가 서로를 기다리다 멈출 수 있습니다(데드락). 전역 스레드에서 전역 작업의 결과를 기다리는 것처럼 반드시 멈추는 경우에는 서버가 즉시 `IllegalStateException` 을 발생시킵니다. 결과는 `thenAccept`·`thenCompose` 로 이어 붙여서 처리하세요.

```java
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

public final class StatsPlugin extends FurnacePlugin {

    /** DB 에서 읽고(비동기 실행기), 결과를 해당 플레이어에게 알린다. 어느 스레드도 막지 않는다. */
    void showStats(Player player) {
        CompletableFuture
                .supplyAsync(() -> loadKills(player.uniqueId()), server().asyncExecutor())
                .thenAccept(kills -> player.sendMessage(Text.text("처치 수: " + kills)));
    }

    private int loadKills(java.util.UUID id) {
        return 0; // 실제로는 DB 조회
    }
}
```

## 소유 확인

- `server().scheduler().isTickThread()`: 현재 스레드가 전역 틱 스레드나 region 틱 스레드인지 확인합니다.
- `entity.isOwnedByCurrentThread()`: 현재 스레드가 해당 엔티티를 소유한 region 스레드인지 확인합니다.
- `Owned<T>`·`ThreadOwner`: 플러그인이 직접 관리하는 값을 특정 스레드의 소유로 지정합니다. 다른 스레드에서 꺼내면 테스트 중(assertion 활성화)에는 즉시 실패합니다.

## Bukkit 플러그인과의 관계

Bukkit 플러그인의 동기 작업은 전역 스레드에서 실행되며, 그 안에서 블록이나 엔티티를 다루면 서버가 해당 region 을 잠시 빌려 씁니다([동작 방식](guide:compatibility#동작-방식)). Furnace 플러그인은 region 을 빌릴 필요가 없습니다. 처음부터 알맞은 스레드로 작업을 넘기므로 region 들이 서로를 기다리지 않습니다.

## 관련 레퍼런스

- [스케줄러](ref:sched) — `FurnaceScheduler`·`TaskScheduler`·`GlobalScheduler`·`RegionPos`
- [스레드 소유권](ref:concurrent) — `Owned`·`ThreadOwner`·`ThreadOwnershipException`
- [엔티티](ref:entity) — `Entity`·`EntityScheduler`·`EntityState`
