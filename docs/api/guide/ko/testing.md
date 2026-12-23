+++
title = "플러그인 테스트"
description = "실제 Furnace 서버를 JUnit 안에서 실행해 플러그인을 테스트하는 furnace-test."
+++

`furnace-test` 는 플러그인을 **실제 Furnace 서버 위에서** JUnit 으로 테스트합니다. 가짜 서버가 아니라 운영 서버와 같은 코드가 하나의 JVM 안에서 실행됩니다. 운영 서버와 다른 점은 두 가지뿐입니다.

- **메모리 월드**: 평지 오버월드 하나만 있습니다. 청크를 디스크에 쓰지 않고 테스트가 만진 청크는 내리지도 않습니다. 바꾼 블록은 서버를 닫으면 남지 않습니다. 설정과 플레이어 데이터는 임시 폴더에 저장했다가 서버를 닫을 때 삭제합니다.
- **정해진 틱**: 서버가 스스로 시간을 흘려보내지 않습니다. 테스트에서 `tick(n)` 을 호출할 때만 틱이 진행되며, 모든 region 이 해당 틱을 끝내야 `tick(n)` 이 반환됩니다.

## 의존성 추가

```kotlin
// build.gradle.kts
repositories { mavenLocal(); mavenCentral() }
dependencies {
    compileOnly("org.domi.furnace:furnace-api:1.21.1-SNAPSHOT")
    testImplementation("org.domi.furnace:furnace-test:1.21.1-SNAPSHOT")
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
tasks.test { useJUnitPlatform() }
```

Furnace 저장소에서 `./gradlew -PskipOracle=true publishToMavenLocal` 을 실행하면 `furnace-api`·`furnace-server`·`furnace-test` 가 로컬 Maven 저장소에 배포됩니다.

## 테스트 작성하기

아래 예제는 JUnit 과 `furnace-test` 가 필요하므로 이 사이트의 컴파일 검사에서는 제외됩니다.

```java no-check
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestExtension;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

class MyPluginTest {

    @RegisterExtension
    final FurnaceTestExtension furnace = FurnaceTestExtension.with(b -> b.plugin(MyPlugin.class));

    @Test
    void greetsOnJoin(FurnaceTestServer server) {
        TestPlayer steve = server.join("Steve");             // 실제 접속 흐름(핸드셰이크 → 로그인 → 구성 → 플레이)
        steve.awaitMessage(s -> s.contains("Welcome"));       // 입장 이벤트에서 보낸 메시지

        steve.command("/home set");                           // 서버가 처리한 뒤 돌아온다
        assertTrue(steve.messageLines().contains("Home set."));

        server.tick(20 * 5);                                  // 정확히 100틱
        assertEquals(1, server.plugin(MyPlugin.class).reminders());
    }

    @Test
    void placesBlock(FurnaceTestServer server) {
        var world = server.overworld();
        var pos = new BlockPos(0, -60, 0);
        assertTrue(server.await(world.setBlock(pos, BlockData.of("minecraft:stone"))));
        assertEquals("minecraft:stone", server.onRegion(pos, () -> world.blockNow(pos).orElseThrow().type()));
        assertTrue(server.execute("fill 0 -60 0 2 -60 2 minecraft:glass").success());
    }
}
```

확장(Extension)을 쓰지 않고 `try (var server = FurnaceTestServer.builder().plugin(MyPlugin.class).start()) { … }` 처럼 서버를 직접 시작해도 됩니다.

## 플러그인 로드하기

| 방법 | 사용하는 경우 |
|---|---|
| `plugin(MyPlugin.class)` | 일반적으로 이 방법을 사용합니다. 테스트 클래스패스에서 설명 파일과 리소스를 찾아 운영 서버와 같은 순서(부트스트랩 → `onLoad` → `onEnable`)로 플러그인을 활성화합니다. 메인 클래스가 테스트 코드와 같은 클래스이므로 `server.plugin(MyPlugin.class)` 로 바로 가져와 사용할 수 있습니다 |
| `pluginJar(path)` | 빌드한 jar 를 운영 서버처럼 별도의 클래스로더로 로드합니다. 의존하는 플러그인의 jar 도 함께 로드해야 할 때 사용합니다 |

플러그인을 로드하거나 활성화하는 데 실패하면 서버 시작이 중단됩니다. `failFast(false)` 를 지정하면 이 동작을 끌 수 있습니다.

## 틱과 대기

- `tick()`·`tick(n)`: 한 틱은 전역 예약 작업, 전역 틱(시간·날씨·월드 경계), 모든 region 틱의 순서로 진행됩니다. `runLater(10)` 으로 예약한 작업은 정확히 10번째 `tick()` 에서 실행됩니다.
- 틱과 틱 사이에도 서버 스레드는 작업 대기열을 처리합니다. 그래서 블록 읽기·쓰기 같은 API 가 반환하는 future 는 틱을 진행하지 않아도 완료되며, `server.await(future)` 로 기다리면 됩니다.
- `onRegion(pos, …)` 은 해당 위치를 담당하는 region 스레드에서, `onGlobal(…)` 은 전역 스레드에서 코드를 실행합니다. 동기 API(`blockNow` 등)를 테스트할 때 사용합니다.
- `loadChunk(x, z)` 로 청크를 로드합니다. 처음에는 스폰 주변 3×3 청크가 로드되어 있습니다.
- 실제 시간으로는 아무것도 진행되지 않습니다. `Thread.sleep` 을 호출해도 시간·반복 작업·몹은 그대로입니다.

## 테스트용 플레이어

`server.join(name)` 은 루프백 소켓을 통해 실제로 접속합니다.

- `command(…)`·`chat(…)`·`moveTo(x, y, z, onGround)`·`sendPacket(…)` 은 서버가 처리를 마칠 때까지 기다린 뒤 반환하므로, 바로 다음 줄에서 결과를 확인해도 됩니다. 다만 이동처럼 서버가 다음 틱에 반영하는 동작은 `tick()` 을 호출한 뒤에 확인하세요.
- `messages()`·`messageLines()`·`actionBars()` 로 받은 메시지를 읽고, `awaitMessage(조건)` 으로 비동기로 도착하는 메시지를 기다릴 수 있습니다.
- `received(PacketTypes.Clientbound.X)` 와 `awaitPacket(…)` 으로 이 플레이어가 실제로 받은 패킷을 읽을 수 있습니다. 다른 플러그인이 수정하거나 취소한 뒤 소켓으로 전달된 패킷이 그대로 들어옵니다.
- 테스트용 플레이어는 처음에는 OP 가 아닙니다. OP 권한은 `server.execute("op Steve")` 로 부여하세요.
- 운영 서버와 같은 도배 방지 기능이 켜져 있습니다. 틱을 진행하지 않고 채팅을 열 번 넘게 보내면 제한됩니다.

## 명령과 콘솔

`server.execute("give Steve diamond")` 는 콘솔(권한 레벨 4)로 명령을 끝까지 실행하고, 성공 여부·결과 값·실행하는 동안 콘솔에 출력된 글을 반환합니다. `consoleMessages()` 는 서버를 시작한 때부터 콘솔에 출력된 모든 메시지를 반환합니다.

## 서버 설정

`FurnaceTestServer.builder()` 에서 `flatLayers(…)`·`generator(…)`·`seed`·`gameMode`·`difficulty`·`gameRule(…)`·`viewDistance`·`spawnChunkRadius`·`regionThreads`·`serverProperty(…)`·`timeout(ms)`·`directory(path)` 를 설정할 수 있습니다. `regionThreads` 를 늘려도 틱 결과는 같습니다.

## 제한 사항

- 오버월드 하나만 실행합니다. 네더·엔드·추가 월드는 없습니다.
- 바닐라 데이터 팩을 읽지 않습니다. 그래서 태그·전리품·레시피는 서버에 내장된 목록만 사용할 수 있고, 데이터 팩 함수도 사용할 수 없습니다.
- 서버를 둘 이상 동시에 실행할 수 없습니다. JUnit 병렬 실행을 켜지 말고 테스트를 차례로 실행하세요.
