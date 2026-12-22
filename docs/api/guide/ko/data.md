+++
title = "데이터"
description = "영속 데이터(PDC), NBT 와 SNBT, 설정 파일(YAML·TOML·JSON), 이전 버전 데이터 변환."
+++

## 영속 데이터

플러그인이 만든 값을 게임 객체에 붙여, 그 객체와 함께 저장하는 기능입니다. Bukkit 의 PersistentDataContainer 와 같습니다. 값은 바닐라의 `PublicBukkitValues` 태그에 저장되므로, Paper 에서 가져온 월드의 값도 그대로 읽을 수 있습니다.

| 대상 | 읽기 | 쓰기 |
|---|---|---|
| 엔티티·플레이어 | `entity.persistentData()` | `editPersistentData(edit)`·소유 스레드에서 `editPersistentDataNow` |
| 아이템 | `stack.persistentData()` | `stack.withPersistentData(edit)`(새 `ItemStack`) |
| 청크 | `chunk.persistentData()` | `chunk.editPersistentData(edit)` |
| 블록 엔티티 | `world.blockEntityNbt(pos)` | `world.editBlockEntityPersistentData(pos, edit)` |
| 오프라인 플레이어 | `offline.persistentData()` | `offline.editPersistentData(edit)` |

```java
import java.util.List;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.persistence.PersistentDataType;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class Quests extends FurnacePlugin {

    static final String DONE = "quests:done";
    static final PersistentDataType<List<String>> NAMES = PersistentDataType.list(PersistentDataType.STRING);

    void complete(Player player, String quest) {
        player.editPersistentData(pdc -> {
            var done = new java.util.ArrayList<>(pdc.getOrDefault(DONE, NAMES, List.of()));
            done.add(quest);
            pdc.set(DONE, NAMES, done);
        });
    }

    boolean hasDone(Player player, String quest) {
        return player.persistentData().getOrDefault(DONE, NAMES, List.of()).contains(quest);
    }
}
```

- 키는 `플러그인:이름` 형식입니다.
- 값 형식: `BYTE`·`SHORT`·`INTEGER`·`LONG`·`FLOAT`·`DOUBLE`·`STRING`·`BOOLEAN`·`BYTE_ARRAY`·`INTEGER_ARRAY`·`LONG_ARRAY`, 컨테이너 `TAG_CONTAINER`(`pdc.newContainer()`), 리스트 `PersistentDataType.list(종류)`.
- 엔티티 핸들의 `persistentData()` 는 핸들을 만든 시점의 값입니다. 값을 변경한 뒤 다시 읽으려면 `refresh()` 로 새 핸들을 받아서 읽으세요.

### 내 타입 저장하기

`PersistentDataType.mapped` 로 자바 타입과 저장 형식 사이의 변환을 한 번만 정의하면, 그 타입을 그대로 읽고 쓸 수 있습니다.

```java
import java.util.UUID;
import org.domi.furnace.api.persistence.PersistentDataType;

public final class Types {

    public static final PersistentDataType<UUID> UUID_TEXT = PersistentDataType.mapped(
            "quests:uuid", UUID.class, PersistentDataType.STRING, UUID::toString, UUID::fromString);
}
```

## NBT

바닐라 NBT 를 그대로 다루려면 `NbtCompound`·`NbtList` 를 사용합니다. SNBT(명령에서 쓰는 문자열 형식)를 파싱해 NBT 를 만들 수 있고, NBT 를 SNBT 문자열로 변환할 수도 있습니다.

```java
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.nbt.NbtCompound;

public final class Statues {

    static void freeze(Entity mob) {
        // /data merge entity … {NoAI:1b,Silent:1b,Tags:["statue"]} 와 같다
        mob.mergeNbt(NbtCompound.parse("{NoAI:1b,Silent:1b,Tags:[\"statue\"]}"));
    }

    static void logHealth(Entity mob) {
        mob.readNbt().thenAccept(nbt -> System.out.println(nbt.getFloat("Health") + " / " + nbt));
    }
}
```

`NbtCompound` 에는 `putInt`·`putString`·`putUuid`·`putCompound`·`putList` 등이 있고, 각각에 대응하는 `get…` 메서드도 있습니다. `toString()` 은 키를 정렬한 한 줄짜리 SNBT 를 반환합니다. 중첩 경로를 만들 때는 `compound(key)`·`list(key)` 를 쓰면 없을 때 새로 만들어 붙여 줍니다. 태그 하나만 다루려면 `Snbt.parse`·`Snbt.write` 를 사용합니다. 문법이 틀리면 위치를 담은 `SnbtParseException` 이 발생합니다.

## 설정 파일

`config()` 는 플러그인 폴더의 `config.yml`(없으면 `config.toml`·`config.json`)을 읽습니다. 그 밖의 파일은 `Config.load(path)` 로 직접 불러옵니다. 세 형식 모두 같은 `ConfigSection` 으로 다루며, 외부 라이브러리 없이 동작합니다.

```java
import java.io.IOException;
import org.domi.furnace.api.config.Config;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class Arenas extends FurnacePlugin {

    @Override
    public void onEnable() {
        saveDefaultConfig();                                     // jar 안 config.yml 을 처음 한 번 복사
        var root = config().root();
        int max = root.getInt("arena.max-players", 16);
        for (String name : root.getSection("arena.maps").keys(false)) {
            logger().info("맵 " + name + " · 최대 " + max + "명");
        }

        try {
            Config stats = Config.loadOrEmpty(dataFolder().resolve("stats.toml"));
            stats.root().set("starts", stats.root().getInt("starts", 0) + 1);
            stats.save();                                        // 주석을 지키고 원자적으로 쓴다
        } catch (IOException e) {
            logger().warning("stats.toml 을 쓰지 못했습니다: " + e.getMessage());
        }
    }
}
```

- 경로는 `a.b.c` 처럼 점(`.`)으로 하위 섹션을 구분합니다.
- 값은 `getString`·`getInt`·`getLong`·`getDouble`·`getBoolean`·`getList`·`getStringList`·`getSection`·`getSectionList` 로 읽고, 값의 형식은 `isString`·`isNumber`… 로 확인합니다.
- jar 안에 같은 이름의 파일이 있으면 그 파일이 기본값이 됩니다. `copyDefaults()` 는 새로 추가된 기본 키를 사용자 파일에 덧붙입니다.
- 주석과 키 순서를 유지한 채 저장합니다. 임시 파일에 먼저 쓴 뒤 교체하므로, 저장하는 도중 서버가 종료되어도 파일이 일부만 기록된 채 남지 않습니다.
- 문법 오류가 있으면 오류 위치(줄·열)와 해당 줄의 내용을 담은 `ConfigParseException` 을 던집니다.
- `reloadConfig()` 로 다시 불러오고 `saveConfig()` 로 저장합니다.
- 주석은 `getComments`·`setComments`·`setInlineComment`·`setHeader` 로 코드에서도 다룰 수 있습니다.
- 파일 없이 문자열을 다루려면 `ConfigFormat.YAML.parse(text)`·`write(section)` 을 사용합니다.

## 이전 버전 데이터 변환

이전 버전이나 다른 서버에서 가져온 블록 이름·블록 상태·아이템·블록 엔티티·엔티티 NBT 를 현재 버전(1.21.1, DataVersion 3955) 형식으로 변환합니다. 바닐라 데이터 픽서와 같은 변환 규칙을 사용합니다.

```java
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class Importer extends FurnacePlugin {

    void importOld(NbtCompound oldItem, int dataVersion) {
        var fixer = server().dataFixer();
        String grass = fixer.fixBlockName("minecraft:grass", 1631);       // minecraft:short_grass
        NbtCompound item = fixer.supports(dataVersion) ? fixer.fixItemStack(oldItem, dataVersion) : oldItem;
        logger().info(grass + " · " + item);
    }
}
```

1.13(DataVersion 1452) 이후의 데이터를 변환할 수 있습니다. 입력 데이터는 수정하지 않고 변환한 사본을 반환하며, 아무 스레드에서나 호출할 수 있습니다. 구조물 템플릿을 읽을 때도 같은 데이터 픽서를 거칩니다.

## 관련 레퍼런스

- [영속 데이터](ref:persistence) — `PersistentDataContainer`·`PersistentDataType`·`PersistentDataView`
- [NBT](ref:nbt) — `NbtCompound`·`NbtList`·`NbtDataFixer`
- [설정 파일](ref:config) — `Config`·`ConfigSection`·`ConfigFormat`
