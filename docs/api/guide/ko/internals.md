+++
title = "서버 내부와 도구"
description = "버전 상수, 플러그인 실행 시간 측정(타이밍), 스레드 소유 값, 서버 내부 객체에 닿는 공식 다리 Internals, 수학 도구."
+++

## 버전 상수

`GameVersion` 은 이 API 가 따르는 Minecraft 버전을 컴파일 시점 상수로 제공합니다. 실행 중인 서버의 값은 `server().minecraftVersion()`·`server().version()` 으로 읽습니다.

```java
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class VersionInfo extends FurnacePlugin {

    @Override
    public void onEnable() {
        logger().info("API " + GameVersion.MINECRAFT + " (프로토콜 " + GameVersion.PROTOCOL
                + ", 데이터 " + GameVersion.DATA_VERSION + ") · 서버 " + server().minecraftVersion());
    }
}
```

## 실행 시간 측정

서버는 리스너·예약 작업·명령·생명주기 메서드(`onEnable` 등)가 쓴 시간을 플러그인별로 측정합니다(Bukkit 의 timings 에 해당). 운영자는 `/timings` 로 결과를 확인합니다([모니터링](guide:monitoring)). 플러그인이 자기 코드의 특정 구간을 직접 지정해 측정할 수도 있습니다.

```java
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.profiler.PluginProfiler;
import org.domi.furnace.api.profiler.Timing;

public final class PathCache extends FurnacePlugin {

    private Timing rebuild;

    @Override
    public void onEnable() {
        rebuild = server().profiler().timing(this, PluginProfiler.Kind.TASK, "경로 캐시 다시 만들기");
    }

    void rebuildCache() {
        long token = rebuild.start();
        try {
            // … 무거운 계산 …
        } finally {
            rebuild.stop(token);
        }
    }
}
```

`server().profiler().report()` 는 플러그인별 자체 실행 시간, 호출 횟수, region 스레드와 전역 스레드별 시간, 한 번의 실행으로 틱 예산을 넘긴 횟수를 돌려줍니다. 측정이 꺼져 있으면 `start`·`stop` 은 부담이 거의 없습니다.

## 스레드 소유 값

플러그인의 상태를 특정 스레드 소유로 감싸 두면, 다른 스레드에서 꺼내려 할 때 테스트 중(assertion 을 켠 경우)에 바로 실패합니다. 그래서 동시성 실수를 운영 전에 찾을 수 있습니다.

```java
import java.util.HashMap;
import java.util.Map;
import org.domi.furnace.api.concurrent.Owned;
import org.domi.furnace.api.concurrent.ThreadOwner;

public final class Scores {

    /** 전역 스레드에서만 접근하는 점수표. */
    static Owned<Map<String, Integer>> create(ThreadOwner globalThread) {
        return new Owned<>(new HashMap<>(), globalThread);
    }
}
```

소유 스레드가 아닌 곳에서 소유 스레드 전용 API(`…Now` 등)를 호출하면 운영 빌드에서도 `ThreadOwnershipException` 이 발생합니다.

## 서버 내부 객체

일반 API 와 NBT API 로 할 수 없는 일을 위한 공식 통로입니다. Furnace 서버 코드는 난독화되지 않은 일반 자바 코드이므로, 매핑·리맵·리플렉션 없이 서버 클래스를 직접 사용할 수 있습니다.

| 단계 | 대상 | 버전이 바뀌면 |
|---|---|---|
| 1 | 이벤트·스케줄러·월드·엔티티 같은 일반 API | 그대로 |
| 2 | NBT 데이터 API(`readNbt`·`editNbt`·`mergeNbt`, 블록 엔티티 NBT, [데이터](api:data#nbt)) | API 는 그대로이고, NBT 키 이름은 바닐라를 따릅니다 |
| 3 | `Internals` 로 꺼낸 서버 내부 객체 | `Internals` 는 그대로이지만, 꺼낸 내부 클래스는 바뀔 수 있습니다 |

서버 jar 는 `compileOnly(files("libs/furnace-server.jar"))` 로 의존성에 추가합니다. 아래 예제는 서버 jar 가 있어야 컴파일되므로, 이 사이트의 컴파일 검사 대상에서는 제외됩니다.

```java no-check
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.entity.Mob;

public final class SlowMobs extends FurnacePlugin {

    @Override
    public void onEnable() {
        Internals.get().requireMinecraft("1.21.1");     // 맞지 않는 서버에서는 이유가 분명한 오류로 켜지지 않는다
    }

    void slow(Entity entity) {
        // 아무 스레드에서 불러도 그 엔티티를 가진 region 스레드에서 돈다
        Internals.get().runWithEntity(entity, Mob.class, mob ->
                mob.attributes().get(Attribute.MOVEMENT_SPEED).setBaseValue(0.1));
    }
}
```

| 메서드 | 호출할 수 있는 곳 |
|---|---|
| `withEntity`·`runWithEntity` | 아무 스레드. 엔티티의 region 스레드에서 실행하고, 결과는 future 로 받습니다 |
| `entityNow`·`levelNow` | 이미 해당 region 스레드에서 실행 중일 때 |
| `withLevel(world, pos, …)` | 아무 스레드. 해당 위치의 region 에서 블록·빛·블록 엔티티를 다룹니다 |
| `withServer(…)` | 아무 스레드. 전역 스레드에서 게임 규칙·점수판 같은 서버 전체 상태를 다룹니다 |
| `wrapEntity`·`wrapWorld` | 내부 객체를 API 핸들로 다시 감쌉니다 |

- 타입이 맞지 않으면 오류 메시지에 실제 내부 클래스 이름이 표시됩니다.
- 꺼낸 객체를 다른 스레드로 가져가지 마세요. 다른 region 의 객체는 그 region 에서 다시 `with…` 메서드로 접근해야 합니다.
- 서버는 `Internals` 를 처음 사용한 플러그인의 이름을 로그에 한 번 남깁니다. 운영자가 서버 버전을 올릴 때 어떤 플러그인을 확인해야 하는지 알 수 있게 하기 위해서입니다.
- 내부 객체를 사용하는 코드를 플러그인 안의 한 클래스에 모아 두면, 새 버전에 맞출 때 그 파일만 고치면 됩니다.

## 수학 도구

`Vector3f`·`Quaternionf`·`Rotations` 는 디스플레이 엔티티의 변환이나 갑옷 거치대 자세처럼 메타데이터에 쓰는 값 타입입니다. 외부 수학 라이브러리 없이 [가상 엔티티](api:views#가상-엔티티와-npc)와 [패킷](api:packets#엔티티-메타데이터)에 바로 넣을 수 있습니다.

## 호환 어댑터용 내부 다리

`org.domi.furnace.api.internal` 에는 Bukkit·Paper 호환 계층이 서버에 붙기 위한 통로가 더 있습니다. 모두 **불안정**하며 버전마다 바뀔 수 있으므로 일반 플러그인은 쓰지 마세요. 필요한 기능이 일반 API 에 없다면 위의 `Internals` 를 사용하세요.

| 형식 | 쓰는 곳 |
|---|---|
| `ChunkInternals`·`BlockStateInternals`·`RegistryInternals` | 청크·블록 상태·레지스트리 읽기와 늦은 등록 |
| `ConnectionInternals`·`ChatInternals`·`ScoreboardInternals`·`StatsInternals`·`ServerLog` | 접속 파이프라인, 채팅 단계, 점수판, 통계, 로그 |
| `EntityOverrides`·`FeatureInternals`·`GeneratorInternals`·`ScratchWorlds` | 엔티티 하위 클래스, 지형 요소, 생성기, 임시 월드 |
| `OverridesVanillaCommands` | 명령이 같은 이름의 바닐라 명령보다 먼저임을 표시 |
| `UnsupportedVersionException` | 지원하지 않는 게임 버전에서 내부 접근을 쓸 때의 예외 |

`internal.port` 패키지(`PortBridges`·`PortGenerated`·`PortRandom`·`PortRefused`·`PluginMenuPort`)는 빌드 때 생성하는 NMS 연결 코드가 사용합니다. 아이템 컴포넌트의 저장 형식 변환(`ItemSupport`·`ItemComponentPatchDecoding`·`ItemComponentWireValue`)도 서버 구현을 위한 것입니다. `NbtType` 은 NBT 값의 종류를 나타내며 `NbtCompound.contains(key, type)` 등에서 씁니다.

## 관련 레퍼런스

- [서버 내부](ref:internal) — `Internals`
- [프로파일러](ref:profiler) — `PluginProfiler`·`Timing`
- [스레드 소유권](ref:concurrent) — `Owned`·`ThreadOwner`·`ThreadOwnershipException`
- [수학](ref:math) — `Vector3f`·`Quaternionf`·`Rotations`
