+++
title = "블록"
description = "블록 상태와 속성, 블록 읽기·쓰기, 대량 편집, 블록 엔티티와 NBT, 가상 광원, 구조물 템플릿."
+++

블록은 숫자 id 가 아니라 **이름**으로 다룹니다. 플러그인이 만든 새 블록 종류와 바닐라 블록에 동작을 더하는 방법은 [사용자 아이템·블록·엔티티](api:custom-content)에서 설명합니다. `BlockData` 는 `minecraft:oak_stairs[facing=east,half=bottom]` 처럼 바닐라 명령과 같은 형식의 불변 값이며, 버전이 바뀌어도 코드를 수정할 필요가 없습니다.

## 블록 상태

```java
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockProperties;
import org.domi.furnace.api.world.Direction;

public final class StateExamples {

    static BlockData eastStairs() {
        return BlockData.of("minecraft:oak_stairs")
                .with(BlockProperties.FACING, Direction.EAST)       // 타입 있는 속성
                .with("waterlogged", "true");                        // 문자열로도
    }

    static boolean isLitFurnace(BlockData data) {
        return data.type().equals("minecraft:furnace")
                && data.property(BlockProperties.LIT).orElse(false);
    }

    static BlockData fromCommandText() {
        return BlockData.parse("minecraft:wheat[age=7]");
    }
}
```

- `BlockProperties` 에는 자주 쓰는 속성(`FACING`·`AXIS`·`AGE`·`POWERED`·`WATERLOGGED` 등)이 정의되어 있습니다. 없는 속성은 `BlockProperty.bool/integer/text/of(...)` 로 직접 만들 수 있습니다.
- `server().blockTypes().get("minecraft:oak_stairs")` 로 해당 블록의 속성과 가능한 값, 기본 상태, 대응하는 아이템을 조회할 수 있습니다. `isValid(data)` 로 상태가 올바른지 확인합니다.

## 블록 읽기와 쓰기

| 방법 | 호출할 수 있는 스레드 |
|---|---|
| `world.setBlock(pos, data)`·`world.blockAt(pos)` | 아무 스레드. 결과는 future 로 받습니다 |
| `world.block(pos)` → `Block` | 해당 위치 블록의 실시간 핸들. `data()`·`type()`·`set(data)`·`relative(face)`·`setProperty(...)` 는 소유 스레드에서, `setAsync`·`snapshotAsync` 는 아무 스레드에서 호출할 수 있습니다 |
| `world.blockNow(pos)` | 소유 스레드에서 현재 상태를 바로 읽은 `BlockSnapshot`(불변 복사본) |

```java
import org.domi.furnace.api.event.Listener;
import org.domi.furnace.api.event.Subscribe;
import org.domi.furnace.api.event.block.BlockPlaceEvent;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockProperties;

public final class AutoLantern extends FurnacePlugin implements Listener {

    @Override
    public void onEnable() {
        server().events().register(this, this);
    }

    @Subscribe(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (!e.placedType().equals("minecraft:oak_fence")) return;
        // 블록 이벤트는 해당 블록의 region 스레드에서 호출되므로 바로 위 블록을 동기 API 로 바꿀 수 있다
        var above = e.liveBlock().relative(0, 1, 0);
        if (above.data().isAir()) {
            above.set(BlockData.of("minecraft:lantern").with(BlockProperties.HANGING, false));
        }
    }
}
```

그 밖에 소유 스레드에서 호출하는 메서드는 다음과 같습니다.

- `dropsNow(pos, tool)`: 해당 도구로 블록을 부쉈을 때 나오는 아이템을 반환합니다(전리품 테이블 그대로).
- `breakNaturallyNow(pos, tool, effect, xp)`: 플레이어가 부순 것처럼 블록을 부수고 아이템을 떨어뜨립니다.
- `rayTraceBlocksNow(…)`: 두 점 사이에서 처음 맞는 블록과 면을 반환합니다.
- `lightLevelNow`·`skyLightNow`·`blockLightNow`: 빛 값을 읽습니다.
- `biomeAt`·`setBiome`(비동기), `biomeNow`·`setBiomeNow`(동기): 바이옴을 읽고 씁니다.
- `placeFeatureNow("minecraft:oak", pos, random, true)`: 바닐라 지형 요소(나무 등)를 해당 위치에 생성합니다.

## 큰 범위 편집

수만 개의 블록을 바꿀 때는 `editBlocks` 로 한꺼번에 넘기세요. 블록마다 서버의 바닐라 `setBlock` 을 그대로 거치므로, 같은 플래그로 `setBlock` 을 차례로 호출한 것과 블록 단위로 결과가 같습니다. NMS 로 청크 섹션을 직접 수정할 필요가 없습니다.

```java
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockEditOptions;
import org.domi.furnace.api.world.BlockPos;

public final class ArenaReset extends FurnacePlugin {

    void reset() {
        var world = server().world("minecraft:overworld");
        // 맵 복구용: 이웃·모양 갱신 없이, 청크째 다시 보내고, 한 틱에 청크 8개씩
        world.editBlocks(BlockEditOptions.FAST.chunksPerTick(8), ed -> {
            ed.fill(new BlockPos(0, 64, 0), new BlockPos(63, 64, 63), BlockData.of("minecraft:sandstone"));
            ed.fill(new BlockPos(0, 65, 0), new BlockPos(63, 80, 63), BlockData.AIR);
        }).thenAccept(r -> logger().info("바뀜 " + r.changed() + " · 그대로 " + r.unchanged() + " · 건너뜀 " + r.skipped()));
    }
}
```

| 옵션 | 값 | 의미 |
|---|---|---|
| `neighborUpdates` | `IMMEDIATE`(기본)·`AFTER_EDIT`·`NONE` | 이웃 블록 갱신(레드스톤·모래·관측기)을 블록마다 즉시 처리 / `/fill` 처럼 모두 놓은 뒤에 처리 / 처리하지 않음 |
| `shapeUpdates` | `true`(기본)·`false` | 계단·울타리 연결 모양 갱신, 받침을 잃은 블록 부수기 |
| `clientUpdates` | `BLOCKS`(기본)·`CHUNKS` | 블록 갱신 패킷으로 전송 / 바뀐 청크 전체를 다시 전송 |
| `clearContainers` | `false`(기본)·`true` | 덮어쓰는 상자 안의 아이템을 떨어뜨리지 않고 비우기 |
| `chunksPerTick` | 0(한 번에) 또는 개수 | 큰 편집을 여러 틱에 나눠 처리해서 다른 작업이 밀리지 않게 합니다 |

`BlockEditOptions.DEFAULT` 는 `world.setBlock` 과 같고, `FAST` 는 이웃 갱신과 모양 갱신을 끄고 청크 단위로 전송합니다. 이벤트 핸들러처럼 이미 해당 region 스레드에서 실행 중이라면 `editBlocksNow` 로 바로 실행할 수 있습니다.

## 블록 엔티티와 NBT

상자·표지판·생성기 같은 블록 엔티티의 데이터는 NBT 로 읽고 씁니다.

```java
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.persistence.PersistentDataType;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.BlockPos;

public final class SpawnerTweaks extends FurnacePlugin {

    void slowDown(BlockPos pos) {
        var world = server().world("minecraft:overworld");
        // 바닐라 NBT 일부만 덮어쓴다
        world.mergeBlockEntityNbt(pos, NbtCompound.parse("{MinSpawnDelay:400s,MaxSpawnDelay:1200s}"));
        // 플러그인 자신의 값은 PDC 에 둔다. 블록 엔티티와 함께 저장된다
        world.editBlockEntityPersistentData(pos, pdc ->
                pdc.set("spawnertweaks:owner", PersistentDataType.STRING, "arena"));
    }
}
```

`blockEntityNbt(pos)`·`editBlockEntityNbt(pos, edit)` 는 비동기 메서드이고, `blockEntityNbtNow`·`setBlockEntityNbtNow` 는 소유 스레드에서 호출하는 메서드입니다. 상자처럼 인벤토리가 있는 블록은 `world.inventoryAt(pos)` 로 [인벤토리](api:items#인벤토리)를 가져올 수 있습니다.

## 가상 광원

블록을 설치하지 않고 빛만 추가합니다. 손에 든 횃불, 무대 조명, 어두운 던전의 안내등 같은 곳에 사용합니다.

```java
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class HandTorch extends FurnacePlugin {

    void light(Player player) {
        var head = player.location().blockPos().offset(0, 1, 0);
        server().lightSources().set(this, player.world(), head, 14);    // 밝기 14 발광 블록처럼
    }
}
```

- 서버의 빛 엔진에 반영되는 **실제 빛**입니다. 같은 밝기의 `minecraft:light` 블록과 똑같이 블록마다 퍼져 나가며, 몹 스폰·작물 성장처럼 빛을 확인하는 규칙에도 반영됩니다.
- 광원은 플러그인별로 따로 관리합니다. 같은 위치에 여러 플러그인이 광원을 두면 가장 밝은 값이 적용되고, 플러그인이 비활성화되면 해당 플러그인의 광원은 사라집니다.
- 디스크에는 저장하지 않습니다. 서버를 다시 시작하면 플러그인이 광원을 다시 설정해야 합니다.

## 구조물 템플릿

구조물 블록이 사용하는 바닐라 `.nbt` 파일로 영역을 저장하고 다시 배치할 수 있습니다. 구조물 블록과 같은 저장소를 사용하므로, 서로 만든 템플릿을 그대로 불러올 수 있습니다.

```java
import java.util.List;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.structure.PlaceOptions;
import org.domi.furnace.api.structure.StructureRotation;
import org.domi.furnace.api.world.BlockPos;

public final class HouseBuilder extends FurnacePlugin {

    void copyHouse(BlockPos from, BlockPos to) {
        var world = server().world("minecraft:overworld");
        var st = server().structures();
        st.save(world, "houses:small", from, 7, 6, 7)
                .thenCompose(saved -> st.place(world, "houses:small", to,
                        PlaceOptions.DEFAULT.withRotation(StructureRotation.CLOCKWISE_90)))
                .thenAccept(r -> logger().info(r.status() + " " + r.min() + " ~ " + r.max()));
    }

    void findVillage(BlockPos near) {
        var world = server().world("minecraft:overworld");
        server().structures().locate(world, List.of("#minecraft:village"), near, 100)
                .thenAccept(found -> found.ifPresent(v -> logger().info(v.structureId() + " @ " + v.x() + ", " + v.z())));
    }
}
```

- 배치할 때는 구조물 블록·`/place template` 과 같은 배치 로직을 사용합니다(회전·대칭·완성도·팔레트·엔티티).
- `locate` 는 `/locate structure` 와 같은 결과를 반환합니다. 구조물 id 나 `#태그` 를 지정할 수 있습니다.
- `exportTemplateFile`·`importTemplateFile` 로 `.nbt` 내용을 내보내고 가져올 수 있으며, 이전 버전의 파일은 데이터 픽서를 거쳐 읽습니다.

### 템플릿을 코드로 다루기

저장소에 올리지 않고 `Template` 객체로 다룰 수 있습니다. 내용을 읽고, NBT 로 바꾸고, 놓기 직전에 블록을 바꿔치기할 수 있습니다.

```java
import java.util.Random;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.structure.PlaceOptions;
import org.domi.furnace.api.structure.Template;
import org.domi.furnace.api.structure.TemplateBlock;
import org.domi.furnace.api.world.BlockPos;

public final class Stamp extends FurnacePlugin {

    /** 소유 스레드에서: 영역을 복사해 다른 곳에 찍는다. */
    void stamp(BlockPos from, BlockPos to) {
        var world = server().world("minecraft:overworld");
        var st = server().structures();
        Template template = st.newTemplate();
        st.fillTemplateNow(template, world, from, 5, 5, 5, false);
        for (TemplateBlock b : template.blocks(0)) {
            if (b.data().isAir()) continue;
            logger().info(b.x() + "," + b.y() + "," + b.z() + " " + b.data().type());
        }
        st.placeTemplateNow(template, world, to, PlaceOptions.DEFAULT, new Random(42));
    }
}
```

- `templates(world)`·`templateInfo`·`deleteTemplate` 으로 목록과 크기를 보고 지웁니다. `loadTemplate`·`registerTemplate`·`saveTemplate` 은 저장소의 템플릿을 직접 다룹니다.
- 저장 옵션 `SaveOptions` 로 엔티티 포함 여부, 만든 사람, 디스크 저장 여부를 정합니다. 배치 결과(`PlaceResult`)와 저장 결과(`SaveResult`)의 `status()` 로 실패한 이유를 알 수 있습니다.
- `placeTemplateNow` 에 `TemplateTransform` 을 넘기면 칸마다 블록을 바꾸거나 빼고, 엔티티를 거를 수 있습니다.

템플릿 안의 블록과 엔티티는 `TemplateBlock`·`TemplateEntity` 이고, 저장 정보 요약은 `StructureTemplateInfo`, 가까운 구조물 찾기 결과는 `StructureLocation`, 배치할 때의 좌우·앞뒤 대칭은 `StructureMirror` 입니다.

## 관련 레퍼런스

- [월드](ref:world) — `Block`·`BlockData`·`BlockProperties`·`BlockTypes`·`BlockEditOptions`·`BlockEditor`
- [빛](ref:light) — `LightSources`·`LightLevels`
- [구조물](ref:structure) — `Structures`·`PlaceOptions`·`SaveOptions`
- [NBT](ref:nbt)·[영속 데이터](ref:persistence)
