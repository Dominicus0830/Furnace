# 저장 백엔드 바꾸기 (점검 묶음 마, 2026-12-22)

플러그인이 월드의 청크·엔티티·POI 저장 위치를 바꿀 수 있다. 메모리 월드, DB 에 둔 월드, 템플릿 월드 빠른 복제(미니게임) 같은 쓰임이다.
Paper 에는 이 길이 없어 Slime 계열은 서버 포크를 만든다.

**백엔드를 고르지 않은 월드는 바닐라 지역 파일(.mca) 경로 그대로다** — 붙이는 칸 하나(`RegionFileStore.backend`)가 비어 있는지 보는 것 말고는 코드가 같다.
백엔드를 고른 월드도 서버가 읽고 쓰는 내용(청크 NBT)과 때(자동 저장·퇴출·종료)는 바닐라와 같다. 바뀌는 것은 바이트를 두는 곳뿐이다.

## 1. 등록 — 부트스트랩의 `LifecycleEvents.STORAGE`

```java
public final class DbBoot implements PluginBootstrap {
    @Override
    public void bootstrap(BootstrapContext ctx) {
        ctx.lifecycle().register(LifecycleEvents.STORAGE, reg ->
                reg.worldStorage("arena", world -> new MyDbChunkStorage(world.worldName())));   // 키 = "<플러그인 namespace>:arena"
    }
}
```

- 월드젠 훅(`WORLD_GENERATION`) 다음, 서버가 월드를 만들기 전에 한 번 돈다. 그래서 기본 차원(오버월드·네더·엔드)도 첫 청크부터 백엔드를 쓸 수 있다.
- `WorldStorageProvider.open(WorldStorageContext)` 는 그 키를 고른 월드(차원)마다 한 번 불린다. 문맥: 월드 이름, 레벨 키, 시드, 차원 폴더.

## 2. 고르기

| 월드 | 고르는 곳 |
|---|---|
| 기본 차원 | `furnace.properties` 의 `world-storage.overworld` · `world-storage.the_nether` · `world-storage.the_end` |
| 추가 월드 | `WorldCreator.named("arena").storage("myplugin:arena")` |

- 추가 월드의 키는 그 폴더 level.dat 설명서(`furnace:world.storage`)에 남는다. `/worlds load`·`worlds.autoload`·키 없이 다시 부른 `createWorld` 도 같은 백엔드로 연다.
- **고른 키를 등록한 플러그인이 없으면 열지 않는다.** 기본 차원이면 서버가 시작하지 않고, 추가 월드는 `WorldManager.NeedsStorageException`(자동 불러오기는 그 월드만 건너뛴다). 디스크로 몰래 열면 백엔드의 월드와 갈라지기 때문이다.
- 이미 있는 월드의 키를 다른 키로 바꾸면 그 뒤로는 새 백엔드만 본다. 옮기기는 플러그인 몫이다.

## 3. `ChunkStorage` 계약

- 바이트: 바닐라 지역 파일 안 청크 하나와 같은 **압축하지 않은** NBT. 종류 `CHUNK`(region/), `ENTITIES`(entities/), `POI`(poi/).
- 스레드: IO 스레드들이 부른다. 같은 32×32 지역의 호출은 한 줄로 순서대로, 다른 지역끼리는 동시에 → 스레드 안전해야 한다.
- 느리면: 그 줄의 저장·불러오기가 그만큼 늦는다(디스크가 느린 것과 같다). 서버는 기다리고 데이터를 버리지 않는다.
- 읽기 실패: 50·250·1000ms 기다리며 세 번 더 해 보고, 그래도 안 되면 그 청크는 이번에 **올리지 않는다**(새로 생성해 덮지 않는다). 다음 요청 때 다시 읽는다.
  엔티티 묶음을 못 읽으면 그 청크의 엔티티를 올리지 않은 채 두어 저장이 백엔드의 묶음을 덮지 않는다. 읽은 바이트가 깨진 NBT 면 바닐라 깨진 청크와 같다(로그 후 새로 생성).
- 쓰기 실패: 바닐라 디스크 쓰기 실패와 같다(다시 시도, 끝내 실패하면 저장 실패로 세고 청크는 더럽힌 채 남는다).
- `flush()`: `save-all flush`·종료 때. 종류마다 불려 여러 번 올 수 있다. `close()`: 월드를 내리거나 서버가 멈출 때 한 번.
- 간단한 구현 `MemoryChunkStorage`(메모리 맵, `copyOf` 로 템플릿 복제)가 API 에 있다.

## 4. 백엔드와 상관없이 디스크에 남는 것

level.dat, `data/`(지도·습격·점수판·구조물 참조), 세션 잠금은 월드 폴더에 그대로 있다. `/furnace backup` 은 백엔드가 `beginBackup()` 을 지원하면 그 데이터도 담는다(월드는 `<월드>/…/plugin-storage/`, 플레이어는 `<주 월드>/plugin-player-storage/`). `beginBackup` 은 틱을 붙잡은 동안 불리니 기준점만 잡고, 실제 내보내기는 `StorageSnapshot#writeTo` 에서 한다. 지원하지 않으면(기본) 경고를 남기고 백업에서 빠진다. 복원은 백엔드가 맡는다.
플레이어 데이터는 아래 6장의 백엔드가 따로 맡는다.

## 5. 플러그인이 꺼질 때

키는 저장소에서 빠져 새로 여는 월드는 그 키를 못 찾는다. **이미 연 백엔드는 월드가 계속 쥔다**(끊으면 저장할 곳이 없어 데이터를 잃는다). 핫 리로드로 다시 등록하면 새로 여는 월드부터 새 공급자를 쓴다.

## 6. 플레이어 데이터 — `StorageRegistrar#playerStorage` (2부)

```java
ctx.lifecycle().register(LifecycleEvents.STORAGE, reg ->
        reg.playerStorage("players", mainWorldDir -> new MyDbPlayerStorage()));   // furnace.properties: player-storage=myplugin:players
```

- 서버에 하나. `furnace.properties` 의 `player-storage` 가 고른다. 비면 바닐라 파일(주 월드 폴더의 playerdata/·stats/·advancements/). 없는 키면 서버가 시작하지 않는다.
- `PlayerStorage` 종류: `DATA`(playerdata .dat 의 NBT, **압축하지 않음**), `STATS`·`ADVANCEMENTS`(바닐라 파일과 같은 UTF-8 JSON). `list(kind)` 는 Bukkit `getOfflinePlayers` 에 쓴다.
- 접속·퇴장·자동 저장·오프라인 플레이어 읽기(`OfflinePlayer`·PDC 고치기) 모두 같은 백엔드를 탄다. 바닐라 파일의 `.dat_old` 예비 사본·`.corrupt` 격리는 백엔드에는 없다(백엔드가 맡는다).
- 읽기 실패(재시도 뒤): 플레이어 데이터는 접속을 거절하고(빈 플레이어로 들여 덮지 않는다) 그 플레이어 저장도 하지 않는다. 통계·발전 과제는 이번 접속 동안 저장하지 않는다.
  받은 NBT 가 깨졌으면 깨진 playerdata 파일과 같다(새로 시작).
- 서버가 멈출 때 플레이어 저장이 다 끝난 뒤 `close()` 한 번.
- 간단한 구현 `MemoryPlayerStorage` 가 API 에 있다.
