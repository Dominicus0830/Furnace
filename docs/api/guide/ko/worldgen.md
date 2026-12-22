+++
title = "월드 생성"
description = "바닐라 생성 단계를 골라 끄고 바꾸는 훅, 구조물·지형지물 거르기, 장식 단계, 청크 다시 만들기."
+++

Furnace 는 바닐라 지형 생성의 각 단계에 훅을 걸 수 있게 해 줍니다. Bukkit 의 생성기처럼 생성 과정 전체를 대체하지 않고도 다음과 같은 일을 할 수 있습니다.

- 바닐라 지형 위에 구조물이나 블록 추가하기
- 특정 단계만 직접 구현하기
- 특정 구조물이나 광석만 생성되지 않게 하기

훅을 걸지 않은 월드는 바닐라와 블록 하나하나까지 똑같이 생성됩니다.

## 훅 등록

훅은 [부트스트랩](api:plugin-basics#부트스트랩)에서 키와 함께 등록하고, 월드를 만들 때 그 키를 지정합니다.

```java
import java.util.OptionalInt;
import java.util.SplittableRandom;
import org.domi.furnace.api.plugin.bootstrap.BootstrapContext;
import org.domi.furnace.api.plugin.bootstrap.PluginBootstrap;
import org.domi.furnace.api.plugin.lifecycle.LifecycleEvents;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.worldgen.ChunkGenerationHooks;
import org.domi.furnace.api.worldgen.DecorationRegion;
import org.domi.furnace.api.worldgen.GenerationChunk;
import org.domi.furnace.api.worldgen.GenerationHeightmap;
import org.domi.furnace.api.worldgen.GenerationStage;

public final class IslandsBootstrap implements PluginBootstrap {

    @Override
    public void bootstrap(BootstrapContext context) {
        context.lifecycle().register(LifecycleEvents.WORLD_GENERATION,
                reg -> reg.register("islands", new IslandHooks()));      // 키는 "<플러그인>:islands" 가 된다
    }
}

final class IslandHooks implements ChunkGenerationHooks {

    @Override
    public boolean runVanilla(GenerationStage stage, int chunkX, int chunkZ) {
        return stage != GenerationStage.NOISE;                           // 바닐라 지형 대신 직접 만든 지형을 쓴다
    }

    @Override
    public void noise(GenerationChunk c) {
        // 8청크마다 섬을 하나씩 만든다. 여기에 놓은 돌에도 바닐라 표면 규칙(잔디·모래)이 적용된다
        if (Math.floorMod(c.chunkX(), 8) == 0 && Math.floorMod(c.chunkZ(), 8) == 0) {
            c.fill(2, 50, 2, 13, 64, 13, BlockData.of("minecraft:stone"));
        }
    }

    @Override
    public boolean structure(String id, int chunkX, int chunkZ) {
        return !id.startsWith("minecraft:village");                       // 마을은 생성하지 않는다
    }

    @Override
    public OptionalInt baseHeight(GenerationHeightmap map, int blockX, int blockZ) {
        return OptionalInt.of(65);                                        // 구조물이 섬 위에 놓이도록 한다
    }

    @Override
    public boolean feature(String id, int originChunkX, int originChunkZ) {
        return !id.equals("minecraft:ore_diamond");
    }

    @Override
    public void decorate(DecorationRegion r) {
        var rnd = new SplittableRandom(r.decorationSeed());               // 시드와 청크가 같으면 항상 같은 결과가 나온다
        int x = r.originChunkX() * 16 + rnd.nextInt(16);
        int z = r.originChunkZ() * 16 + rnd.nextInt(16);
        r.setBlock(x, r.highestBlockY(x, z) + 1, z, BlockData.of("minecraft:lantern"));
    }
}
```

월드를 만들 때 `WorldCreator.named("islands").generationHooks("myplugin:islands")` 처럼 지정합니다([월드](api:worlds#월드-만들기와-내리기)). 키는 월드의 `level.dat` 에 저장되므로, 월드를 다시 불러올 때도 같은 훅이 사용됩니다.

## 단계

| 단계 | 바닐라 생성을 끄면 | 훅 | 블록을 놓을 수 있는 범위 |
|---|---|---|---|
| `NOISE` | 공기에서 시작(바이옴은 그대로) | `noise(chunk)` | 해당 청크 |
| `SURFACE` | 표면 규칙·기반암 없음 | `surface(chunk)` | 해당 청크 |
| `CARVERS` | 동굴·협곡이 깎이지 않음 | `carvers(chunk)` | 해당 청크 |
| `STRUCTURES` | 그 청크에서 시작하는 구조물이 생기지 않음 | `structure(id, x, z)` 로 생성 여부 결정, `baseHeight` 로 구조물이 놓일 높이 지정 | — |
| `FEATURES` | 나무·광석·꽃·호수 같은 지형지물이 생기지 않음(구조물 조각은 그대로) | `feature(id, x, z)` 로 생성 여부 결정, `decorate(region)` | 원점 주변 3×3 청크 |

- `runVanilla` 는 청크마다 호출됩니다. 바닐라 생성을 끈 단계에서도 해당 단계의 훅은 호출됩니다.
- 지형을 크게 바꿨다면 `baseHeight` 로 지표면 바로 위, 처음 비어 있는 블록의 높이를 알려 주세요(Paper 의 `getBaseHeight` 와 같은 의미). 그래야 마을·폐허 포털 같은 구조물이 공중에 뜨거나 땅에 묻히지 않습니다.
- 지형지물 하나의 생성을 막아도 다른 지형지물의 배치는 달라지지 않습니다.

## 규칙

- **스레드**: 훅은 월드 생성 스레드 여러 개에서 동시에 호출됩니다. 스레드 안전하게 작성해야 하며, 월드·엔티티·스케줄러 같은 서버 API 는 호출하지 마세요.
- **결정성**: 같은 청크에 대해 여러 번 호출될 수 있습니다. 청크 경계에서 결과가 어긋나지 않도록, 결과는 시드와 청크 좌표만으로 결정되어야 합니다. 난수는 `seed()`·`decorationSeed()` 로 만드세요.
- **좌표**: `GenerationChunk` 는 청크 안의 좌표(0~15)와 월드 y 좌표를, `DecorationRegion` 은 월드 좌표를 사용합니다.
- **`setBlock`**: 주변 블록 갱신·물리·빛 계산 없이 블록만 놓습니다(바닐라의 생성 단계와 같은 방식입니다).

## 청크 다시 만들기

```java
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.ChunkRegeneration;

public final class Regen extends FurnacePlugin {

    void reset(int chunkX, int chunkZ) {
        var world = server().world("minecraft:overworld");
        world.regenerateChunk(chunkX, chunkZ, ChunkRegeneration.FRESH)    // 엔티티도 지우고 처음 상태로 되돌린다
                .thenAccept(ok -> logger().info("청크 다시 만들기: " + ok));
    }
}
```

- 결과는 같은 시드로 새로 만든 월드에서 그 청크가 처음 생성될 때와 같습니다. 이웃 청크에서 넘어오는 나무·구조물 조각도 포함되며, 현재 걸려 있는 훅이 적용됩니다.
- 바뀌는 대상은 해당 청크 하나의 블록·바이옴·블록 엔티티·구조물 기록·POI 입니다.
- 엔티티는 기본적으로 그대로 남고(`FRESH` 를 쓰면 지워집니다), 청크에 붙인 플러그인 영속 데이터는 항상 유지됩니다.
- 해당 청크를 보고 있는 플레이어에게는 새 청크를 즉시 다시 보냅니다.
- 운영자는 `/worlds regen [반경]` 으로 같은 작업을 할 수 있습니다.

## 바이옴 공급자와 장식 추가

부트스트랩 없이, 월드를 만들면서 객체를 직접 넘길 수도 있습니다.

- `WorldCreator.Builder#biomeProvider(provider)` — 좌표마다 어떤 바이옴인지 플러그인이 정합니다. 공급자 객체는 저장할 수 없으므로, 서버를 다시 켠 뒤에는 같은 월드를 `createWorld` 로 다시 열면서 공급자를 붙여야 합니다.
- `WorldCreator.Builder#generationHooksObject(hooks)` — 키 대신 훅 객체를 넘깁니다. 같은 이유로 다시 열 때도 객체를 넘겨야 합니다.
- `World#addChunkDecorator(decorator)`(`ChunkDecorator`) — 이미 있는 월드에도, 바닐라 장식이 끝난 뒤에 실행할 일을 더합니다.

```java
import java.util.List;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.WorldCreator;
import org.domi.furnace.api.worldgen.BiomeProvider;
import org.domi.furnace.api.worldgen.Climate;

public final class TwoBiomes extends FurnacePlugin {

    @Override
    public void onEnable() {
        BiomeProvider halves = new BiomeProvider() {
            @Override
            public String biome(int x, int y, int z, Climate climate) {
                return x < 0 ? "minecraft:desert" : "minecraft:snowy_plains";
            }

            @Override
            public List<String> biomes() {
                return List.of("minecraft:desert", "minecraft:snowy_plains");
            }
        };

        server().createWorld(WorldCreator.named("halves").biomeProvider(halves).build())
                .thenAccept(world -> world.addChunkDecorator(region -> {
                    int x = region.originChunkX() * 16 + 8;
                    int z = region.originChunkZ() * 16 + 8;
                    region.setBlock(x, region.highestBlockY(x, z) + 1, z, BlockData.of("minecraft:torch"));
                }));
    }
}
```

`biome` 은 월드를 만드는 스레드에서 매우 자주 불리므로 가볍게 작성해야 합니다. `biomes()` 에는 `biome` 이 돌려줄 수 있는 모든 바이옴이 들어 있어야 합니다.

서버 설정이 월드 이름에 정해 둔 생성기·바이옴 공급자는 `server().configuredWorldGenerator(name)`(`WorldGeneratorSetting`)으로 읽습니다. 기본 월드의 생성기를 정하는 값은 `DefaultWorldGeneration` 입니다.

## 관련 레퍼런스

- [월드 생성](ref:worldgen) — `ChunkGenerationHooks`·`GenerationChunk`·`DecorationRegion`·`GenerationStage`·`BiomeDefinition`
- [플러그인](ref:plugin) — `WorldGenerationRegistrar`·`LifecycleEvents`
