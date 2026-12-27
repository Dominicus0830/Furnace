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
    /** 동굴 덩굴이 자랄 때 발광 열매가 달릴 확률(%, 100 = 바닐라 11%). */
    public static final GameKey GLOW_BERRY_PERCENT = integer(GROWTH, "glow-berry-chance-percent", 100).range(0, 1000).add();

    private static final GameGroup BLOCK_CHANGES = group("block-changes");

    /** 식물이 아닌 블록이 저절로 바뀌는 속도(%). */
    public static final GameKey CHANGE_SPEED = number(BLOCK_CHANGES, "speed-percent", 100).range(0, 10_000).by(TypeScope.CHANGING).add();

    // ------------------------------------------------------------------ hunger: 허기 소모(Spigot hunger.*). 기본은 바닐라 값

    private static final GameGroup HUNGER = group("hunger");

    public static final GameKey JUMP_EXHAUSTION = number(HUNGER, "jump-walk-exhaustion", 0.05).range(0, 40).add();
    public static final GameKey SPRINT_JUMP_EXHAUSTION = number(HUNGER, "jump-sprint-exhaustion", 0.2).range(0, 40).add();
    public static final GameKey COMBAT_EXHAUSTION = number(HUNGER, "combat-exhaustion", 0.1).range(0, 40).add();
    /** 배고픔 칸 18 이상에서 체력 1 을 채울 때 드는 소모(포화로 빨리 채우는 쪽은 바닐라 그대로). */
    public static final GameKey REGEN_EXHAUSTION = number(HUNGER, "regen-exhaustion", 6.0).range(0, 40).add();
    /** 헤엄·물속 걷기 1m 당. */
    public static final GameKey SWIM_EXHAUSTION = number(HUNGER, "swim-multiplier", 0.01).range(0, 40).add();
    /** 달리기 1m 당. */
    public static final GameKey SPRINT_EXHAUSTION = number(HUNGER, "sprint-multiplier", 0.1).range(0, 40).add();
    /** 걷기·웅크려 걷기 1m 당. */
    public static final GameKey WALK_EXHAUSTION = number(HUNGER, "other-multiplier", 0.0).range(0, 40).add();

    // ------------------------------------------------------------------ environment: 날씨·불

    private static final GameGroup ENVIRONMENT = group("environment");

    /** 천둥 치는 동안 청크마다 틱당 1/이 값으로 번개가 친다. 0 이면 치지 않는다. */
    public static final GameKey THUNDER_CHANCE = integer(ENVIRONMENT, "thunder-chance", 100_000).atLeast(0).add();
    public static final GameKey DISABLE_THUNDER = bool(ENVIRONMENT, "disable-thunder", false).add();
    /** 물이 얼고 눈이 쌓이고 가마솥에 빗물·눈이 담기는 것을 끈다. */
    public static final GameKey DISABLE_ICE_AND_SNOW = bool(ENVIRONMENT, "disable-ice-and-snow", false).add();
    /** 불이 다음에 움직이기까지의 틱(여기에 0~9 가 더해진다). */
    public static final GameKey FIRE_TICK_DELAY = ticks(ENVIRONMENT, "fire-tick-delay", 30).atLeast(1).add();

    // ------------------------------------------------------------------ item-obfuscation: 남에게 보이는 장비의 정보 가리기(Paper anticheat.obfuscation.items)

    private static final GameGroup OBFUSCATION = group("item-obfuscation");

    /** 남의 장비 내구도를 새것처럼 보낸다. */
    public static final GameKey OBFUSCATE_DURABILITY = bool(OBFUSCATION, "hide-durability", false).add();
    /** 남의 장비에서 이름·설명·인챈트·책 내용·개수를 지운다. */
    public static final GameKey OBFUSCATE_META = bool(OBFUSCATION, "hide-itemmeta", false).add();
    /** 남의 나침반이 가리키는 자석석 위치를 지운다. */
    public static final GameKey OBFUSCATE_VISUAL_META = bool(OBFUSCATION, "hide-itemmeta-with-visual-effects", false).add();

    // ------------------------------------------------------------------ seeds: 구조물·슬라임 청크 시드(Spigot seed-*). -1 = 바닐라(데이터 팩) 값

    private static final GameGroup SEEDS = group("seeds");

    public static final GameKey SEED_VILLAGE = seed("village");
    public static final GameKey SEED_DESERT = seed("desert");
    public static final GameKey SEED_IGLOO = seed("igloo");
    public static final GameKey SEED_JUNGLE = seed("jungle");
    public static final GameKey SEED_SWAMP = seed("swamp");
    public static final GameKey SEED_OUTPOST = seed("outpost");
    public static final GameKey SEED_MONUMENT = seed("monument");
    public static final GameKey SEED_MANSION = seed("mansion");
    public static final GameKey SEED_SHIPWRECK = seed("shipwreck");
    public static final GameKey SEED_OCEAN = seed("ocean");
    public static final GameKey SEED_PORTAL = seed("portal");
    public static final GameKey SEED_NETHER = seed("nether");
    public static final GameKey SEED_FOSSIL = seed("fossil");
    public static final GameKey SEED_ENDCITY = seed("endcity");
    public static final GameKey SEED_ANCIENT_CITY = seed("ancientcity");
    public static final GameKey SEED_TRAIL_RUINS = seed("trailruins");
    public static final GameKey SEED_BURIED_TREASURE = seed("buriedtreasure");
    public static final GameKey SEED_MINESHAFT = seed("mineshaft");
    public static final GameKey SEED_STRONGHOLD = seed("stronghold");
    public static final GameKey SEED_SLIME = seed("slime");
    /** 지형 장식 시드(Paper feature-seeds): "minecraft:ore_diamond=123,…". 비면 바닐라. 새로 만드는 청크에만 보이므로 다시 켜야 적용된다. */
    public static final GameKey FEATURE_SEEDS = text(SEEDS, "features", "").restart().add();

    /** 새로 만드는 청크에만 보이므로 다시 켜야 적용된다. */
    private static GameKey seed(String name) { return integer(SEEDS, name, -1).atLeast(-1).restart().add(); }

    // ------------------------------------------------------------------ mobs: 몹 행동(Paper entities.behavior·mob-effects, Spigot). 기본은 바닐라

    private static final GameGroup MOBS = group("mobs");

    public static final GameKey NERF_SPAWNER_MOBS = bool(MOBS, "nerf-spawner-mobs", false).add();
    public static final GameKey NO_CREEPER_CLOUD = bool(MOBS, "disable-creeper-lingering-effect", false).add();
    public static final GameKey NO_CRITS = bool(MOBS, "disable-player-crits", false).add();
    public static final GameKey ALWAYS_DRAGON_EGG = bool(MOBS, "ender-dragons-death-always-places-dragon-egg", false).add();
    public static final GameKey PIGLINS_GUARD_CHESTS = bool(MOBS, "piglins-guard-chests", true).add();
    public static final GameKey ZOMBIES_TARGET_EGGS = bool(MOBS, "zombies-target-turtle-eggs", true).add();
    public static final GameKey NO_CHEST_CATS = bool(MOBS, "disable-chest-cat-detection", false).add();
    public static final GameKey ZOMBIES_TARGET_VILLAGERS = bool(MOBS, "zombie-aggressive-towards-villager", true).add();
    public static final GameKey PIGMEN_PORTAL_SPAWNS = bool(MOBS, "enable-zombie-pigmen-portal-spawns", true).add();
    public static final GameKey NERF_PORTAL_PIGMEN = bool(MOBS, "nerf-pigmen-from-nether-portals", false).add();
    public static final GameKey SPIDERS_POISON_IMMUNE = bool(MOBS, "spiders-immune-to-poison-effect", true).add();
    public static final GameKey UNDEAD_IMMUNE = bool(MOBS, "undead-immune-to-certain-effects", true).add();
    public static final GameKey WITHER_WITHER_IMMUNE = bool(MOBS, "wither-immune-to-wither-effect", true).add();
    public static final GameKey SKELETON_WITHER_IMMUNE = bool(MOBS, "wither-skeleton-immune-to-wither-effect", true).add();
    /** 아기 좀비가 더 빠른 비율(바닐라 0.5 = 50% 빠름). */
    public static final GameKey BABY_ZOMBIE_SPEED = number(MOBS, "baby-zombie-movement-modifier", 0.5).range(-1, 10).add();
    /** 주민이 좀비에게 죽을 때 좀비 주민이 될 확률(%), -1 = 난이도대로(보통 50, 어려움 100). */
    public static final GameKey INFECTION_CHANCE = number(MOBS, "zombie-villager-infection-chance", -1).range(-1, 100).add();

    /** 이 값 이상인 경험치 구슬은 반경 합치기를 하지 않는다, -1 = 늘 합친다. */
    public static final GameKey EXP_MERGE_MAX = integer(MOBS, "experience-merge-max-value", -1).atLeast(-1).add();
    public static final GameKey SPIDER_BORDER_CLIMB = bool(MOBS, "allow-spider-world-border-climbing", true).add();
    /** 문을 부수는 가장 낮은 난이도. default = 바닐라(좀비는 hard, 변명자는 normal). */
    public static final GameKey DOOR_BREAKING = choice(MOBS, "door-breaking-min-difficulty", "default", "default", "easy", "normal", "hard", "never")
            .by(TypeScope.MOB).add();
    public static final GameKey ZOMBIES_ALWAYS_LOOT = bool(MOBS, "zombies-always-pick-up-loot", false).add();
    public static final GameKey SKELETONS_ALWAYS_LOOT = bool(MOBS, "skeletons-always-pick-up-loot", false).add();
    public static final GameKey PARROTS_STAY = bool(MOBS, "parrots-are-unaffected-by-player-movement", false).add();
    public static final GameKey NERFED_SHOULD_JUMP = bool(MOBS, "spawner-nerfed-mobs-should-jump", false).add();
    public static final GameKey TARGET_FOLLOW_RANGE = bool(MOBS, "entities-target-with-follow-range", false).add();
    /** 참(바닐라) = 상태를 훑을 때 엔드 포털이 없으면 남아 있는 드래곤을 없앤다. 거짓(Paper 기본) = 둔다. */
    public static final GameKey SHOULD_REMOVE_DRAGON = bool(MOBS, "should-remove-dragon", true).add();
    public static final GameKey SNIFFER_HATCH = ticks(MOBS, "sniffer-hatch-ticks", 24000).atLeast(3).add();
    public static final GameKey SNIFFER_BOOSTED_HATCH = ticks(MOBS, "sniffer-boosted-hatch-ticks", 12000).atLeast(3).add();

    // ------------------------------------------------------------------ mob-spawning: 스폰 조건(Paper entities.spawning)

    public static final GameKey PHANTOM_ATTEMPT_MIN = integer(MOB_SPAWNING, "phantom-attempt-min-seconds", 60).range(1, 100_000).add();
    public static final GameKey PHANTOM_ATTEMPT_MAX = integer(MOB_SPAWNING, "phantom-attempt-max-seconds", 119).range(1, 100_000).add();
    public static final GameKey ALL_SLIME_CHUNKS = bool(MOB_SPAWNING, "all-chunks-are-slime-chunks", false).add();
    public static final GameKey SLIME_CHUNK_MAX_Y = integer(MOB_SPAWNING, "slime-chunk-max-height", 40).range(-2048, 2048).add();
    public static final GameKey SLIME_SWAMP_MIN_Y = integer(MOB_SPAWNING, "slime-swamp-min-height", 50).range(-2048, 2048).add();
    public static final GameKey SLIME_SWAMP_MAX_Y = integer(MOB_SPAWNING, "slime-swamp-max-height", 70).range(-2048, 2048).add();
    /** -9999 = 바닐라(해수면-13 ~ 해수면). */
    public static final GameKey WATER_ANIMAL_MIN_Y = integer(MOB_SPAWNING, "water-animal-min-height", -9999).range(-9999, 2048).add();
    public static final GameKey WATER_ANIMAL_MAX_Y = integer(MOB_SPAWNING, "water-animal-max-height", -9999).range(-9999, 2048).add();
    /** 참(바닐라) = 사라질 수 있는 몹은 모두 센다. 거짓(Paper 기본) = 자연 스폰·청크 생성으로 나온 몹만. */
    public static final GameKey COUNT_ALL_MOBS = bool(MOB_SPAWNING, "count-all-mobs-for-spawning", true).add();
    public static final GameKey SPAWNER_EGG_LOCK = bool(MOB_SPAWNING, "disable-spawner-spawn-egg-transformation", false).add();
    public static final GameKey GOLEMS_IN_AIR = bool(MOB_SPAWNING, "iron-golems-can-spawn-in-air", false).add();
    /** 번개가 해골마 함정이 될 확률(지역 난이도를 곱한다), -1 = 바닐라 0.01. */
    public static final GameKey SKELETON_HORSE_CHANCE = number(MOB_SPAWNING, "skeleton-horse-thunder-chance", -1).range(-1, 1).add();

    // ------------------------------------------------------------------ patrols·wandering-trader

    private static final GameGroup PATROLS = group("pillager-patrols");

    public static final GameKey NO_PATROLS = bool(PATROLS, "disable", false).add();
    public static final GameKey PATROL_CHANCE = number(PATROLS, "spawn-chance", 0.2).range(0, 1).add();
    /** 다음 순찰대까지의 틱(여기에 0~1199 가 더해진다). */
    public static final GameKey PATROL_DELAY = ticks(PATROLS, "spawn-delay", 12000).atLeast(1).add();
    public static final GameKey PATROL_START_DAY = integer(PATROLS, "start-day", 5).atLeast(0).add();

    /** 순찰대 타이머·시작 날짜를 플레이어마다(Paper 처럼 플레이어를 먼저 고른다). */
    public static final GameKey PATROL_DELAY_PER_PLAYER = bool(PATROLS, "spawn-delay-per-player", false).add();
    public static final GameKey PATROL_START_PER_PLAYER = bool(PATROLS, "start-per-player", false).add();

    private static final GameGroup TRADER = group("wandering-trader");

    public static final GameKey TRADER_CHANCE_MIN = integer(TRADER, "spawn-chance-min", 25).range(0, 100).add();
    public static final GameKey TRADER_CHANCE_MAX = integer(TRADER, "spawn-chance-max", 75).range(0, 100).add();
    public static final GameKey TRADER_CHANCE_STEP = integer(TRADER, "spawn-chance-failure-increment", 25).range(0, 100).add();
    public static final GameKey TRADER_DAY = ticks(TRADER, "spawn-day-length", 24000).atLeast(1).add();
    public static final GameKey TRADER_MINUTE = ticks(TRADER, "spawn-minute-length", 1200).atLeast(1).add();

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

    public static final GameKey ONLY_PLAYERS_COLLIDE = bool(COLLISIONS, "only-players-collide", false).add();
    public static final GameKey VEHICLE_COLLISIONS = bool(COLLISIONS, "allow-vehicle-collisions", true).add();
    public static final GameKey CLIMBING_CRAMMING_FIX = bool(COLLISIONS, "fix-climbing-bypassing-cramming-rule", false).add();

    // ------------------------------------------------------------------ 추적 거리의 높이(Paper entities.tracking-range-y). -1 = 높이는 따지지 않음

    public static final GameKey TRACKING_Y = bool(TRACKING, "y-enabled", false).add();
    public static final GameKey TRACKING_Y_PLAYERS = integer(TRACKING, "y-players", -1).atLeast(-1).add();
    public static final GameKey TRACKING_Y_ANIMALS = integer(TRACKING, "y-animals", -1).atLeast(-1).add();
    public static final GameKey TRACKING_Y_MONSTERS = integer(TRACKING, "y-monsters", -1).atLeast(-1).add();
    public static final GameKey TRACKING_Y_MISC = integer(TRACKING, "y-misc", -1).atLeast(-1).add();
    public static final GameKey TRACKING_Y_DISPLAY = integer(TRACKING, "y-display", -1).atLeast(-1).add();
    public static final GameKey TRACKING_Y_OTHER = integer(TRACKING, "y-other", -1).atLeast(-1).add();

    // ------------------------------------------------------------------ fixes: Paper fixes.*(기본값은 Paper 1.20.1). 높이 2048 은 건축 한도 위라 꺼짐과 같다

    private static final GameGroup FIXES = group("fixes");

    public static final GameKey PEARL_EXPLOIT_FIX = bool(FIXES, "disable-unloaded-chunk-enderpearl-exploit", true).add();
    public static final GameKey FALLING_BLOCK_HEIGHT = integer(FIXES, "falling-block-height-nerf", 2048).range(-2048, 2048).add();
    public static final GameKey TNT_HEIGHT = integer(FIXES, "tnt-entity-height-nerf", 2048).range(-2048, 2048).add();
    public static final GameKey TNT_IN_WATER_FIX = bool(FIXES, "prevent-tnt-from-moving-in-water", false).add();
    public static final GameKey SPLIT_OVERSTACKED_LOOT = bool(FIXES, "split-overstacked-loot", true).add();
    public static final GameKey ITEM_WALL_MERGE_FIX = bool(FIXES, "fix-items-merging-through-walls", false).add();

    // ------------------------------------------------------------------ maps: Paper maps.*

    private static final GameGroup MAPS = group("maps");

    /** 지도 하나의 표식이 이 수 이상이면 액자 표식을 더 달지 않는다. -1 = 제한 없음(바닐라, Paper 기본은 128). */
    public static final GameKey MAP_FRAME_CURSOR_LIMIT = integer(MAPS, "item-frame-cursor-limit", -1).atLeast(-1).add();
    public static final GameKey MAP_FRAME_CURSOR_INTERVAL = ticks(MAPS, "item-frame-cursor-update-interval", 10).atLeast(0).add();

    // ------------------------------------------------------------------ misc: Paper misc.*

    private static final GameGroup MISC = group("misc");

    /** 거짓이면 스폰 둘레 청크를 붙들어 두지 않는다(Paper spawn.keep-spawn-loaded). 다시 켜야 적용. */
    public static final GameKey KEEP_SPAWN_LOADED = bool(MISC, "keep-spawn-loaded", true).add();
    /** 스폰 보호 안에서도 표지판은 누를 수 있다(Paper spawn.allow-using-signs-inside-spawn-protection). */
    public static final GameKey SPAWN_PROTECTION_SIGNS = bool(MISC, "allow-using-signs-inside-spawn-protection", false).add();

    public static final GameKey DISABLE_END_CREDITS = bool(MISC, "disable-end-credits", false).add();
    public static final GameKey MAX_LEASH_DISTANCE = number(MISC, "max-leash-distance", 10).range(0, 1024).add();
    public static final GameKey KEEP_SPRINT_ON_ATTACK = bool(MISC, "disable-sprint-interruption-on-attack", false).add();
    public static final GameKey SHIELD_BLOCKING_DELAY = integer(MISC, "shield-blocking-delay", 5).range(0, 72000).add();
    public static final GameKey ABSOLUTE_PROJECTILE_VELOCITY = bool(MISC, "disable-relative-projectile-velocity", false).add();
    public static final GameKey NO_UNLOADED_MOVE = bool(MISC, "prevent-moving-into-unloaded-chunks", false).add();
    public static final GameKey SIGN_COMMAND_FAILURES = bool(MISC, "show-sign-click-command-failure-msgs-to-player", false).add();
    public static final GameKey PATHFIND_ON_BLOCK_UPDATE = bool(MISC, "update-pathfinding-on-block-update", true).add();
    /** 지역 난이도에 쓰는 청크 머문 시간을 이 값으로, -1 = 실제 시간. */
    public static final GameKey FIXED_INHABITED_TIME = integer(MISC, "fixed-chunk-inhabited-time", -1).atLeast(-1).add();
    /** 액자·그림이 붙어 있을 수 있는지 보는 주기. */
    public static final GameKey HANGING_TICKS = ticks(MISC, "hanging-tick-frequency", 100).atLeast(1).add();
    /** 한 틱에 움직이는 점화된 TNT 수(월드), -1 = 제한 없음. */
    public static final GameKey MAX_TNT_PER_TICK = integer(MISC, "max-tnt-per-tick", -1).atLeast(-1).add();

    // ------------------------------------------------------------------ entity-ticking: 갑옷 거치대·표지(marker)

    private static final GameGroup ENTITY_TICKING = group("entity-ticking");

    public static final GameKey ARMOR_STAND_TICK = bool(ENTITY_TICKING, "armor-stands", true).add();
    public static final GameKey ARMOR_STAND_COLLISIONS = bool(ENTITY_TICKING, "armor-stand-collision-lookups", true).add();

    // ------------------------------------------------------------------ sounds: 온 월드에 들리는 소리의 반경(블록), 0 = 온 월드

    private static final GameGroup SOUNDS = group("global-sounds");

    public static final GameKey WITHER_SOUND_RADIUS = integer(SOUNDS, "wither-spawn-radius", 0).atLeast(0).add();
    public static final GameKey PORTAL_SOUND_RADIUS = integer(SOUNDS, "end-portal-radius", 0).atLeast(0).add();
    public static final GameKey DRAGON_SOUND_RADIUS = integer(SOUNDS, "dragon-death-radius", 0).atLeast(0).add();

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
