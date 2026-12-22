+++
title = "저장 백엔드"
description = "월드의 청크·엔티티·POI 와 플레이어 데이터를 플러그인이 만든 저장소에 두기, 백업."
+++

월드와 플레이어 데이터는 기본적으로 바닐라와 같은 파일에 저장됩니다. 저장 백엔드를 등록하면 그 바이트를 데이터베이스나 메모리에 둘 수 있습니다. 미니게임의 일회용 월드, 템플릿 월드의 빠른 복제, 여러 서버가 함께 쓰는 플레이어 데이터 같은 곳에 사용합니다. 서버가 읽고 쓰는 내용과 때(자동 저장, 퇴출, 종료)는 바닐라와 같고, 바뀌는 것은 바이트를 두는 곳뿐입니다.

## 등록하기

백엔드는 월드를 만들기 전에 알려야 하므로 [부트스트랩](api:plugin-basics#부트스트랩)에서 `LifecycleEvents.STORAGE` 에 등록합니다. 키는 `플러그인이름:이름` 형태로 만들어집니다.

```java
import org.domi.furnace.api.plugin.bootstrap.BootstrapContext;
import org.domi.furnace.api.plugin.bootstrap.PluginBootstrap;
import org.domi.furnace.api.plugin.lifecycle.LifecycleEvents;
import org.domi.furnace.api.storage.MemoryChunkStorage;
import org.domi.furnace.api.storage.MemoryPlayerStorage;

public final class ArenaStorage implements PluginBootstrap {

    @Override
    public void bootstrap(BootstrapContext context) {
        context.lifecycle().register(LifecycleEvents.STORAGE, registrar -> {
            registrar.worldStorage("arena", world -> new MemoryChunkStorage());
            registrar.playerStorage("players", mainWorldDir -> new MemoryPlayerStorage());
        });
    }
}
```

`MemoryChunkStorage`·`MemoryPlayerStorage` 는 메모리에만 두는 예제 구현입니다. 서버를 끄면 내용이 사라지므로 실제 서버에서는 직접 구현한 저장소를 반환하세요. `MemoryChunkStorage.copyOf(template)` 로 템플릿 월드를 빠르게 복제할 수 있습니다.

## 어느 월드에 쓸지 고르기

| 대상 | 고르는 곳 |
|---|---|
| 오버월드·네더·엔드 | `furnace.properties` 의 `world-storage.overworld`·`world-storage.the_nether`·`world-storage.the_end` |
| 추가 월드 | `WorldCreator.named("arena").storage("myplugin:arena")` |
| 플레이어 데이터·통계·발전 과제 | `furnace.properties` 의 `player-storage` |

- 키를 고르지 않으면 바닐라 파일을 씁니다.
- 고른 키를 등록한 플러그인이 없으면 그 월드는 열리지 않습니다. 기본 차원이면 서버가 시작하지 않습니다. 디스크로 몰래 열어 데이터가 갈라지는 일을 막기 위한 동작입니다.
- 추가 월드의 키는 그 월드 폴더에 함께 저장되어, 다음에 열 때도 같은 백엔드를 사용합니다.
- 이미 있는 월드의 키를 바꾸면 그 뒤로는 새 백엔드만 봅니다. 데이터를 옮기는 일은 플러그인이 해야 합니다.

## 구현 규칙

`ChunkStorage` 는 청크 하나를 압축하지 않은 NBT 바이트로 읽고 씁니다. 종류는 `CHUNK`(지형), `ENTITIES`, `POI` 세 가지입니다. `PlayerStorage` 의 종류는 `DATA`(압축하지 않은 NBT), `STATS`·`ADVANCEMENTS`(UTF-8 JSON)입니다.

- 여러 입출력 스레드가 동시에 부르므로 스레드에 안전해야 합니다. 같은 32×32 청크 지역의 호출은 순서대로 옵니다.
- 느려도 서버는 데이터를 버리지 않고 기다립니다.
- 읽기에 실패하면 잠시 쉬어 가며 다시 시도하고, 그래도 실패하면 그 청크는 올리지 않습니다. 새로 생성해 덮어쓰지 않습니다. 플레이어 데이터를 못 읽으면 접속을 거절합니다.
- `flush()` 는 `save-all flush` 와 종료 때 불리고, `close()` 는 마지막에 한 번 불립니다.

## 백업

`/furnace backup` 이 백엔드의 데이터도 담으려면 `beginBackup()` 을 구현합니다. 서버가 저장 순서를 맞추는 동안 불리므로(월드 백엔드는 틱을 잠시 붙잡은 상태) 여기서는 기준점만 잡고(예: 트랜잭션 시작), 실제 내보내기는 반환한 `StorageSnapshot` 의 `writeTo(directory)` 에서 합니다. 구현하지 않으면 경고를 남기고 백업에서 빠지며, 복원은 백엔드가 맡습니다.

level.dat, 지도·점수판 같은 `data/` 파일과 세션 잠금은 백엔드를 써도 월드 폴더에 남습니다. 플러그인이 꺼져도 이미 연 백엔드는 월드가 계속 사용합니다.

등록에 넘기는 공급자의 타입은 `WorldStorageProvider`·`PlayerStorageProvider` 이며, `open` 은 `WorldStorageContext`(월드 이름, 레벨 키, 시드, 폴더)를 받습니다.

## 관련 레퍼런스

- [저장](ref:storage) — `ChunkStorage`·`PlayerStorage`·`StorageSnapshot`·`MemoryChunkStorage`
- [수명주기 훅](ref:plugin) — `LifecycleEvents`·`StorageRegistrar`
