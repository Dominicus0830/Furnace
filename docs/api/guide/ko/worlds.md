+++
title = "월드"
description = "월드 찾기·만들기·내리기, 월드별 설정, 청크와 티켓, 틱 구역, 시간·날씨·게임 규칙, 스폰, 폭발·소리·입자, TPS."
+++

`World` 는 차원 하나를 나타냅니다. 블록과 엔티티를 다루는 방법은 [블록](api:blocks)과 [엔티티](api:entities)에, 어느 스레드에서 무엇을 호출해야 하는지는 [스레드와 스케줄러](api:threading)에 설명되어 있습니다. 이 페이지에서는 월드 단위 기능을 모아서 설명합니다.

## 월드 찾기

| 메서드 | 돌려주는 값 |
|---|---|
| `server().world("minecraft:overworld")` | 차원 키로 찾은 월드 |
| `server().worldNamed("mining")` | 폴더 이름으로 찾은 월드 |
| `server().worlds()` | 오버월드 → 네더 → 엔드 → 추가 월드(불러온 순서) |

월드 정보는 다음 메서드로 읽을 수 있습니다: `name()`·`dimension()`·`seed()`·`dimensionType()`·`environment()`·`folder()`·`isFlat()`·`generatesStructures()`·`isHardcore()`·`isLoaded()`.

## 월드 만들기와 내리기

서버를 끄지 않고 월드를 불러오거나(올리기) 내릴 수 있습니다. 폴더 구조가 Paper·CraftBukkit 과 같아서, 그 서버에서 쓰던 추가 월드 폴더를 그대로 불러올 수 있습니다.

```java
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.WorldCreator;
import org.domi.furnace.api.world.WorldEnvironment;
import org.domi.furnace.api.world.WorldGenerator;

public final class MiningWorld extends FurnacePlugin {

    @Override
    public void onEnable() {
        WorldCreator spec = WorldCreator.named("mining")      // 폴더 <서버>/mining/, 키 minecraft:mining
                .environment(WorldEnvironment.NORMAL)
                .generator(WorldGenerator.AMPLIFIED)
                .seed(12345L)                                  // 지정하지 않으면 주 월드의 시드를 쓴다
                .build();
        server().createWorld(spec).thenAccept(world ->
                logger().info(world.dimension() + " 을 올렸습니다"));
    }

    @Override
    public void onDisable() {
        var world = server().worldNamed("mining");
        if (world != null) {
            // 월드 안에 플레이어가 있으면 false 를 돌려준다. 먼저 플레이어를 다른 월드로 옮겨야 한다
            server().unloadWorld(world, true);
        }
    }
}
```

| 항목 | 설명 |
|---|---|
| 환경 | `NORMAL`·`NETHER`·`THE_END`. 차원 타입을 지정하지 않으면 해당 환경의 바닐라 타입을 사용합니다 |
| 생성기 | `DEFAULT`·`LARGE_BIOMES`·`AMPLIFIED`·`SINGLE_BIOME_SURFACE`·`FLAT`(`flatLayers`·`flatBiome`)·`VOID`. 플러그인이 등록한 생성 훅은 `generationHooks(키)` 로 지정합니다([월드 생성](api:worldgen)) |
| 차원 타입 | `dimensionType("minecraft:overworld_caves")` 처럼 바닐라 타입이나 플러그인이 [부트스트랩](api:registries)에서 등록한 타입을 지정할 수 있습니다 |
| 이미 있는 폴더 | 그 폴더의 `level.dat` 에 저장된 시드를 사용합니다. `storedWorldCreator(name)` 은 그 폴더에 저장된 설정을 `WorldCreator` 로 돌려주므로, 같은 설정으로 월드를 다시 불러올 때 사용합니다 |
| 스레드 | `createWorld`·`unloadWorld` 는 어느 스레드에서나 호출할 수 있고 결과는 future 로 받습니다. Bukkit 처럼 완료될 때까지 기다리려면 `createWorldNow` 를 사용합니다 |
| 이벤트 | `WorldInitEvent` → `WorldLoadEvent`, 월드를 내릴 때 `WorldUnloadEvent`(취소 가능) |

추가 월드는 시간·날씨·게임 규칙·난이도·월드 보더를 오버월드와 공유합니다(바닐라 데이터 팩 차원과 같은 방식). 월드를 만든 플러그인이 비활성화되어도 월드는 그대로 유지됩니다. 운영자는 `/worlds` 명령과 `worlds.autoload` 설정으로 같은 작업을 할 수 있습니다([명령과 권한](guide:commands)).

## 청크

`world.chunkAt(x, z)` 는 청크를 불러오지 않고 얻을 수 있는 가벼운 핸들입니다. 이 핸들로 다음 정보를 얻을 수 있습니다.

- 해당 청크를 담당하는 region 의 `scheduler()`
- 청크 안의 `entities()`·`entityCounts()`
- 청크에 붙는 `persistentData()`([데이터](api:data))

청크 단위 작업에는 다음 메서드를 사용합니다.

- `isChunkLoaded(x, z)`: 청크가 현재 불러와진 상태인지 확인합니다.
- `loadChunkAsync(x, z, generate)`: 청크를 불러오고(`generate` 가 참이면 없는 청크는 생성하고) 결과를 future 로 받습니다.
- `refreshChunk(x, z)`: 해당 청크를 보고 있는 플레이어에게 청크를 다시 보냅니다.
- `regenerateChunk(x, z)`: 청크를 처음부터 다시 만듭니다. `ChunkRegeneration.FRESH` 를 지정하면 청크 안의 엔티티를 지우고, 청크 생성 때 함께 만들어지는 엔티티를 새로 배치합니다.

## 청크 티켓

플레이어가 없어도 청크를 불러온 상태로 유지합니다. Paper 의 `addPluginChunkTicket` 과 같은 기능이며, 반경과 틱 실행 여부를 선택할 수 있습니다.

```java
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.ChunkTicket;

public final class ArenaKeeper extends FurnacePlugin {

    private ChunkTicket arena;

    @Override
    public void onEnable() {
        var world = server().world("minecraft:overworld");
        // 청크 (10, 10) 주변 5×5 청크를 불러온 상태로 유지하고, 엔티티·블록 엔티티도 틱을 실행한다
        arena = server().chunkTickets().add(this, world, 10, 10, 2, true);
        arena.loaded().thenRun(() -> logger().info("경기장 청크 " + arena.chunkCount() + "개가 올라왔습니다"));
    }

    @Override
    public void onDisable() {
        arena.release();   // 호출하지 않아도 플러그인이 비활성화되면 서버가 자동으로 해제한다
    }
}
```

- `ticking` 이 참이면 `/forceload` 와 같은 수준으로 청크가 로드되어 엔티티와 블록 엔티티가 틱을 실행합니다. 거짓이면 청크를 불러온 상태로만 유지합니다(구조물 배치·저장 같은 작업용).
- 티켓은 저장되지 않으므로, 서버를 다시 켜면 플러그인이 티켓을 다시 만들어야 합니다.
- 티켓 하나의 반경은 0~16 이고, 플러그인 하나가 유지할 수 있는 청크 수에는 한도가 있습니다(설정 `plugins.chunk-tickets.max-per-plugin`).

## 시간·날씨·게임 규칙·난이도

```java
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.Difficulty;
import org.domi.furnace.api.world.GameRule;

public final class EternalNoon extends FurnacePlugin {

    @Override
    public void onEnable() {
        tasks().runGlobal(() -> {
            var world = server().world("minecraft:overworld");
            world.setDayTime(6000);                                    // 정오
            world.setWeather(false, false, null, null, 12000);         // 맑은 날씨를 10분 동안 유지
            server().gameRules().set(GameRule.bool("doDaylightCycle"), false);
            server().difficulty().setDifficulty(Difficulty.HARD);
        }, 0);
    }
}
```

- `dayTime()`·`gameTime()`·`weather()` 로 읽고, `setDayTime`·`setWeather` 로 바꿉니다. 시간과 날씨는 전역 스레드가 소유하므로 변경도 전역 스레드에서 해야 합니다.
- 게임 규칙은 `server().gameRules()` 로 읽고 씁니다. 플러그인이 자신의 규칙을 `registerBoolean`·`registerInt` 로 추가하면 `/gamerule 플러그인:이름` 명령으로도 바꿀 수 있습니다.
- `server().difficulty()` 는 난이도와 **난이도 프로필**을 다룹니다. 플러그인은 이 프로필로 난이도별 수치를 지정할 수 있습니다.
- `spawnLocation()`·`setSpawnLocation(x, y, z, angle)` 로 월드 스폰 위치를 읽거나 바꿉니다.

## 자연 스폰

`world.spawnPolicy()` 로 자연 스폰의 상한과 조건을 바꿀 수 있습니다. 아무것도 바꾸지 않으면 바닐라와 똑같이 동작합니다.

```java
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.worldgen.SpawnCategory;

public final class CalmNights extends FurnacePlugin {

    @Override
    public void onEnable() {
        var policy = server().world("minecraft:overworld").spawnPolicy();
        policy.setCategoryCap(SpawnCategory.MONSTER, 35);           // 바닐라 70
        // 바닐라 조건을 모두 통과한 뒤 마지막으로 확인하는 필터다. 여기서 거절해도 난수를 추가로 소비하지 않는다
        policy.addFilter(this, c -> !(c.type().equals("minecraft:creeper") && c.y() > 60));
    }
}
```

- 상한은 세 단계로 지정할 수 있습니다. 월드 전체는 `setCategoryCap`, 플레이어 한 명당 상한은 `setPlayerCap`, 특정 플레이어에게만 적용하는 상한은 `setPlayerCap(uuid, …)` 입니다.
- `entityCounts()` 는 월드나 청크 안의 엔티티 수를 종류별·스폰 분류별로 집계합니다.
- 마을과 습격은 `isVillage(pos)`·`pointsOfInterest(…)`·`raids()`·`raidAt(pos)`·`stopRaid(id)` 로 다룰 수 있습니다.

## 시야 거리

서버 전체 값은 `server().viewDistance()`·`setViewDistance(n)`, `simulationDistance()`·`setSimulationDistance(n)` 으로 읽고 바꿉니다. 플레이어별 거리는 서버 값보다 낮게만 지정할 수 있습니다(`player.setViewDistance(n)`·`setSendViewDistance(n)`). 실제 적용되는 값을 계산하는 규칙은 Paper 와 같습니다.

## TPS

Furnace 는 region 마다 따로 틱을 실행하므로, 서버 TPS 를 하나의 값이 아니라 여러 값으로 나누어 제공합니다.

```java
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

public final class LagNotice extends FurnacePlugin {

    void report(Player player) {
        var tps = server().tps();                      // 어느 스레드에서나 호출 가능, 값의 복사본
        double[] avg = tps.oneFiveFifteen();           // Paper 의 getTPS() 와 같은 형태: {1분, 5분, 15분}
        player.sendMessage(Text.text(String.format(
                "서버 %.1f (1분 %.1f) · 가장 느린 곳 %.1f · 내 위치 %s",
                tps.current(), avg[0], tps.slowestActive(),
                player.regionTps().isPresent() ? String.format("%.1f", player.regionTps().getAsDouble()) : "-")));
    }
}
```

| 값 | 의미 |
|---|---|
| `current()`·`oneFiveFifteen()` | 플레이어가 있는 region 들의 평균. 플레이어 수를 가중치로 쓰므로 "플레이어 한 명이 체감하는 평균"에 해당합니다 |
| `slowestActive()`·`slowestRegion()` | 가장 느린 region(`slowestActive` 는 플레이어가 있는 region 중, `slowestRegion` 은 전체 region 중) |
| `global5s()` 등 | 시간·날씨·명령을 처리하는 전역 스레드 |
| `world.tpsAt(pos)`·`player.regionTps()`·`server().regionTps(location)` | 특정 위치를 담당하는 region |
| `world.regions()`·`regionAt(…)` | region 목록과 각 region 의 크기·플레이어 수·직전 틱 소요 시간(`RegionInfo`) |

측정할 수 없을 때(서버를 켠 직후 등)는 값이 `NaN` 입니다. 접속자가 없으면 평균값 대신 전역 스레드의 값이 들어갑니다. 운영자 명령 `/tps` 도 같은 값을 보여 줍니다([모니터링](guide:monitoring)).

## 월드마다 다른 설정

난이도·PvP·틱 속도처럼 월드 하나에만 적용하고 싶은 값은 `World` 에서 바꿉니다. 아래 값들은 어느 스레드에서나 바꿀 수 있습니다.

```java
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.Difficulty;
import org.domi.furnace.api.world.World;
import org.domi.furnace.api.worldgen.SpawnCategory;

public final class ArenaRules extends FurnacePlugin {

    void apply(World arena) {
        arena.setTickRate(40);                  // 이 월드만 초당 40틱
        arena.setDifficulty(Difficulty.HARD);
        arena.setPvp(true);                     // 저장되지 않으므로 켤 때마다 지정한다
        arena.setSpawnFlags(false, false);      // 몬스터·동물 자연 스폰 끄기
        arena.setSpawnIntervalTicks(SpawnCategory.CREATURE, 1200);
        arena.setVoidDamageAmount(100);         // 떨어지면 바로 죽는 경기장
    }
}
```

| 메서드 | 하는 일 |
|---|---|
| `setTickRate`·`resetTickRate` | 이 월드의 region 틱 속도(1~10000). 시간·날씨와 전역 작업은 서버 속도를 따릅니다 |
| `setDifficulty` | 이 월드의 난이도. 하드코어 월드는 `HARD` 로 고정됩니다 |
| `setPvp` | 플레이어끼리의 피해 허용 |
| `setSpawnFlags`·`setSpawnIntervalTicks` | 몬스터·동물 자연 스폰 여부와 스폰 주기 |
| `setVoidDamageEnabled`·`setVoidDamageAmount`·`setVoidDamageMinBuildHeightOffset` | 월드 아래 허공의 피해 |
| `setHardcore` | 하드코어 표시(`level.dat` 값만 바뀝니다) |

저장은 `save()` 로 바로 시작하고, `setAutoSave(false)` 로 주기 저장을 끕니다. 특정 청크만 디스크에 쓰지 않으려면 `setChunkSaving(x, z, false)` 를 사용합니다. 청크가 내려갔다가 다시 올라오면 마지막으로 저장한 모습으로 돌아옵니다.

## 틱 제어와 틱 구역

`server().tickControl()` 은 `/tick` 명령과 같은 상태를 다룹니다. `setRate`·`setFrozen`·`step`·`sprint` 로 서버 전체의 틱을 조절하고, `averageTickNanos()` 로 틱 소요 시간을 읽습니다.

**틱 구역**(`TickZone`)은 월드의 일부만 따로 다루는 기능입니다. 청크 사각형을 지정해 그 안만 얼리거나, 무작위 틱 속도나 엔티티 활성 범위를 바꿀 수 있습니다.

```java
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.TickZone;
import org.domi.furnace.api.world.World;

public final class ReplayArea extends FurnacePlugin {

    /** 청크 (0,0)~(3,3) 만 멈춰 두고, 필요할 때 조금씩 진행한다. */
    TickZone freeze(World world) {
        TickZone zone = server().tickZones().create(this, world, 0, 0, 3, 3);
        zone.setFrozen(true);
        zone.step(20);              // 20틱만 진행하고 다시 멈춘다
        zone.setRandomTickSpeed(0); // 이 구역에서는 작물이 자라지 않는다
        return zone;
    }
}
```

`remove()` 로 지우지 않아도 플러그인이 비활성화되면 서버가 구역을 지웁니다.

## 청크 상태 읽기

| 메서드 | 돌려주는 값 |
|---|---|
| `chunkLoadLevelNow(x, z)` | 로드 단계(`UNLOADED`·`INACCESSIBLE`·`BORDER`·`TICKING`·`ENTITY_TICKING`) |
| `isChunkGeneratedNow(x, z)` | 생성이 끝난 청크인지(디스크를 읽을 수 있습니다) |
| `loadedChunkCoords()`·`loadedChunkCount()` | 지금 로드된 청크 |
| `chunkCaptureNow(x, z, includeLight)` | 청크 한 개의 읽기 전용 복사본(`ChunkCapture`). 비동기 작업에서 분석할 때 유용합니다 |
| `isChunkForced`·`setChunkForced` | `/forceload` 로 붙잡은 청크 |
| `blockEntityPositionsNow(x, z)` | 청크 안의 블록 엔티티 위치 |

이름이 `Now` 로 끝나는 메서드는 그 청크를 소유한 region 스레드에서만 호출합니다.

## 바이옴·구조물 찾기

`locateBiomeNow`·`locateStructureNow` 는 `/locate` 명령과 같은 방식으로 가장 가까운 바이옴과 구조물을 찾습니다. `structureStarts(x, z)` 는 청크가 참조하는 구조물과 그 범위를 돌려주고, `noiseSample(x, y, z)` 는 생성기의 노이즈 값(온도·습도·대륙성 등)을 읽습니다.

```java
import java.util.Set;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.BlockPos;

public final class BiomeFinder extends FurnacePlugin {

    void findCherryGrove(Player player) {
        BlockPos at = player.location().blockPos();
        // 소유 region 스레드에서 호출한다
        player.world().locateBiomeNow(at.x(), at.y(), at.z(), 6400, 32, 64, Set.of("minecraft:cherry_grove"))
                .ifPresentOrElse(
                        found -> player.sendMessage(Text.text(found.x() + ", " + found.z())),
                        () -> player.sendMessage(Text.text("근처에 없습니다")));
    }
}
```

## 폭발

`explodeNow` 는 폭발을 일으키고 부서진 칸과 밀려난 플레이어를 돌려줍니다. `ExplosionRules` 를 넘기면 어떤 칸이 부서지고 누가 피해를 받는지 직접 정할 수 있습니다. 폭발 중심을 소유한 region 스레드에서 호출합니다.

```java
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.ExplosionInteraction;
import org.domi.furnace.api.world.ExplosionRules;
import org.domi.furnace.api.world.ExplosionSpec;
import org.domi.furnace.api.world.World;

public final class SafeBlast extends FurnacePlugin {

    void blast(World world, BlockPos pos) {
        ExplosionRules keepBlocks = new ExplosionRules() {
            @Override
            public boolean blockExplodes(BlockPos block, float power) {
                return false;                       // 블록은 그대로 둔다
            }

            @Override
            public float damage(Entity target, float vanilla) {
                return vanilla / 2;                 // 피해는 절반
            }
        };
        world.explodeNow(ExplosionSpec.at(pos.x(), pos.y(), pos.z(), 4)
                .interaction(ExplosionInteraction.TNT)
                .rules(keepBlocks));
    }
}
```

## 소리와 입자

월드의 한 지점에서 소리와 입자를 내면, 근처의 플레이어에게 바닐라와 같은 규칙으로 전달됩니다. 특정 플레이어에게만 보이게 하려면 `player.playSound`·`player.spawnParticle` 을 사용합니다([플레이어 화면](api:views)).

```java
import org.domi.furnace.api.audience.Sound;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.ParticleEffect;
import org.domi.furnace.api.world.World;

public final class Fireworks extends FurnacePlugin {

    void celebrate(World world, double x, double y, double z) {
        world.playSound(Sound.sound("minecraft:ui.toast.challenge_complete", Sound.Source.PLAYER), x, y, z);
        world.spawnParticle(ParticleEffect.of("minecraft:happy_villager"), null,   // null 이면 이 차원의 모두
                x, y + 1, z, 30, 0.6, 0.6, 0.6, 0.0, false);
        world.spawnParticle(new ParticleEffect.Dust(0xFF8800, 1.5f), null,
                x, y + 2, z, 20, 0.3, 0.3, 0.3, 0.0, false);
    }
}
```

## 마을·습격·드래곤 전투

- 마을: `isVillage(pos)`·`sectionsToVillage(pos)`·`pointsOfInterest(center, radius, types, occupancy)` 로 마을 여부와 직업 블록·침대 같은 관심 지점을 읽습니다.
- 습격: `raids()`·`raidAt(pos)`·`raidNear(pos, radius)` 로 목록을 읽고, `editRaid(center, id, raid -> …)` 로 징조 단계·영웅 목록·보스바를 바꿉니다. `stopRaid(id)` 는 습격을 멈춥니다.
- 드래곤 전투: `hasDragonFight()` 로 확인하고 `editDragonFight(fight -> …)` 로 부활, 관문 생성, 보스바를 다룹니다.
- 게임 이벤트: `sendGameEvent("minecraft:block_change", pos, null)` 은 워든·스컬크 감지체가 듣는 진동을 보냅니다.

## 조회 결과와 값 형식

월드 메서드가 돌려주는 값 형식입니다. 대부분 읽은 순간의 사본이라 오래 보관하면 낡습니다.

| 형식 | 내용 |
|---|---|
| `Aabb`·`Vector3d`·`Axis`·`GlobalPos` | 축 정렬 상자, 벡터, 축, 차원을 포함한 블록 좌표 |
| `BlockType`·`BlockEditResult` | 블록 종류 정의, 큰 편집의 바뀐·그대로·건너뛴 수 |
| `BlockHit`·`EntityRayHit`·`FluidData`·`FluidPick` | 광선 판정 결과, 유체 상태와 광선이 유체를 맞은 것으로 치는 방식 |
| `BiomeFound`·`StructureFound`·`StructureStartInfo` | 바이옴·구조물 찾기 결과, 구조물 시작점과 조각 상자 |
| `NoiseSample`·`ChunkLoadLevel` | 생성 노이즈 값, 청크 로드 단계 |
| `ExplosionOutcome`·`FeaturePlacement` | 폭발 결과, 지형 요소를 놓은 결과 |
| `EntityCounts`·`PointOfInterest`·`PoiOccupancy` | 종류별 엔티티 수, 관심 지점(침대·직업 블록·종)과 점유 상태 |
| `RaidInfo`·`RaidStatus`·`RaidAccess`·`DragonFightAccess` | 습격 정보와 수정, 엔드 드래곤 전투 |
| `WeatherState`·`SoundCategory` | 날씨 상태, 소리 분류 |
| `SpawnCandidate`·`SpawnFilter` | 자연 스폰 후보와, 그 후보를 거르는 조건(`SpawnPolicy.addFilter`) |
| `DifficultyProfile` | 바닐라 난이도 위에 피해 배율 등을 얹은 사용자 난이도 |
| `LootableRules` | 전리품 상자 다시 채우기 설정(`server().lootableRules()`) |
| `RegionTick` | region 틱 이벤트가 넘겨 주는 보기. 처리기 안에서만 씁니다 |

`RaidAccess` 와 `LiveBossBar`(습격·위더·드래곤의 보스바)는 그것을 준 콜백 안에서만 사용합니다.

## 관련 레퍼런스

- [월드](ref:world) — `World`·`WorldCreator`·`Chunk`·`ChunkTickets`·`SpawnPolicy`·`ServerTps`·`RegionInfo`·`GameRuleRegistry`·`DifficultySettings`·`TickControl`·`TickZones`·`ExplosionSpec`
- [서버·플러그인 진입점](ref:core) — `Furnace`
