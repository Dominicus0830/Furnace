+++
title = "레지스트리와 데이터 팩"
description = "플러그인 데이터 팩, 바이옴·차원 타입·늑대 변종·그림·마법부여 등록, 태그에 더하기, 게임 레지스트리 읽기, 마법부여 끄기, 데이터 팩 켜고 끄기, 함수 훅, 플러그인끼리 쓰는 레지스트리."
+++

새 바이옴이나 마법부여처럼 **클라이언트가 접속할 때 받는 항목**은 서버가 레지스트리를 고정(freeze)하기 전에 등록해야 합니다. 그래서 이런 등록은 [부트스트랩](api:plugin-basics#부트스트랩)에서 합니다. 등록한 항목은 클라이언트에 그대로 전달되므로 클라이언트 모드 없이도 표시됩니다. 다만 텍스처가 필요한 항목은 리소스 팩이 있어야 합니다.

## 플러그인 데이터 팩

플러그인 jar 안의 폴더를 데이터 팩으로 등록합니다. 태그·레시피·전리품·발전 과제·함수·구조물을 일반 데이터 팩과 같은 형식으로 담을 수 있습니다.

```java
import org.domi.furnace.api.plugin.bootstrap.BootstrapContext;
import org.domi.furnace.api.plugin.bootstrap.PluginBootstrap;
import org.domi.furnace.api.plugin.lifecycle.LifecycleEvents;

public final class PackBootstrap implements PluginBootstrap {

    @Override
    public void bootstrap(BootstrapContext context) {
        // jar 안에 datapack/pack.mcmeta 가 있어야 한다
        context.lifecycle().register(LifecycleEvents.DATAPACK_DISCOVERY, packs -> packs.discover("datapack", "main"));
    }
}
```

플러그인 팩은 `/datapack list` 에 `plugin/<플러그인>/<id>` 로 보이고, 켜고 끄는 방법은 월드 `datapacks/` 폴더의 팩과 같습니다. `/reload` 를 실행할 때마다 다시 탐색합니다.

### 실행 중에 데이터 팩 켜고 끄기

`server().dataPacks()` 로 지금 서버가 아는 데이터 팩을 보고, `/datapack enable·disable` 처럼 켜고 끌 수 있습니다. 아무 스레드에서나 부를 수 있습니다.

```java
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class PackSwitch extends FurnacePlugin {

    @Override
    public void onEnable() {
        var packs = server().dataPacks();
        packs.refresh();                                   // datapacks/ 폴더를 다시 훑어 새 팩을 찾는다
        for (var pack : packs.available()) {
            logger().info(pack.id() + (pack.enabled() ? " (켜짐)" : " (꺼짐)"));
        }
        packs.setEnabled("file/my-pack.zip", true)         // 끝나면 리소스를 다시 읽은 상태다
                .thenRun(() -> logger().info("팩을 켰습니다"));
    }
}
```

`available()` 은 알려진 모든 팩, `enabled()` 는 적용 순서대로 켜진 팩입니다. 목록은 부른 시점의 사본입니다. `setEnabled` 는 리소스를 다시 읽는 동안 기다리지 않고 `CompletableFuture` 를 돌려줍니다. 이미 그 상태면 곧바로 끝나고, 없는 id 를 주면 `IllegalStateException` 이 납니다.

## 바이옴과 차원 타입

```java
import org.domi.furnace.api.plugin.bootstrap.BootstrapContext;
import org.domi.furnace.api.plugin.bootstrap.PluginBootstrap;
import org.domi.furnace.api.plugin.lifecycle.LifecycleEvents;
import org.domi.furnace.api.worldgen.BiomeDefinition;
import org.domi.furnace.api.worldgen.DimensionTypeDefinition;
import org.domi.furnace.api.worldgen.SpawnCategory;

public final class CavesBootstrap implements PluginBootstrap {

    @Override
    public void bootstrap(BootstrapContext context) {
        context.lifecycle().register(LifecycleEvents.GAME_REGISTRIES, r -> {
            r.registerBiome("glow_cave", BiomeDefinition.builder()
                    .temperature(0.1f).downfall(0.9f)
                    .skyColor(0x112233).waterColor(0x22ccaa)
                    .ambientParticle("minecraft:ash", 0.02f)
                    .spawner(SpawnCategory.CREATURE, "minecraft:rabbit", 7, 2, 3)
                    .build());
            r.registerDimensionType("deep", DimensionTypeDefinition.overworld()
                    .heightRange(0, 128).fixedTime(6000).build());
        });
    }
}
```

- 키의 이름공간은 자기 플러그인 것이어야 하며, 생략하면 자동으로 붙습니다(`caves:glow_cave`). 바닐라 항목을 덮어쓸 수는 없습니다.
- 바이옴의 기후·색·입자·소리·음악 정보는 클라이언트로 전송되고, 온도·강수·스폰 목록은 서버의 날씨와 자연 스폰에 쓰입니다. `/fillbiome`, `/locate biome`, 태그에서도 플러그인 바이옴이 바닐라 바이옴처럼 동작합니다.
- 바이옴은 `world.setBiome(pos, "caves:glow_cave")` 로 지정한 위치에 적용하고, 차원 타입은 `WorldCreator.dimensionType("caves:deep")` 로 [추가 월드](api:worlds#월드-만들기와-내리기)에 지정합니다.
- 청크에는 바이옴이 이름으로 저장되므로, 플러그인을 뺐다가 다시 넣어도 월드는 정상적으로 열립니다. 플러그인이 없는 동안에는 해당 위치가 평원으로 표시됩니다.

## 늑대·그림·마법부여·태그

같은 `GAME_REGISTRIES` 훅에서 데이터 기반 항목도 추가할 수 있습니다.

```java
import java.util.List;
import org.domi.furnace.api.plugin.bootstrap.BootstrapContext;
import org.domi.furnace.api.plugin.bootstrap.PluginBootstrap;
import org.domi.furnace.api.plugin.lifecycle.LifecycleEvents;
import org.domi.furnace.api.registry.EnchantmentDefinition;
import org.domi.furnace.api.registry.PaintingVariant;
import org.domi.furnace.api.registry.WolfVariant;
import org.domi.furnace.api.text.Text;

public final class ContentBootstrap implements PluginBootstrap {

    @Override
    public void bootstrap(BootstrapContext context) {
        context.lifecycle().register(LifecycleEvents.GAME_REGISTRIES, reg -> {
            reg.wolfVariant("moon", new WolfVariant("myplugin:entity/wolf/moon", "myplugin:entity/wolf/moon_tame",
                    "myplugin:entity/wolf/moon_angry", List.of("#minecraft:is_mountain")));
            reg.paintingVariant("sunset", new PaintingVariant(4, 2, "myplugin:sunset"));
            reg.enchantment("zap", EnchantmentDefinition.builder(Text.text("Zap"))
                    .supportedItems("#minecraft:enchantable/sword").weight(5).maxLevel(3)
                    .minCost(5, 8).maxCost(55, 8).anvilCost(2).slots("mainhand").build());
            reg.addToTag("minecraft:enchantment", "minecraft:in_enchanting_table", "myplugin:zap");
            reg.addToTag("minecraft:painting_variant", "minecraft:placeable", "myplugin:sunset");
        });
    }
}
```

- 마법부여는 정의한 값(가중치·비용·지원 아이템·배타 집합·모루 비용·장비 슬롯)에 따라 마법 부여대·전리품·거래·모루에 나타납니다. 실제 효과는 플러그인 이벤트로 직접 구현해야 합니다.
- 전용 타입이 없는 레지스트리(현수막 무늬·갑옷 장식·음반)는 `reg.json(레지스트리, 키, JSON)` 으로 데이터 팩 형식 그대로 등록합니다.
- `addToTag` 는 태그 파일의 `replace: false` 와 같이 기존 목록에 항목을 추가하며, `/reload` 때마다 다시 적용됩니다.
- 월드 `datapacks/` 에 넣은 늑대 변종·그림·마법부여·현수막 무늬·갑옷 장식·음반도 바닐라 항목처럼 클라이언트에 표시됩니다.

## 실행 중에 읽기

| 진입점 | 하는 일 |
|---|---|
| `server().gameRegistries()` | 레지스트리 항목(`entries`)·태그(`tags`·`tag`·`isTagged`)·출처(`source`)를 읽고, 마법부여를 비활성화합니다(`disableEnchantment`) |
| `server().dataPacks()` | 데이터 팩 목록(`available`·`enabled`·`find`)과 켜고 끄기(`setEnabled`) |
| `server().gameRules()` | 바닐라·플러그인 게임 규칙([월드](api:worlds#시간·날씨·게임-규칙·난이도)) |
| `server().blockTypes()` | 블록 종류와 상태([블록](api:blocks#블록-상태)) |

비활성화한 마법부여는 마법 부여대·전리품·거래에 더 이상 나오지 않습니다. 운영자도 설정으로 같은 일을 할 수 있습니다.

## 데이터 팩 함수 훅

데이터 팩 함수의 실행을 감시하거나 막을 수 있습니다. 두 이벤트 모두 전역 스레드에서 호출됩니다.

```java
import org.domi.furnace.api.event.Listener;
import org.domi.furnace.api.event.Subscribe;
import org.domi.furnace.api.event.server.FunctionCommandEvent;
import org.domi.furnace.api.event.server.FunctionExecuteEvent;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class FunctionGuard extends FurnacePlugin implements Listener {

    @Override
    public void onEnable() {
        server().events().register(this, this);
    }

    @Subscribe
    public void onFunction(FunctionExecuteEvent e) {
        if (e.function().startsWith("badpack:")) e.setCancelled(true);         // 함수 본문을 통째로 건너뛴다
    }

    @Subscribe
    public void onLine(FunctionCommandEvent e) {
        if (e.command().startsWith("op ")) e.setCancelled(true);              // 그 줄만 건너뛴다
    }
}
```

`FunctionExecuteEvent.trigger()` 는 `TICK`·`LOAD`·`SCHEDULED`·`ADVANCEMENT`·`COMMAND`·`NESTED` 로 함수가 호출된 이유를 알려 줍니다. 함수의 각 줄은 틱마다 수천 번 실행될 수 있으므로 핸들러는 가볍게 작성하세요.

## 플러그인끼리 쓰는 레지스트리

한 플러그인이 "능력" 같은 레지스트리를 만들고, 다른 플러그인이 그 레지스트리에 항목을 추가하는 구조입니다.

```java
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class CorePlugin extends FurnacePlugin {

    public record Ability(String id, int cooldownTicks) {}

    @Override
    public void onLoad() {
        var abilities = registries().create("core:abilities", Ability.class);
        abilities.register("core:dash", new Ability("dash", 40));
        // 애드온(depend: [Core])은 registries().registry("core:abilities", Ability.class).register("addon:fly", …)
    }

    @Override
    public void onEnable() {
        registries().registry("core:abilities", Ability.class).freeze();     // 이제 더 넣을 수 없다
    }
}
```

- `onLoad` 대신 부트스트랩에서 `context.registries().create(...)` 로 만들면 다른 플러그인의 부트스트랩에서도 바로 사용할 수 있습니다.
- 키의 이름공간은 자기 플러그인 것이어야 하므로, 다른 플러그인의 항목을 덮어쓰거나 제거할 수 없습니다.
- 등록하는 값의 타입은 레지스트리를 만들 때 지정한 타입과 일치하는지 검사합니다.
- 레지스트리를 만든 플러그인이 비활성화되면 레지스트리 전체가 사라집니다. 다른 플러그인의 레지스트리에 추가한 항목은 추가한 플러그인이 비활성화될 때 제거됩니다. 이런 변화는 `RegistryListener` 로 받을 수 있습니다.
- 어느 스레드에서나 사용할 수 있습니다.

피해 형식(`DamageType`)과 상태 효과의 속성 수정자(`EffectAttributeModifier`)도 레지스트리 항목의 값 형식입니다. 플러그인끼리 쓰는 레지스트리 하나는 `PluginRegistry` 로 다룹니다. `RegistryEditor` 는 Paper 플러그인 호환 계층이 레지스트리를 읽는 동안 끼어들 때 쓰는 자리이며, 일반 플러그인은 `LifecycleEvents.GAME_REGISTRIES` 를 사용하세요.

## 관련 레퍼런스

- [레지스트리](ref:registry) — `GameRegistries`·`PluginRegistries`·`EnchantmentDefinition`·`WolfVariant`·`PaintingVariant`
- [데이터 팩](ref:datapack) — `DataPacks`
- [플러그인](ref:plugin) — `PluginBootstrap`·`LifecycleEvents`·`GameRegistrar`
- [월드 생성](ref:worldgen) — `BiomeDefinition`·`DimensionTypeDefinition`
