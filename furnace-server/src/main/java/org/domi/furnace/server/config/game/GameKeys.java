// furnace.yml 의 키 표. 여기에 한 줄 더하면 파일 만들기·설명 주석(ko/en)·월드별·종류별 값·명령·다시 읽기·플러그인 API 가 모두 따라온다.
//
// 새 키를 넣는 법:
//   1. 묶음이 없으면 group("이름") 으로 만든다. enabled 스위치는 저절로 생긴다(끄면 그 묶음에 적은 값을 무시하고 기본 동작).
//      꺼짐에 이미 뜻이 있는 기능 묶음은 feature("이름") 으로 만들고 enabled 를 키로 직접 넣는다.
//   2. 키 한 줄을 넣는다. 기본값은 아무것도 안 적은 서버의 지금 동작이어야 한다.
//   3. furnace-lang 의 en·ko 에 game.group.<묶음>, game.help.<묶음>.<키> 를 넣는다(GameKeysTest 가 빠진 것을 잡는다).
//   4. 쓰는 곳은 level.game().i(GameKeys.키) 처럼 읽는다. 값은 월드마다 미리 풀어 둔 배열이라 자주 도는 길에서 읽어도 된다.
//      한 동작에서 여러 번 읽으면 GameValues 를 지역 변수에 담아 쓴다(도는 중에 값이 바뀌어도 한 동작은 한 벌로 끝난다).
package org.domi.furnace.server.config.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.block.types.PortalForcer;
import org.domi.furnace.server.config.Config;
import org.domi.furnace.server.config.EntityActivationSettings;
import org.domi.furnace.server.config.EntityHandleSettings;
import org.domi.furnace.server.config.game.GameKey.Builder;
import org.domi.furnace.server.config.game.GameKey.Kind;
import org.domi.furnace.server.entity.EntityType;
import org.domi.furnace.server.entity.spawn.EntityMeta;
import org.domi.furnace.server.entity.spawn.MobCategory;
import org.domi.furnace.server.entity.spawn.SpawnConfig;

public final class GameKeys {

    private GameKeys() {}

    private static final Map<String, GameGroup> GROUPS = new LinkedHashMap<>();
    private static final List<GameKey> KEYS = new ArrayList<>();
    private static final Map<String, GameKey> BY_PATH = new LinkedHashMap<>();

    // ------------------------------------------------------------------ items: 땅에 떨어진 아이템

    private static final GameGroup ITEMS = group("items");

    /** 떨어진 아이템이 사라지는 나이(틱), -1 이면 사라지지 않는다. */
    public static final GameKey ITEM_DESPAWN = ticks(ITEMS, "despawn-ticks", 6000).atLeast(-1).by(TypeScope.ITEM).add();

    // ------------------------------------------------------------------ anti-xray: 엑스레이 막기(이름·기본값은 Paper anticheat.anti-xray)

    private static final GameGroup ANTI_XRAY = feature("anti-xray");
    private static final org.domi.furnace.server.world.AntiXraySettings XRAY = org.domi.furnace.server.world.AntiXraySettings.DEFAULT;

    public static final GameKey ANTI_XRAY_ENABLED = bool(ANTI_XRAY, "enabled", XRAY.enabled()).add();
    public static final GameKey ANTI_XRAY_ENGINE_MODE = integer(ANTI_XRAY, "engine-mode", XRAY.engineMode()).range(1, 3).add();
    public static final GameKey ANTI_XRAY_MAX_HEIGHT = integer(ANTI_XRAY, "max-block-height", XRAY.maxBlockHeight()).range(-2048, 2048).add();
    public static final GameKey ANTI_XRAY_UPDATE_RADIUS = integer(ANTI_XRAY, "update-radius", XRAY.updateRadius()).atLeast(0).add();
    public static final GameKey ANTI_XRAY_LAVA = bool(ANTI_XRAY, "lava-obscures", XRAY.lavaObscures()).add();
    public static final GameKey ANTI_XRAY_PERMISSION = bool(ANTI_XRAY, "use-permission", XRAY.usePermission()).add();
    public static final GameKey ANTI_XRAY_HIDDEN = list(ANTI_XRAY, "hidden-blocks", XRAY.hiddenBlocks()).add();
    public static final GameKey ANTI_XRAY_REPLACEMENT = list(ANTI_XRAY, "replacement-blocks", XRAY.replacementBlocks()).add();

    // ------------------------------------------------------------------ mob-spawning: 자연 스폰

    private static final GameGroup MOB_SPAWNING = group("mob-spawning");

    /** 몹 묶음의 월드 상한(청크 289 칸당 마릿수). 0 이면 새로 스폰하지 않는다. -1 은 바닐라 값. */
    public static final GameKey SPAWN_LIMIT = integer(MOB_SPAWNING, "limit", -1).range(-1, SpawnConfig.MAX_CAP).onlyBy(TypeScope.CATEGORY)
            .typeDefault(i -> category(i).max()).legacyTyped("spawn.limit.").add();
    /** 플레이어 한 명 둘레(128칸)의 상한. */
    public static final GameKey SPAWN_PLAYER_LIMIT = integer(MOB_SPAWNING, "player-limit", -1).range(-1, SpawnConfig.MAX_CAP).onlyBy(TypeScope.CATEGORY)
            .typeDefault(i -> category(i).max()).legacyTyped("spawn.player-limit.").add();
    /** 스폰을 시도하는 주기. 0 이면 시도하지 않는다. */
    public static final GameKey SPAWN_INTERVAL = ticks(MOB_SPAWNING, "interval-ticks", 1).atLeast(0).onlyBy(TypeScope.CATEGORY)
            .typeDefault(i -> category(i).isPersistent() ? 400 : 1).add();
    /** 플레이어·월드 스폰 지점에서 이보다 가까우면 스폰하지 않는다(칸). */
    public static final GameKey SPAWN_MIN_DISTANCE = number(MOB_SPAWNING, "min-player-distance", 24).range(0, 128).by(TypeScope.CATEGORY).add();
    public static final GameKey SPAWN_POINT_DISTANCE = number(MOB_SPAWNING, "min-spawn-point-distance", 24).range(0, 10_000).add();
    /** 플레이어에서 이 청크 수 안에서만 스폰한다(Spigot mob-spawn-range). */
    public static final GameKey SPAWN_RANGE = integer(MOB_SPAWNING, "range-chunks", 8).range(1, 8).add();
    /** 그 몹이 뽑혔을 때 실제로 스폰할 확률(%). */
    public static final GameKey SPAWN_CHANCE = number(MOB_SPAWNING, "chance-percent", 100).range(0, 100).onlyBy(TypeScope.MOB).add();
    /** 그 몹만의 상한(청크 289 칸당), -1 이면 묶음 상한만. */
    public static final GameKey SPAWN_MOB_LIMIT = integer(MOB_SPAWNING, "mob-limit", -1).range(-1, SpawnConfig.MAX_CAP).onlyBy(TypeScope.MOB).add();

    /** 몬스터가 스폰할 수 있는 가장 밝은 블록 빛, -1 = 차원이 정한 값(1.18 부터 오버월드 0). 15 면 1.18 앞처럼 블록 빛을 따로 보지 않는다. */
    public static final GameKey MONSTER_BLOCK_LIGHT = integer(MOB_SPAWNING, "monster-max-block-light", -1).range(-1, 15).by(TypeScope.MOB).add();

    // ------------------------------------------------------------------ chunk-mob-limit: 한 청크에 모이는 몹

    private static final GameGroup CHUNK_LIMIT = group("chunk-mob-limit");

    /** 한 청크에 몹이 이만큼 있으면 더 태어나지 않는다, -1 이면 제한 없음. */
    public static final GameKey CHUNK_MOBS = integer(CHUNK_LIMIT, "all-mobs", -1).atLeast(-1).add();
    /** 같은 종류의 몹이 이만큼 있으면 그 종류는 더 태어나지 않는다, -1 이면 제한 없음. */
    public static final GameKey CHUNK_SAME_MOB = integer(CHUNK_LIMIT, "same-mob", -1).atLeast(-1).by(TypeScope.MOB).add();

    // ------------------------------------------------------------------ mob-despawn: 멀어진 몹이 사라지기

    private static final GameGroup MOB_DESPAWN = group("mob-despawn");

    /** 가장 가까운 플레이어가 이보다 멀면 바로 사라진다(칸), -1 이면 거리로는 바로 사라지지 않는다. */
    public static final GameKey DESPAWN_HARD = integer(MOB_DESPAWN, "hard-distance", 128).atLeast(-1).by(TypeScope.MOB)
            .typeDefault(i -> EntityMeta.category(EntityType.registryName(i)).despawnDistance()).add();
    /** 이보다 멀고 한동안 가만히 있었으면 가끔 사라진다, -1 이면 그러지 않는다. */
    public static final GameKey DESPAWN_SOFT = integer(MOB_DESPAWN, "soft-distance", MobCategory.NO_DESPAWN_DISTANCE).atLeast(-1).by(TypeScope.MOB).add();
    /** 그 "한동안"의 틱. */
    public static final GameKey DESPAWN_IDLE = ticks(MOB_DESPAWN, "idle-ticks", 600).atLeast(0).by(TypeScope.MOB).add();

    private static MobCategory category(int ordinal) { return MobCategory.values()[ordinal]; }

    // ------------------------------------------------------------------ projectiles: 화살·삼지창

    private static final GameGroup PROJECTILES = group("projectiles");

    /** 박힌(또는 오래 난) 화살이 사라지기까지의 틱. */
    public static final GameKey ARROW_DESPAWN = ticks(PROJECTILES, "arrow-despawn-ticks", 1200).atLeast(-1).add();
    /** 줍지 못하는 화살(크리에이티브로 쏜 것), -2 = arrow-despawn-ticks 와 같다. */
    public static final GameKey CREATIVE_ARROW_DESPAWN = ticks(PROJECTILES, "creative-arrow-despawn-ticks", -2).atLeast(-2).add();
    /** 사람이 쏘지 않은 화살(몹·발사기), -2 = arrow-despawn-ticks 와 같다. */
    public static final GameKey MOB_ARROW_DESPAWN = ticks(PROJECTILES, "non-player-arrow-despawn-ticks", -2).atLeast(-2).add();
    public static final GameKey TRIDENT_DESPAWN = ticks(PROJECTILES, "trident-despawn-ticks", 1200).atLeast(-1).add();

    // ------------------------------------------------------------------ hoppers: 호퍼(깔때기)

    private static final GameGroup HOPPERS = group("hoppers");

    /** 하나 옮긴 뒤 쉬는 틱. */
    public static final GameKey HOPPER_TRANSFER = ticks(HOPPERS, "transfer-ticks", 8).atLeast(1).add();
    /** 한 번에 옮기는 수(호퍼 수레가 위 용기에서 꺼내는 수도). */
    public static final GameKey HOPPER_AMOUNT = integer(HOPPERS, "transfer-amount", 1).range(1, 64).add();
    /** 옮길 것이 없었을 때 다시 보기까지의 틱. */
    public static final GameKey HOPPER_CHECK = ticks(HOPPERS, "check-ticks", 1).atLeast(1).add();
    /** 옮길 때 플러그인에 알리는가. */
    public static final GameKey HOPPER_MOVE_EVENT = bool(HOPPERS, "move-event", true).add();
    /** 꽉 찬 블록 속의 수레를 찾지 않는가. */
    public static final GameKey HOPPER_IGNORE_OCCLUDED = bool(HOPPERS, "ignore-occluding-blocks", false).add();

    // ------------------------------------------------------------------ growth·block-changes: 무작위 틱으로 자라고 바뀌는 속도

    private static final GameGroup GROWTH = group("growth");

    /** 식물이 자라는 속도(%). 게임룰 randomTickSpeed 에 곱해진다. */
    public static final GameKey GROWTH_SPEED = number(GROWTH, "speed-percent", 100).range(0, 10_000).by(TypeScope.PLANT).add();

    private static final GameGroup BLOCK_CHANGES = group("block-changes");

    /** 식물이 아닌 블록이 저절로 바뀌는 속도(%). */
    public static final GameKey CHANGE_SPEED = number(BLOCK_CHANGES, "speed-percent", 100).range(0, 10_000).by(TypeScope.CHANGING).add();

    // ------------------------------------------------------------------ growth-height: 저절로 자라는 키(칸)

    private static final GameGroup GROWTH_HEIGHT = group("growth-height");

    public static final GameKey CACTUS_HEIGHT = integer(GROWTH_HEIGHT, "cactus", 3).range(1, 512).add();
    public static final GameKey CANE_HEIGHT = integer(GROWTH_HEIGHT, "sugar-cane", 3).range(1, 512).add();
    /** 대나무는 min 부터 네 번에 한 번꼴로 멈추고 max 에서 꼭 멈춘다. */
    public static final GameKey BAMBOO_MAX_HEIGHT = integer(GROWTH_HEIGHT, "bamboo-max", 16).range(1, 512).add();
    public static final GameKey BAMBOO_MIN_HEIGHT = integer(GROWTH_HEIGHT, "bamboo-min", 11).range(1, 512).add();

    // ------------------------------------------------------------------ frosted-ice: 차가운 걸음이 만든 살얼음

    private static final GameGroup FROSTED_ICE = group("frosted-ice");

    public static final GameKey FROSTED_ICE_MELTS = bool(FROSTED_ICE, "melts", true).add();
    /** 한 단계 녹기까지의 틱(이 사이에서 무작위). */
    public static final GameKey FROSTED_ICE_MIN = ticks(FROSTED_ICE, "min-ticks", 20).atLeast(1).add();
    public static final GameKey FROSTED_ICE_MAX = ticks(FROSTED_ICE, "max-ticks", 40).atLeast(1).add();

    // ------------------------------------------------------------------ tick-rates: 일을 얼마나 자주 하는가

    private static final GameGroup TICK_RATES = group("tick-rates");

    /** 스포너를 이 틱마다 한 번 돌린다(스폰 빈도는 그대로), 0 = 멈춤. */
    public static final GameKey SPAWNER_TICKS = ticks(TICK_RATES, "mob-spawner", 1).atLeast(0).add();
    /** 열린 창과 인벤토리의 바뀐 칸을 보내는 주기. */
    public static final GameKey CONTAINER_UPDATE = ticks(TICK_RATES, "container-update", 1).atLeast(1).add();
    /** 주민이 둘레의 일감 블록(농부의 경작지 등)을 찾는 주기. */
    public static final GameKey VILLAGER_WORK_BLOCKS = ticks(TICK_RATES, "villager-work-blocks", 40).atLeast(1).add();
    /** 주민이 침대·작업대·종이 아직 있는지 보는 주기. */
    public static final GameKey VILLAGER_POI_CHECK = ticks(TICK_RATES, "villager-poi-check", 1).atLeast(1).add();
    /** 뇌로 움직이는 몹(주민·피글린·워든·개구리 등)이 둘레를 훑는 간격의 배율(%). */
    public static final GameKey SENSOR_INTERVAL = number(TICK_RATES, "sensor-interval-percent", 100).range(1, 10_000).by(TypeScope.MOB).add();

    // ------------------------------------------------------------------ fishing: 낚시

    private static final GameGroup FISHING = group("fishing");

    /** 물고기가 나타나기까지(이 사이에서 무작위, 비·미끼 마법이 줄인다). */
    public static final GameKey FISHING_MIN_WAIT = ticks(FISHING, "min-wait-ticks", 100).atLeast(1).add();
    public static final GameKey FISHING_MAX_WAIT = ticks(FISHING, "max-wait-ticks", 600).atLeast(1).add();
    /** 나타난 물고기가 찌까지 오는 틱. */
    public static final GameKey FISHING_MIN_APPROACH = ticks(FISHING, "min-approach-ticks", 20).atLeast(1).add();
    public static final GameKey FISHING_MAX_APPROACH = ticks(FISHING, "max-approach-ticks", 80).atLeast(1).add();

    // ------------------------------------------------------------------ entity-save-limit: 청크 파일에 저장하는 엔티티 수(EntitySaveLimit)

    private static final GameGroup SAVE_LIMIT = group("entity-save-limit");

    /** 한 청크에 저장하고 불러오는 그 종류의 수, -1 = 제한 없음. 넘친 것은 사라지므로 종류를 하나씩 적을 때만 듣는다. */
    public static final GameKey ENTITY_SAVE_LIMIT = integer(SAVE_LIMIT, "max-per-chunk", -1).atLeast(-1).onlyBy(TypeScope.MOB).add();

    // ------------------------------------------------------------------ portals: 네더 차원문(도착하는 월드의 값을 쓴다)

    private static final GameGroup PORTALS = group("portals");

    /** 이 칸 안의 차원문을 찾아 잇는다. 128 을 넘으면 다른 region 의 것을 못 보므로 더 늘리지 못한다(RegionBandRadiusTest). */
    public static final GameKey PORTAL_SEARCH = integer(PORTALS, "search-radius", PortalForcer.MAX_SEARCH).range(1, PortalForcer.MAX_SEARCH).add();
    /** 네더에서 찾을 때 반경을 좌표 비(8)로 나누는가. */
    public static final GameKey PORTAL_SCALE = bool(PORTALS, "scale-search-in-nether", true).add();
    /** 새 차원문 자리를 찾는 반경. */
    public static final GameKey PORTAL_CREATE = integer(PORTALS, "create-radius", 16).range(0, 64).add();

    // ------------------------------------------------------------------ treasure-maps: 보물·탐험 지도

    private static final GameGroup TREASURE = group("treasure-maps");

    public static final GameKey TREASURE_MAPS = bool(TREASURE, "make-maps", true).add();
    /** 전리품 상자의 지도가 이미 지도로 나간 곳을 다시 가리켜도 되는가: loot-table = 전리품 표가 정한 대로. */
    public static final GameKey TREASURE_LOOT_FOUND = choice(TREASURE, "found-places-in-loot", "loot-table", "loot-table", "allow", "skip").add();
    public static final GameKey TREASURE_TRADE_FOUND = bool(TREASURE, "found-places-in-trades", false).add();

    // ------------------------------------------------------------------ liquids: 물·용암이 흐르는 속도

    private static final GameGroup LIQUIDS = group("liquids");

    /** 한 칸 흐르는 데 걸리는 틱. */
    public static final GameKey WATER_TICKS = ticks(LIQUIDS, "water-ticks", 5).atLeast(1).add();
    public static final GameKey LAVA_TICKS = ticks(LIQUIDS, "lava-ticks", 30).atLeast(1).add();
    public static final GameKey LAVA_NETHER_TICKS = ticks(LIQUIDS, "lava-in-nether-ticks", 10).atLeast(1).add();
    /** 옆에 용암이 있는 물, -1 = water-ticks 와 같다. */
    public static final GameKey WATER_BY_LAVA_TICKS = ticks(LIQUIDS, "water-next-to-lava-ticks", -1).atLeast(-1).add();

    // ------------------------------------------------------------------ explosions·nether-roof·world-generation

    private static final GameGroup EXPLOSIONS = group("explosions");

    /** 폭발에 밀리는 세기(%), 맞는 쪽의 종류별. */
    public static final GameKey EXPLOSION_KNOCKBACK = number(EXPLOSIONS, "knockback-percent", 100).range(0, 10_000).by(TypeScope.MOB).add();

    private static final GameGroup NETHER_ROOF = group("nether-roof");

    /** 천장 있는 월드에서 이 높이부터 허공 피해를 준다(몹이 아닌 것은 사라진다), -1 = 안 준다. */
    public static final GameKey NETHER_ROOF_DAMAGE = integer(NETHER_ROOF, "damage-from-height", -1).atLeast(-1).add();

    private static final GameGroup WORLD_GENERATION = group("world-generation");

    /** 새로 만드는 청크의 기반암을 한 층으로. */
    public static final GameKey FLAT_BEDROCK = bool(WORLD_GENERATION, "flat-bedrock", false).add();

    // ------------------------------------------------------------------ 엔티티 활성 범위·추적 거리·합치기·밀기: furnace.properties 의 같은 키를 월드별로
    // 푸는 코드는 GameValues.activation()·handles() 하나뿐이다. 이름은 옛 키의 점을 - 로 바꾼 것.

    private static final GameGroup ACTIVATION = feature("entity-activation-range");

    static {
        String p = EntityActivationSettings.PREFIX;
        bool(ACTIVATION, "enabled", EntityActivationSettings.DEFAULT.enabled()).legacy(p + "enabled").help("cfg.help.entity-activation-range.enabled").add();
        for (String[] k : EntityActivationSettings.INT_KEYS) integer(ACTIVATION, k[0].replace('.', '-'), Integer.parseInt(k[1])).legacy(p + k[0]).help(k[2]).add();
        for (String[] k : EntityActivationSettings.BOOL_KEYS) bool(ACTIVATION, k[0], Boolean.parseBoolean(k[1])).legacy(p + k[0]).help(k[2]).add();
    }

    /** 그 종류만의 활성 범위(칸), 0 = 늘 활성, -1 = 위의 묶음 값. */
    public static final GameKey ACTIVATION_RANGE = integer(ACTIVATION, "range", -1).atLeast(-1).onlyBy(TypeScope.MOB).add();

    private static final GameGroup TRACKING = feature("entity-tracking-range");

    static {
        String p = EntityHandleSettings.TRACKING;
        bool(TRACKING, "enabled", EntityHandleSettings.DEFAULT.trackingEnabled()).legacy(p + "enabled").help("cfg.help.entity-tracking-range.enabled").add();
        for (String[] k : EntityHandleSettings.TRACKING_KEYS) integer(TRACKING, k[0], Integer.parseInt(k[1])).atLeast(0).legacy(p + k[0]).help(k[2]).add();
    }

    /** 그 종류만의 추적 거리(칸), 0 = 안 보냄, -1 = 위의 묶음 값. */
    public static final GameKey TRACKING_RANGE = integer(TRACKING, "range", -1).atLeast(-1).onlyBy(TypeScope.MOB).add();

    private static final GameGroup MERGING = group("merge-radius");

    static {
        number(MERGING, "item", EntityHandleSettings.DEFAULT.itemMerge()).atLeast(0).legacy(EntityHandleSettings.ITEM_MERGE).help("cfg.help.merge-radius.item").add();
        number(MERGING, "exp", EntityHandleSettings.DEFAULT.expMerge()).legacy(EntityHandleSettings.EXP_MERGE).help("cfg.help.merge-radius.exp").add();
        bool(MERGING, "items-into-ticking", EntityHandleSettings.DEFAULT.itemMergeIntoTicking()).legacy(EntityHandleSettings.ITEM_MERGE_INTO_TICKING)
                .help("cfg.help.item-merge.always-into-ticking").add();
    }

    private static final GameGroup COLLISIONS = group("collisions");

    static {
        integer(COLLISIONS, "max-entity-collisions", EntityHandleSettings.DEFAULT.maxEntityCollisions()).atLeast(EntityHandleSettings.UNLIMITED)
                .legacy(EntityHandleSettings.MAX_COLLISIONS).help("cfg.help.collisions.max-entity-collisions").add();
        bool(COLLISIONS, "skip-unpushable", EntityHandleSettings.DEFAULT.skipUnpushableCollisions()).legacy(EntityHandleSettings.SKIP_UNPUSHABLE)
                .help("cfg.help.collisions.skip-unpushable").add();
        bool(COLLISIONS, "allow-player-cramming-damage", EntityHandleSettings.DEFAULT.allowPlayerCrammingDamage()).legacy(EntityHandleSettings.PLAYER_CRAMMING)
                .help("cfg.help.collisions.allow-player-cramming-damage").add();
    }

    static final java.util.Set<GameGroup> ACTIVATION_GROUPS = java.util.Set.of(ACTIVATION), HANDLE_GROUPS = java.util.Set.of(TRACKING, MERGING, COLLISIONS);

    // ------------------------------------------------------------------ view: 시야·시뮬레이션 거리(청크). 월드에 옮기는 곳은 ServerCore.configuredDistances 하나다

    private static final GameGroup VIEW = group("view");

    /** 이 월드에서 청크를 불러와 보내는 거리, -1 = server.properties(또는 실행 중 바꾼 서버 값). */
    public static final GameKey VIEW_DISTANCE = integer(VIEW, "view-distance", -1).range(-1, Config.MAX_VIEW_DISTANCE).legacyWorlds("view-distance.").add();
    /** 몹·블록이 움직이는 거리, -1 = 위와 같다. */
    public static final GameKey SIMULATION_DISTANCE = integer(VIEW, "simulation-distance", -1).range(-1, Config.MAX_VIEW_DISTANCE).legacyWorlds("simulation-distance.").add();
    /** 불러오는 범위는 그대로 두고 보내는 거리만, -1 = 시야 거리만큼. */
    public static final GameKey SEND_VIEW_DISTANCE = integer(VIEW, "send-view-distance", -1).range(-1, Config.MAX_VIEW_DISTANCE).add();

    // ------------------------------------------------------------------ 만들기

    private static GameGroup group(String name) { return newGroup(name, false); }

    private static GameGroup feature(String name) { return newGroup(name, true); }

    private static GameGroup newGroup(String name, boolean feature) {
        GameGroup g = new GameGroup(name, feature);
        if (GROUPS.put(name, g) != null) throw new IllegalStateException("duplicate group: " + name);
        return g;
    }

    private static Builder bool(GameGroup g, String name, boolean def) { return new Builder(g, name, Kind.BOOL, def); }

    private static Builder integer(GameGroup g, String name, int def) { return new Builder(g, name, Kind.INT, def); }

    private static Builder ticks(GameGroup g, String name, int def) { return new Builder(g, name, Kind.TICKS, def); }

    private static Builder number(GameGroup g, String name, double def) { return new Builder(g, name, Kind.DOUBLE, def); }

    private static Builder choice(GameGroup g, String name, String def, String... all) { return new Builder(g, name, Kind.CHOICE, def).choices(all); }

    private static Builder text(GameGroup g, String name, String def) { return new Builder(g, name, Kind.TEXT, def); }

    private static Builder list(GameGroup g, String name, List<String> def) { return new Builder(g, name, Kind.LIST, def); }

    static GameKey add(Builder b) {
        GameKey k = new GameKey(KEYS.size(), b);
        if (BY_PATH.put(k.path(), k) != null) throw new IllegalStateException("duplicate key: " + k.path());
        KEYS.add(k);
        b.group.keys.add(k);
        return k;
    }

    // ------------------------------------------------------------------ 찾기

    public static List<GameKey> all() { return Collections.unmodifiableList(KEYS); }

    public static java.util.Collection<GameGroup> groups() { return Collections.unmodifiableCollection(GROUPS.values()); }

    /** 묶음, 없으면 null. */
    public static GameGroup group(CharSequence name) { return GROUPS.get(name.toString()); }

    /** "묶음.키", 없으면 null. */
    public static GameKey byPath(String path) { return BY_PATH.get(path); }

    static int count() { return KEYS.size(); }
}
