// 바닐라 PrimaryLevelData(level.dat 의 Data) — 서버가 쓰는 필드만 꺼내 두고, 읽은 원본 compound 를 함께 보관해
// 저장 시 모르는 필드(다른 서버·모드·향후 기능이 쓴 값)를 그대로 되돌려 쓴다.
package org.domi.furnace.server.world.storage;

import org.domi.furnace.api.GameVersion;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.WorldBorder;
import org.domi.furnace.server.world.gen.carver.LegacyRandom;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.storage.PrimaryLevelData")
public final class LevelData {

    public static final int DATA_VERSION = GameVersion.DATA_VERSION;
    public static final String VERSION_NAME = GameVersion.MINECRAFT;
    /** 바닐라 ANVIL_VERSION_ID. */
    public static final int ANVIL_VERSION = 19133;

    /** 바닐라 1.21.1 GameRules 기본값(level.dat 에 문자열로 저장). 2-6 에서 실제 규칙 엔진으로 대체된다. */
    public static final Map<String, String> DEFAULT_GAME_RULES = defaultGameRules();

    private static final String OVERWORLD = "minecraft:overworld";

    private final NbtCompound raw;
    public String levelName;
    public long seed;
    public boolean generateFeatures;
    public boolean bonusChest;
    public int spawnX, spawnY, spawnZ;
    public float spawnAngle, spawnPitch;
    /** level.dat spawn.dimension(바닐라 RespawnData — /setworldspawn 은 어느 차원에서도 된다). */
    public String spawnDimension = OVERWORLD;
    public GameMode gameType;
    public volatile Difficulty difficulty;
    public volatile boolean difficultyLocked;
    /**
     * 주 월드의 다른 차원(네더·엔드) 난이도. Paper 는 world_nether·world_the_end 의 level.dat 마다 따로 두지만 바닐라 배치에는 그 파일이 없어
     * 주 level.dat 의 furnace:dimension_difficulty {차원: 번호} 에 둔다(바닐라·Paper 는 모르는 키라 무시).
     */
    public final java.util.concurrent.ConcurrentHashMap<String, Difficulty> dimensionDifficulty = new java.util.concurrent.ConcurrentHashMap<>();
    public static final String DIMENSION_DIFFICULTY = "furnace:dimension_difficulty";
    /**
     * 주 월드의 네더·엔드가 주 오버월드와 갈라진 상태(플러그인이 그 월드만 바꾼 규칙·시간·날씨·스폰, Paper 는 world_nether·world_the_end 의
     * level.dat). 차원 → 갈라진 것만 든 compound({@link org.domi.furnace.server.world.DimensionState}). 갈라진 것이 없으면 키도 없다.
     */
    public final java.util.concurrent.ConcurrentHashMap<String, NbtCompound> dimensionState = new java.util.concurrent.ConcurrentHashMap<>();
    public static final String DIMENSION_STATE = "furnace:dimension_state";
    public boolean hardcore;
    /** 주 월드의 네더·엔드 hardcore(Paper: 그 차원 level.dat 의 hardcore). 없으면 주 월드 값. */
    public final java.util.concurrent.ConcurrentHashMap<String, Boolean> dimensionHardcore = new java.util.concurrent.ConcurrentHashMap<>();
    public boolean allowCommands;
    public boolean initialized;
    public long gameTime;
    public long dayTime;
    public final Map<String, String> gameRules = new LinkedHashMap<>();
    public List<String> enabledPacks;
    public List<String> disabledPacks;
    /** 월드에 켜진 기능 플래그(level.dat enabled_features). */
    public List<String> enabledFeatures = List.of("minecraft:vanilla");
    public final List<String> serverBrands = new java.util.ArrayList<>();
    public int clearWeatherTime, rainTime, thunderTime;
    public boolean raining, thundering;
    public boolean wasModded;
    /**
     * 1.21.9 앞 level.dat 의 보더(옮긴 이름 world_border, 바닐라 PrimaryLevelData.getLegacyWorldBorderSettings). 차원별
     * data/world_border.dat 로 옮기기 전까지만 있고, 옮긴 뒤에는 null 이라 다시 쓰지 않는다.
     */
    public WorldBorder.Settings legacyWorldBorder;
    /** 엔드 드래곤 전투(EndDragonFight.Data) — 엔드 월드가 저장 때 갈아 끼운다. null 이면 읽은 값(없으면 기본값). */
    public volatile NbtCompound dragonFight;
    /** 커스텀 보스바(level.dat CustomBossEvents) — 서버가 저장 때 갈아 끼운다. null 이면 읽은 값(없으면 빈 compound). */
    public volatile NbtCompound customBossEvents;

    /** 방랑 상인 타이머(level.dat WanderingTraderSpawnDelay/Chance/Id) — 오버월드 스포너들이 공유하고 저장 때 그대로 쓴다. */
    public final org.domi.furnace.server.world.WanderingTraderState wanderingTrader = new org.domi.furnace.server.world.WanderingTraderState();

    /** 예약된 함수(/schedule, level.dat ScheduledEvents) — 서버가 저장 때 갈아 끼운다. null 이면 읽은 값(없으면 빈 목록). */
    public volatile NbtList scheduledEvents;

    /** 월드 PDC(Paper CraftWorld#storeBukkitValues: level.dat Data.BukkitValues, 비면 키 없음). 처음 쓸 때 읽은 값에서 만든다. */
    private NbtCompound bukkitValues;

    /** 이 level.dat 의 살아 있는 BukkitValues compound — 고칠 때는 이 객체로 synchronized. */
    public synchronized NbtCompound bukkitValues() {
        if (bukkitValues == null) bukkitValues = raw.contains("BukkitValues") ? raw.getCompound("BukkitValues").copy() : new NbtCompound();
        return bukkitValues;
    }

    /** 읽은(또는 빈) 예약 이벤트 목록. */
    public NbtList scheduledEventsData() {
        NbtList l = scheduledEvents;
        if (l != null) return l;
        return raw.contains("ScheduledEvents") && raw.tags().get("ScheduledEvents") instanceof NbtList rl ? rl.copy() : new NbtList(NbtIo.TAG_END);
    }

    /** 읽은(또는 빈) 커스텀 보스바 compound. */
    public NbtCompound customBossEventsData() {
        NbtCompound d = customBossEvents;
        if (d != null) return d;
        return raw.contains("CustomBossEvents") ? raw.getCompound("CustomBossEvents").copy() : new NbtCompound();
    }

    /** 읽은(또는 기본) 드래곤 전투 상태. */
    public NbtCompound dragonFightData() {
        NbtCompound d = dragonFight;
        if (d != null) return d;
        return raw.contains("DragonFight") ? raw.getCompound("DragonFight").copy() : defaultDragonFight(seed);
    }

    private LevelData(NbtCompound raw) {
        this.raw = raw;
        wanderingTrader.read(raw);
        wanderingTrader.normalize();
    }

    /** 새 월드(바닐라 Main 의 LevelSettings + WorldOptions). */
    public static LevelData create(String levelName, long seed, boolean generateFeatures, boolean bonusChest, GameMode gameType,
                                   boolean hardcore, Difficulty difficulty, List<String> enabledPacks, List<String> disabledPacks) {
        LevelData d = new LevelData(new NbtCompound());
        d.levelName = levelName;
        d.seed = seed;
        d.generateFeatures = generateFeatures;
        d.bonusChest = bonusChest;
        d.gameType = gameType;
        d.hardcore = hardcore;
        d.difficulty = difficulty;
        d.allowCommands = false;
        d.gameRules.putAll(DEFAULT_GAME_RULES);
        d.enabledPacks = List.copyOf(enabledPacks);
        d.disabledPacks = List.copyOf(disabledPacks);
        d.spawnY = 64;
        return d;
    }

    /** level.dat 의 Data compound 에서 읽는다. */
    public static LevelData fromNbt(NbtCompound data) {
        LevelData d = new LevelData(data.copy());
        d.levelName = str(data, "LevelName", "");
        NbtCompound wgs = data.contains("WorldGenSettings") ? data.getCompound("WorldGenSettings") : new NbtCompound();
        d.seed = wgs.contains("seed") ? ((Number) wgs.tags().get("seed")).longValue() : 0L;
        d.generateFeatures = bool(wgs, "generate_features", true);
        d.bonusChest = bool(wgs, "bonus_chest", false);
        readSpawn(d, data);
        d.gameType = GameMode.byId(num(data, "GameType", 0).intValue());
        d.difficulty = data.contains("Difficulty") ? Difficulty.byId(num(data, "Difficulty", 2).intValue()) : Difficulty.NORMAL;
        d.difficultyLocked = bool(data, "DifficultyLocked", false);
        if (data.contains(DIMENSION_DIFFICULTY)) {
            for (var e : data.getCompound(DIMENSION_DIFFICULTY).tags().entrySet()) {
                if (e.getValue() instanceof Number n) d.dimensionDifficulty.put(e.getKey(), Difficulty.byId(n.intValue()));
            }
        }
        if (data.contains(DIMENSION_STATE)) {
            for (var e : data.getCompound(DIMENSION_STATE).tags().entrySet()) {
                if (e.getValue() instanceof NbtCompound c) d.dimensionState.put(e.getKey(), c.copy());
            }
        }
        d.hardcore = bool(data, "hardcore", false);
        if (data.contains("FurnaceDimensionHardcore")) {
            for (var e : data.getCompound("FurnaceDimensionHardcore").tags().entrySet()) {
                if (e.getValue() instanceof Number n) d.dimensionHardcore.put(e.getKey(), n.intValue() != 0);
            }
        }
        d.allowCommands = bool(data, "allowCommands", d.gameType == GameMode.CREATIVE);
        d.initialized = bool(data, "initialized", true);
        d.gameTime = num(data, "Time", 0L).longValue();
        d.dayTime = data.contains("DayTime") ? num(data, "DayTime", 0L).longValue() : d.gameTime;
        if (data.contains("GameRules")) {
            for (var e : data.getCompound("GameRules").tags().entrySet()) {
                if (e.getValue() instanceof String s && !"spawnChunkRadius".equals(e.getKey())) d.gameRules.put(e.getKey(), s);   // 1.21.9 에서 없어진 규칙은 바닐라처럼 버린다
            }
        }
        for (var e : DEFAULT_GAME_RULES.entrySet()) d.gameRules.putIfAbsent(e.getKey(), e.getValue());
        NbtCompound packs = data.contains("DataPacks") ? data.getCompound("DataPacks") : null;
        d.enabledPacks = packs != null && packs.contains("Enabled") ? strings(packs.getList("Enabled")) : List.of("vanilla");
        d.disabledPacks = packs != null && packs.contains("Disabled") ? strings(packs.getList("Disabled")) : List.of();
        if (data.contains("enabled_features")) d.enabledFeatures = strings(data.getList("enabled_features"));
        if (data.contains("ServerBrands")) d.serverBrands.addAll(strings(data.getList("ServerBrands")));
        d.clearWeatherTime = num(data, "clearWeatherTime", 0).intValue();
        d.rainTime = num(data, "rainTime", 0).intValue();
        d.thunderTime = num(data, "thunderTime", 0).intValue();
        d.raining = bool(data, "raining", false);
        d.thundering = bool(data, "thundering", false);
        d.wasModded = bool(data, "WasModded", false);
        d.legacyWorldBorder = data.contains("world_border") ? WorldBorder.Settings.read(data.getCompound("world_border")) : null;
        return d;
    }

    /** RespawnData.CODEC: {dimension, pos [x,y,z], yaw, pitch}. 읽지 못하면 바닐라 기본(오버월드 0,0,0). */
    private static void readSpawn(LevelData d, NbtCompound data) {
        if (!(data.tags().get("spawn") instanceof NbtCompound spawn) || !(spawn.tags().get("pos") instanceof int[] pos) || pos.length != 3) return;
        d.spawnDimension = str(spawn, "dimension", OVERWORLD);
        d.spawnX = pos[0];
        d.spawnY = pos[1];
        d.spawnZ = pos[2];
        d.spawnAngle = num(spawn, "yaw", 0f).floatValue();
        d.spawnPitch = num(spawn, "pitch", 0f).floatValue();
    }

    /** 이 level.dat 에 월드 스폰이 적혀 있었나(옛 키는 읽으면서 옮겨진다). */
    public boolean hadSpawn() { return raw.contains("spawn"); }

    /** 월드 스폰(차원 포함) — 주 월드 것. */
    public org.domi.furnace.server.world.SpawnPoint spawnPoint() {
        return new org.domi.furnace.server.world.SpawnPoint(spawnX, spawnY, spawnZ, spawnAngle, spawnPitch, spawnDimension);
    }

    /** 오버월드 생성기 compound(level.dat WorldGenSettings.dimensions."minecraft:overworld".generator, 없으면 null). */
    public NbtCompound overworldGenerator() {
        NbtCompound wgs = raw.contains("WorldGenSettings") ? raw.getCompound("WorldGenSettings") : null;
        if (wgs == null || !wgs.contains("dimensions")) return null;
        NbtCompound dims = wgs.getCompound("dimensions");
        if (!dims.contains("minecraft:overworld")) return null;
        NbtCompound ow = dims.getCompound("minecraft:overworld");
        return ow.contains("generator") ? ow.getCompound("generator") : null;
    }

    /** level.dat 에 적힌 차원 이름들(WorldGenSettings.dimensions). */
    public java.util.List<String> dimensionKeys() {
        NbtCompound wgs = raw.contains("WorldGenSettings") ? raw.getCompound("WorldGenSettings") : null;
        return wgs == null || !wgs.contains("dimensions") ? java.util.List.of() : java.util.List.copyOf(wgs.getCompound("dimensions").tags().keySet());
    }

    /** level.dat 에 적힌 그 차원의 정의({@code type}, {@code generator}). 있는 이름({@link #dimensionKeys})만. */
    public NbtCompound dimension(String key) { return raw.getCompound("WorldGenSettings").getCompound("dimensions").getCompound(key); }

    /** 데이터 팩이 더한 차원의 정의를 적는다(바닐라는 띄운 차원을 모두 level.dat 에 남긴다). */
    public void dimension(String key, NbtCompound definition) {
        NbtCompound wgs = raw.contains("WorldGenSettings") ? raw.getCompound("WorldGenSettings") : new NbtCompound();
        NbtCompound dims = wgs.contains("dimensions") ? wgs.getCompound("dimensions") : defaultDimensions();
        dims.putCompound(key, definition);
        wgs.putCompound("dimensions", dims);
        raw.putCompound("WorldGenSettings", wgs);
    }

    /** 새 평지 월드: 오버월드 생성기를 바닐라 flat 생성기(설정 compound)로 기록한다. 네더·엔드는 기본값. */
    public void useFlatOverworld(NbtCompound flatSettings) {
        NbtCompound wgs = raw.contains("WorldGenSettings") ? raw.getCompound("WorldGenSettings") : new NbtCompound();
        NbtCompound dims = defaultDimensions();
        NbtCompound gen = new NbtCompound();
        gen.putCompound("settings", flatSettings);
        gen.putString("type", "minecraft:flat");
        NbtCompound ow = new NbtCompound();
        ow.putCompound("generator", gen);
        ow.putString("type", "minecraft:overworld");
        dims.putCompound("minecraft:overworld", ow);
        wgs.putCompound("dimensions", dims);
        raw.putCompound("WorldGenSettings", wgs);
    }

    /**
     * 새 노이즈 월드: 오버월드 생성기의 noise_settings 를 바꿔 기록한다(바닐라 WorldPresets large_biomes·amplified —
     * 바이옴 원천은 multi_noise overworld 그대로). 네더·엔드는 기본값.
     */
    public void useNoiseOverworld(String noiseSettings) {
        NbtCompound wgs = raw.contains("WorldGenSettings") ? raw.getCompound("WorldGenSettings") : new NbtCompound();
        NbtCompound dims = defaultDimensions();
        dims.putCompound("minecraft:overworld", dimension("minecraft:overworld", noiseSettings, multiNoise("minecraft:overworld")));
        wgs.putCompound("dimensions", dims);
        raw.putCompound("WorldGenSettings", wgs);
    }

    /** 새 디버그 월드(바닐라 월드 프리셋 debug_all_block_states): 오버월드 생성기를 minecraft:debug 로 기록한다. 네더·엔드는 기본값. */
    public void useDebugOverworld() {
        NbtCompound wgs = raw.contains("WorldGenSettings") ? raw.getCompound("WorldGenSettings") : new NbtCompound();
        NbtCompound dims = defaultDimensions();
        NbtCompound gen = new NbtCompound();
        gen.putString("type", "minecraft:debug");
        NbtCompound ow = new NbtCompound();
        ow.putCompound("generator", gen);
        ow.putString("type", "minecraft:overworld");
        dims.putCompound("minecraft:overworld", ow);
        wgs.putCompound("dimensions", dims);
        raw.putCompound("WorldGenSettings", wgs);
    }

    /**
     * 새 단일 바이옴 월드(바닐라 월드 프리셋 single_biome_surface): 오버월드 노이즈 생성기에 FixedBiomeSource(biome) 를 단다.
     * 노이즈 설정은 overworld. 네더·엔드는 기본값.
     */
    public void useSingleBiomeOverworld(String biome) {
        NbtCompound wgs = raw.contains("WorldGenSettings") ? raw.getCompound("WorldGenSettings") : new NbtCompound();
        NbtCompound dims = defaultDimensions();
        NbtCompound source = new NbtCompound();
        source.putString("biome", biome);
        source.putString("type", "minecraft:fixed");
        dims.putCompound("minecraft:overworld", dimension("minecraft:overworld", "minecraft:overworld", source));
        wgs.putCompound("dimensions", dims);
        raw.putCompound("WorldGenSettings", wgs);
    }

    /** 오버월드 생성기가 minecraft:debug 인가(바닐라 PrimaryLevelData.isDebugWorld). 모든 차원이 같은 값을 클라이언트에 알린다. */
    public boolean isDebugWorld() {
        NbtCompound gen = overworldGenerator();
        return gen != null && "minecraft:debug".equals(gen.tags().get("type"));
    }

    /** 오버월드 생성기가 minecraft:flat 인가(바닐라 PrimaryLevelData.isFlatWorld). */
    public boolean isFlatWorld() {
        NbtCompound gen = overworldGenerator();
        return gen != null && "minecraft:flat".equals(gen.tags().get("type"));
    }

    /** 오버월드 노이즈 생성기의 바이옴 원천이 minecraft:fixed 면 그 바이옴 id(네임스페이스 포함), 아니면 null. */
    public String overworldFixedBiome() {
        NbtCompound gen = overworldGenerator();
        if (gen == null || !"minecraft:noise".equals(gen.tags().get("type"))) return null;
        if (!(gen.tags().get("biome_source") instanceof NbtCompound src)) return null;
        if (!"minecraft:fixed".equals(src.tags().get("type")) || !(src.tags().get("biome") instanceof String b)) return null;
        return b.indexOf(':') >= 0 ? b : "minecraft:" + b;
    }

    /**
     * 오버월드 노이즈 생성기가 바닐라 프리셋으로 못 만드는 꼴인가 — 노이즈 설정을 바로 적었거나, 바이옴 원천이 오버월드 multi_noise 프리셋도
     * fixed 도 아니다(데이터 팩의 월드 프리셋이나 사용자 설정으로 만든 월드).
     */
    public boolean overworldNeedsSpec() {
        NbtCompound gen = overworldGenerator();
        if (gen == null || !"minecraft:noise".equals(gen.tags().get("type"))) return false;
        if (gen.tags().get("settings") instanceof NbtCompound) return true;
        if (!(gen.tags().get("biome_source") instanceof NbtCompound src) || "minecraft:fixed".equals(src.tags().get("type"))) return false;
        return !("minecraft:multi_noise".equals(src.tags().get("type")) && "minecraft:overworld".equals(src.tags().get("preset")));
    }

    /**
     * 오버월드 노이즈 생성기의 noise_settings id(네임스페이스 없으면 minecraft:). 생성기가 없으면(새 월드 기본) minecraft:overworld,
     * 노이즈 생성기가 아니거나 settings 가 id 가 아닌 직접 정의(compound)면 null.
     */
    public String overworldNoiseSettings() {
        NbtCompound gen = overworldGenerator();
        if (gen == null) return "minecraft:overworld";
        if (!"minecraft:noise".equals(gen.tags().get("type"))) return null;
        if (!(gen.tags().get("settings") instanceof String id)) return null;
        return id.indexOf(':') >= 0 ? id : "minecraft:" + id;
    }

    /** Furnace 추가 월드 설명서 키(바닐라·Paper 는 모르는 키라 무시한다). */
    public static final String FURNACE_WORLD = "furnace:world";

    /**
     * 추가 월드 level.dat 의 GameRules·시간·날씨가 그 월드 것이라는 표시. 이 표시가 없는 Furnace 추가 월드 파일은 서버 전체 규칙·날씨를 쓰던 때의
     * 것이라 규칙·날씨 칸이 처음 값 그대로다(WorldManager 가 올릴 때 주 월드 값으로 채운다).
     */
    public static final String FURNACE_OWN_STATE = "furnace:own_state";

    public boolean ownState() { return raw.contains(FURNACE_OWN_STATE); }

    public void markOwnState() { raw.put(FURNACE_OWN_STATE, (byte) 2); }

    /** 보더까지 이 월드 것인가(표식 2). 표식 1 은 규칙·시간·날씨만 따로이고 보더는 주 월드를 따라가던 때의 파일이다. */
    public boolean ownBorder() { return raw.tags().get(FURNACE_OWN_STATE) instanceof Number n && n.intValue() >= 2; }

    /** 추가 월드 설명서(level.dat 의 furnace:world 사본, 없으면 null). */
    public NbtCompound furnaceWorld() {
        return raw.contains(FURNACE_WORLD) ? raw.getCompound(FURNACE_WORLD).copy() : null;
    }

    public void furnaceWorld(NbtCompound spec) { raw.putCompound(FURNACE_WORLD, spec.copy()); }

    /** 브랜드 기록(바닐라 setModdedInfo: 처음 보는 브랜드면 추가, 수정 여부는 누적). */
    public void setModdedInfo(String brand, boolean modded) {
        if (!serverBrands.contains(brand)) serverBrands.add(brand);
        wasModded |= modded;
    }

    /** level.dat 의 Data compound. 읽었던 원본 위에 서버가 아는 필드만 덮어써 모르는 필드는 보존된다. */
    public NbtCompound toNbt(long lastPlayed) {
        NbtCompound d = raw.copy();
        NbtCompound wgs = d.contains("WorldGenSettings") ? d.getCompound("WorldGenSettings") : new NbtCompound();
        wgs.put("bonus_chest", b(bonusChest));
        wgs.putLong("seed", seed);
        wgs.put("generate_features", b(generateFeatures));
        if (!wgs.contains("dimensions")) wgs.putCompound("dimensions", defaultDimensions());
        d.putCompound("WorldGenSettings", wgs);
        d.putInt("GameType", gameType.id());
        NbtCompound spawn = new NbtCompound();
        spawn.putString("dimension", spawnDimension);
        spawn.put("pos", new int[] {spawnX, spawnY, spawnZ});
        spawn.put("yaw", spawnAngle);
        spawn.put("pitch", spawnPitch);
        d.putCompound("spawn", spawn);
        d.putLong("Time", gameTime);
        d.putLong("DayTime", dayTime);
        d.putLong("LastPlayed", lastPlayed);
        d.putString("LevelName", levelName);
        d.putInt("version", ANVIL_VERSION);
        d.put("hardcore", b(hardcore));
        d.put("allowCommands", b(allowCommands));
        d.put("initialized", b(initialized));
        d.put("Difficulty", (byte) difficulty.id());
        d.put("DifficultyLocked", b(difficultyLocked));
        if (!dimensionDifficulty.isEmpty()) {
            NbtCompound dims = new NbtCompound();
            new java.util.TreeMap<>(dimensionDifficulty).forEach((k, v) -> dims.put(k, (byte) v.id()));
            d.putCompound(DIMENSION_DIFFICULTY, dims);
        }
        d.tags().remove(DIMENSION_STATE);
        if (!dimensionState.isEmpty()) {
            NbtCompound dims = new NbtCompound();
            new java.util.TreeMap<>(dimensionState).forEach((k, v) -> dims.putCompound(k, v.copy()));
            d.putCompound(DIMENSION_STATE, dims);
        }
        if (!dimensionHardcore.isEmpty()) {
            NbtCompound dims = new NbtCompound();
            new java.util.TreeMap<>(dimensionHardcore).forEach((k, v) -> dims.put(k, b(v)));
            d.putCompound("FurnaceDimensionHardcore", dims);
        }
        NbtCompound version = new NbtCompound();
        version.putString("Name", VERSION_NAME);
        version.putInt("Id", DATA_VERSION);
        version.put("Snapshot", b(false));
        version.putString("Series", "main");
        d.putCompound("Version", version);
        d.putInt("DataVersion", DATA_VERSION);
        NbtCompound rules = new NbtCompound();
        gameRules.forEach(rules::putString);
        d.putCompound("GameRules", rules);
        NbtCompound packs = new NbtCompound();
        packs.putList("Enabled", stringList(enabledPacks));
        packs.putList("Disabled", stringList(disabledPacks));
        d.putCompound("DataPacks", packs);
        d.putList("enabled_features", stringList(enabledFeatures));
        d.putList("ServerBrands", stringList(serverBrands));
        d.put("WasModded", b(wasModded));
        // 아직 런타임이 다루지 않는 상태는 처음 만들 때만 바닐라 기본값으로 채우고, 이후로는 읽은 값을 보존한다.
        d.putInt("clearWeatherTime", clearWeatherTime);
        d.put("raining", b(raining));
        d.putInt("rainTime", rainTime);
        d.put("thundering", b(thundering));
        d.putInt("thunderTime", thunderTime);
        d.tags().remove("world_border");
        if (legacyWorldBorder != null) {
            NbtCompound border = new NbtCompound();
            legacyWorldBorder.write(border);
            d.putCompound("world_border", border);
        }
        wanderingTrader.write(d);
        NbtCompound bars = customBossEvents;
        if (bars != null) d.putCompound("CustomBossEvents", bars);
        else putIfAbsent(d, "CustomBossEvents", new NbtCompound());
        NbtList events = scheduledEvents;
        if (events != null) d.putList("ScheduledEvents", events.copy());
        else putIfAbsent(d, "ScheduledEvents", new NbtList(NbtIo.TAG_END));
        NbtCompound pdc;
        NbtCompound live = bukkitValues;
        if (live != null) synchronized (live) { pdc = live.copy(); } else pdc = null;
        if (pdc != null) {
            if (pdc.tags().isEmpty()) d.tags().remove("BukkitValues");
            else d.putCompound("BukkitValues", pdc);
        }
        NbtCompound fight = dragonFight;
        if (fight != null) d.putCompound("DragonFight", fight);
        else if (!d.contains("DragonFight")) d.putCompound("DragonFight", defaultDragonFight(seed));
        return d;
    }

    /** EndDragonFight 새 상태: 관문 0..19 를 LegacyRandom(seed) 로 Util.shuffle. */
    static NbtCompound defaultDragonFight(long seed) {
        int[] gateways = new int[20];
        for (int i = 0; i < 20; i++) gateways[i] = i;
        LegacyRandom r = new LegacyRandom(seed);
        for (int i = gateways.length; i > 1; i--) {
            int j = r.nextInt(i);
            int t = gateways[i - 1];
            gateways[i - 1] = gateways[j];
            gateways[j] = t;
        }
        NbtCompound c = new NbtCompound();
        c.put("NeedsStateScanning", b(true));
        c.putIntArray("Gateways", gateways);
        c.put("DragonKilled", b(false));
        c.put("PreviouslyKilled", b(false));
        return c;
    }

    private static NbtCompound defaultDimensions() {
        NbtCompound dims = new NbtCompound();
        dims.putCompound("minecraft:overworld", dimension("minecraft:overworld", "minecraft:overworld", multiNoise("minecraft:overworld")));
        dims.putCompound("minecraft:the_nether", dimension("minecraft:the_nether", "minecraft:nether", multiNoise("minecraft:nether")));
        NbtCompound end = new NbtCompound();
        end.putString("type", "minecraft:the_end");
        dims.putCompound("minecraft:the_end", dimension("minecraft:the_end", "minecraft:end", end));
        return dims;
    }

    private static NbtCompound multiNoise(String preset) {
        NbtCompound c = new NbtCompound();
        c.putString("preset", preset);
        c.putString("type", "minecraft:multi_noise");
        return c;
    }

    private static NbtCompound dimension(String type, String settings, NbtCompound biomeSource) {
        NbtCompound gen = new NbtCompound();
        gen.putString("settings", settings);
        gen.putCompound("biome_source", biomeSource);
        gen.putString("type", "minecraft:noise");
        NbtCompound dim = new NbtCompound();
        dim.putCompound("generator", gen);
        dim.putString("type", type);
        return dim;
    }

    private static Map<String, String> defaultGameRules() {
        Map<String, String> m = new LinkedHashMap<>();
        String[] kv = {
                "globalSoundEvents", "true", "tntExplosionDropDecay", "false", "enderPearlsVanishOnDeath", "true",
                "doFireTick", "true", "maxCommandChainLength", "65536", "doVinesSpread", "true",
                "disablePlayerMovementCheck", "false", "disableElytraMovementCheck", "false", "lavaSourceConversion", "false", "commandBlockOutput", "true",
                "forgiveDeadPlayers", "true", "playersNetherPortalCreativeDelay", "0", "doMobSpawning", "true",
                "maxEntityCramming", "24", "universalAnger", "false", "playersSleepingPercentage", "100",
                "snowAccumulationHeight", "1", "blockExplosionDropDecay", "true", "doImmediateRespawn", "false",
                "naturalRegeneration", "true", "doMobLoot", "true", "fallDamage", "true", "doEntityDrops", "true",
                "randomTickSpeed", "3", "playersNetherPortalDefaultDelay", "80", "spawnRadius", "10",
                "freezeDamage", "true", "sendCommandFeedback", "true", "doWardenSpawning", "true", "fireDamage", "true",
                "reducedDebugInfo", "false", "waterSourceConversion", "true", "projectilesCanBreakBlocks", "true",
                "announceAdvancements", "true", "drowningDamage", "true",
                "disableRaids", "false", "doWeatherCycle", "true", "mobExplosionDropDecay", "true",
                "doDaylightCycle", "true", "showDeathMessages", "true", "doTileDrops", "true", "doInsomnia", "true",
                "keepInventory", "false", "doLimitedCrafting", "false", "mobGriefing", "true",
                "commandModificationBlockLimit", "32768", "doTraderSpawning", "true", "logAdminCommands", "true",
                "spectatorsGenerateChunks", "true", "doPatrolSpawning", "true", "maxCommandForkCount", "65536"};
        for (int i = 0; i < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
        return java.util.Collections.unmodifiableMap(m);
    }

    private static void putIfAbsent(NbtCompound c, String k, Object v) {
        if (!c.contains(k)) c.put(k, v);
    }

    private static byte b(boolean v) { return (byte) (v ? 1 : 0); }

    private static Number num(NbtCompound c, String k, Number def) {
        return c.tags().get(k) instanceof Number n ? n : def;
    }

    private static boolean bool(NbtCompound c, String k, boolean def) {
        return c.tags().get(k) instanceof Number n ? n.intValue() != 0 : def;
    }

    private static String str(NbtCompound c, String k, String def) {
        return c.tags().get(k) instanceof String s ? s : def;
    }

    private static List<String> strings(NbtList l) {
        List<String> out = new java.util.ArrayList<>();
        for (Object o : l.items()) if (o instanceof String s) out.add(s);
        return out;
    }

    private static NbtList stringList(List<String> values) {
        NbtList l = new NbtList(NbtIo.TAG_STRING);
        values.forEach(l::add);
        return l;
    }
}
