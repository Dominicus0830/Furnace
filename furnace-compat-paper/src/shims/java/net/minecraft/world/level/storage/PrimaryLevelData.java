package net.minecraft.world.level.storage;

import com.mojang.serialization.Lifecycle;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.WorldDataConfiguration;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.levelgen.WorldOptions;

/**
 * 바닐라 주 레벨 데이터(level.dat, Mojang 이름, T-203): {@code ServerLevel#serverLevelData}. 서버 월드의 것은 그 월드에서 그때그때 읽고
 * (시드·구조물·평지/디버그), 플러그인이 만든 것(Paper 의 따로 떨어진 레벨에 넘기는 것)은 받은 값 그대로다. 저장 형식(level.dat 의 Data 묶음)은
 * {@link #parse}·{@link #createTag} 가 바닐라와 같은 칸으로 읽고 쓴다(12-23).
 */
class PrimaryLevelData {

    /** 바닐라 특수 월드 종류. */
    public enum SpecialWorldProperty { NONE, FLAT, DEBUG }

    /** CraftBukkit 이 연 칸. */
    public LevelSettings settings;
    private final WorldOptions worldOptions;
    private final SpecialWorldProperty specialWorldProperty;
    private final org.bukkit.craftbukkit.CraftWorld live;
    private final Lifecycle lifecycle;
    /** Paper: 플러그인이 만든 레벨의 차원 줄기 목록(없으면 서버 것). */
    public net.minecraft.core.Registry<net.minecraft.world.level.dimension.LevelStem> customDimensions;
    /** Paper: 이 데이터를 쓰는 레벨과, 그 레벨이 정해지기 전에 읽은 월드 꼬리표(BukkitValues). */
    private net.minecraft.server.level.ServerLevel world;
    protected net.minecraft.nbt.Tag pdc;
    /** 읽은 레벨 데이터에만 있는 값(플러그인이 만든 것). */
    private CompoundTag scratchPlayer;
    /** 바닐라: 그 플레이어 태그의 옛 데이터 버전과 고침 도구 — 처음 읽을 때 한 번 올린다. */
    private com.mojang.datafixers.DataFixer fixerUpper;
    private int playerDataVersion;
    private boolean upgradedPlayerTag;
    private int scratchVersion = ANVIL_VERSION_ID;
    private boolean scratchModded;
    private Set<String> scratchBrands = new java.util.LinkedHashSet<>(), scratchRemovedFeatures = new java.util.HashSet<>();
    /** 플러그인이 만든 레벨 데이터의 시간·날씨·스폰 칸(서버 월드는 그 월드에서 읽는다). */
    private long scratchGameTime, scratchDayTime;
    private boolean scratchRaining, scratchThundering, scratchInitialized;
    private int scratchRainTime, scratchThunderTime, scratchClearTime, scratchTraderDelay, scratchTraderChance;
    private UUID scratchTraderId;
    private BlockPos scratchSpawn = BlockPos.ZERO;
    private float scratchSpawnAngle;
    private GameType scratchGameType;
    private Difficulty scratchDifficulty;
    private boolean scratchDifficultyLocked;
    private net.minecraft.world.level.border.WorldBorder.Settings scratchBorder;
    private net.minecraft.world.level.dimension.end.EndDragonFight.Data scratchDragonFight;
    private CompoundTag scratchBossEvents;
    /** 예약 함수: 서버 월드는 서버 큐의 보기({@link org.domi.furnace.compat.nms.NmsScheduledEvents}), 플러그인이 만든 것은 자기 큐. 처음 물을 때 만든다. */
    private net.minecraft.world.level.timers.TimerQueue<net.minecraft.server.MinecraftServer> scheduled;

    public PrimaryLevelData(LevelSettings settings, WorldOptions worldOptions, SpecialWorldProperty specialWorldProperty, Lifecycle worldGenSettingsLifecycle) {
        this.settings = settings;
        this.worldOptions = worldOptions;
        this.specialWorldProperty = specialWorldProperty;
        this.live = null;
        this.lifecycle = worldGenSettingsLifecycle;
        this.scratchGameType = settings.gameType();
        this.scratchDifficulty = settings.difficulty();
    }

    /** Paper 의 비공개 생성자({@link #parse} 가 읽은 값 전부). */
    private PrimaryLevelData(com.mojang.datafixers.DataFixer dataFixer, int dataVersion, CompoundTag playerData, boolean modded, int spawnX, int spawnY, int spawnZ, float spawnAngle, long time, long timeOfDay, int version, int clearWeatherTime,
                             int rainTime, boolean raining, int thunderTime, boolean thundering, boolean initialized, boolean difficultyLocked,
                             net.minecraft.world.level.border.WorldBorder.Settings worldBorder, int wanderingTraderSpawnDelay, int wanderingTraderSpawnChance, UUID wanderingTraderId,
                             Set<String> serverBrands, Set<String> removedFeatures, net.minecraft.world.level.timers.TimerQueue<net.minecraft.server.MinecraftServer> scheduledEvents,
                             CompoundTag customBossEvents, net.minecraft.world.level.dimension.end.EndDragonFight.Data dragonFight, LevelSettings levelInfo, WorldOptions generatorOptions,
                             SpecialWorldProperty specialProperty, Lifecycle lifecycle) {
        this(levelInfo, generatorOptions, specialProperty, lifecycle);
        this.fixerUpper = dataFixer;
        this.playerDataVersion = dataVersion;
        this.scratchPlayer = playerData;
        this.scratchModded = modded;
        this.scratchSpawn = new BlockPos(spawnX, spawnY, spawnZ);
        this.scratchSpawnAngle = spawnAngle;
        this.scratchGameTime = time;
        this.scratchDayTime = timeOfDay;
        this.scratchVersion = version;
        this.scratchClearTime = clearWeatherTime;
        this.scratchRainTime = rainTime;
        this.scratchRaining = raining;
        this.scratchThunderTime = thunderTime;
        this.scratchThundering = thundering;
        this.scratchInitialized = initialized;
        this.scratchDifficultyLocked = difficultyLocked;
        this.scratchBorder = worldBorder;
        this.scratchTraderDelay = wanderingTraderSpawnDelay;
        this.scratchTraderChance = wanderingTraderSpawnChance;
        this.scratchTraderId = wanderingTraderId;
        this.scratchBrands = serverBrands;
        this.scratchRemovedFeatures = removedFeatures;
        this.scheduled = scheduledEvents;
        this.scratchBossEvents = customBossEvents;
        this.scratchDragonFight = dragonFight;
    }

    /** 바닐라: level.dat 의 Data 묶음에서 읽는다. 플레이어 태그는 따로 받고, dataVersion 이 옛것이면 바닐라처럼 고쳐 둔다. */
    public static <T> PrimaryLevelData parse(com.mojang.serialization.Dynamic<T> dynamic, com.mojang.datafixers.DataFixer dataFixer, int dataVersion, CompoundTag playerData,
                                             LevelSettings info, LevelVersion levelVersion, SpecialWorldProperty specialProperty, WorldOptions generatorOptions, Lifecycle lifecycle) {
        var d = org.domi.furnace.compat.nms.NmsLevelCodecs.levelDat(dynamic);
        return new PrimaryLevelData(dataFixer, dataVersion, playerData, d.modded(), d.spawn().getX(), d.spawn().getY(), d.spawn().getZ(), d.spawnAngle(), d.gameTime(), d.dayTime(), levelVersion.levelDataVersion(), d.clearTime(), d.rainTime(), d.raining(),
                d.thunderTime(), d.thundering(), d.initialized(), d.difficultyLocked(), d.border(), d.traderDelay(), d.traderChance(), d.traderId(), d.brands(),
                d.removedFeatures(), d.events(), d.bossEvents(), d.dragonFight(), info, generatorOptions, specialProperty, lifecycle);
    }

    /** CraftBukkit: 이 데이터를 쓰는 레벨을 한 번 정하고, 읽어 둔 월드 꼬리표를 넘긴다. 서버 월드의 것은 이미 정해져 있다. */
    public void setWorld(net.minecraft.server.level.ServerLevel world) {
        if (live != null || this.world != null) return;
        this.world = world;
        world.getWorld().readBukkitValues(pdc);
        pdc = null;
    }

    /** 바닐라 createTag: level.dat 의 Data 묶음. 서버 월드의 것은 그때 읽은 값으로 짠다. */
    public CompoundTag createTag(net.minecraft.core.RegistryAccess registryManager, CompoundTag playerNbt) {
        CompoundTag tag = new CompoundTag();
        setTagData(registryManager, tag, playerNbt != null ? playerNbt : getLoadedPlayerTag());
        return tag;
    }

    private void setTagData(net.minecraft.core.RegistryAccess registryManager, CompoundTag levelNbt, CompoundTag playerNbt) {
        levelNbt.put("ServerBrands", stringCollectionToTag(getKnownServerBrands()));
        levelNbt.putBoolean("WasModded", wasModded());
        if (!getRemovedFeatureFlags().isEmpty()) levelNbt.put("removed_features", stringCollectionToTag(getRemovedFeatureFlags()));
        CompoundTag version = new CompoundTag();
        var now = net.minecraft.SharedConstants.getCurrentVersion();
        version.putString("Name", now.getName());
        version.putInt("Id", now.getDataVersion().getVersion());
        version.putBoolean("Snapshot", !now.isStable());
        version.putString("Series", now.getDataVersion().getSeries());
        levelNbt.put("Version", version);
        levelNbt.putInt("DataVersion", now.getDataVersion().getVersion());
        if (live == null) {
            org.domi.furnace.compat.nms.NmsLevelCodecs.putWorldGen(levelNbt, registryManager, worldOptions, customDimensions);
        } else {
            var saved = org.domi.furnace.compat.nms.NmsLevels.savedWorldGen(live.furnaceHandle());   // 월드 생성 설정은 월드를 만든 뒤 바뀌지 않는다
            if (saved != null) levelNbt.put("WorldGenSettings", saved);
        }
        levelNbt.putInt("GameType", getGameType().getId());
        BlockPos spawn = furnaceSpawn();
        levelNbt.putInt("SpawnX", spawn.getX());
        levelNbt.putInt("SpawnY", spawn.getY());
        levelNbt.putInt("SpawnZ", spawn.getZ());
        levelNbt.putFloat("SpawnAngle", getSpawnAngle());
        levelNbt.putLong("Time", getGameTime());
        levelNbt.putLong("DayTime", getDayTime());
        levelNbt.putLong("LastPlayed", System.currentTimeMillis());
        levelNbt.putString("LevelName", settings.levelName());
        levelNbt.putInt("version", ANVIL_VERSION_ID);
        levelNbt.putInt("clearWeatherTime", getClearWeatherTime());
        levelNbt.putInt("rainTime", getRainTime());
        levelNbt.putBoolean("raining", isRaining());
        levelNbt.putInt("thunderTime", getThunderTime());
        levelNbt.putBoolean("thundering", isThundering());
        levelNbt.putBoolean("hardcore", settings.hardcore());
        levelNbt.putBoolean("allowCommands", settings.allowCommands());
        levelNbt.putBoolean("initialized", isInitialized());
        getWorldBorder().write(levelNbt);
        levelNbt.putByte("Difficulty", (byte) getDifficulty().getId());
        levelNbt.putBoolean("DifficultyLocked", isDifficultyLocked());
        levelNbt.put("GameRules", settings.gameRules().createTag());
        levelNbt.put("DragonFight", org.domi.furnace.compat.nms.NmsLevelCodecs.dragonFightTag(endDragonFightData()));
        if (playerNbt != null) levelNbt.put("Player", playerNbt);
        org.domi.furnace.compat.nms.NmsLevelCodecs.putDataConfiguration(levelNbt, settings.getDataConfiguration());
        if (getCustomBossEvents() != null) levelNbt.put("CustomBossEvents", getCustomBossEvents());
        levelNbt.put("ScheduledEvents", getScheduledEvents().store());
        levelNbt.putInt("WanderingTraderSpawnDelay", getWanderingTraderSpawnDelay());
        levelNbt.putInt("WanderingTraderSpawnChance", getWanderingTraderSpawnChance());
        if (getWanderingTraderId() != null) levelNbt.putUUID("WanderingTraderId", getWanderingTraderId());
        levelNbt.putString("Bukkit.Version", org.bukkit.Bukkit.getName() + "/" + org.bukkit.Bukkit.getVersion() + "/" + org.bukkit.Bukkit.getBukkitVersion());
        if (live != null) live.storeBukkitValues(levelNbt);
        else if (world != null) world.getWorld().storeBukkitValues(levelNbt);
    }

    private static net.minecraft.nbt.ListTag stringCollectionToTag(Set<String> strings) {
        var out = new net.minecraft.nbt.ListTag();
        for (String s : strings) out.add(net.minecraft.nbt.StringTag.valueOf(s));
        return out;
    }

    private PrimaryLevelData(org.bukkit.craftbukkit.CraftWorld world) {
        this.settings = LevelSettings.of(world);
        this.worldOptions = null;
        this.specialWorldProperty = null;
        this.live = world;
        this.lifecycle = Lifecycle.stable();
    }

    /** 호환 모듈 전용: 서버 월드의 레벨 데이터. */
    public static PrimaryLevelData of(org.bukkit.craftbukkit.CraftWorld world) { return new PrimaryLevelData(world); }

    public WorldOptions worldGenOptions() {
        if (live == null) return worldOptions;
        return new WorldOptions(live.getSeed(), live.canGenerateStructures(), false);
    }

    private SpecialWorldProperty special() {
        if (live == null) return specialWorldProperty;
        return switch (org.domi.furnace.compat.CompatInternals.get().scratchWorlds().generatorKind(live.furnaceHandle())) {
            case "flat" -> SpecialWorldProperty.FLAT;
            case "debug" -> SpecialWorldProperty.DEBUG;
            default -> SpecialWorldProperty.NONE;
        };
    }

    public boolean isFlatWorld() { return special() == SpecialWorldProperty.FLAT; }

    public boolean isDebugWorld() { return special() == SpecialWorldProperty.DEBUG; }

    public String getLevelName() { return settings.levelName(); }

    /** CraftBukkit: 이름이 다르면 바꾼다(Paper 의 월드 이름은 이 값을 따른다). */
    public void checkName(String name) {
        if (!settings.levelName.equals(name)) settings.levelName = name;
    }

    public LevelSettings getLevelSettings() { return settings; }

    // ---- LevelData·ServerLevelData·WorldData: 서버 월드는 그 월드(Bukkit 월드)에서 그때그때 읽고, 플러그인이 만든 것은 받은 값·쓴 값 그대로다.

    @Override
    public int getXSpawn() { return furnaceSpawn().getX(); }

    @Override
    public int getYSpawn() { return furnaceSpawn().getY(); }

    @Override
    public int getZSpawn() { return furnaceSpawn().getZ(); }

    @Override
    public void setXSpawn(int x) { setSpawn(new BlockPos(x, getYSpawn(), getZSpawn()), getSpawnAngle()); }

    @Override
    public void setYSpawn(int y) { setSpawn(new BlockPos(getXSpawn(), y, getZSpawn()), getSpawnAngle()); }

    @Override
    public void setZSpawn(int z) { setSpawn(new BlockPos(getXSpawn(), getYSpawn(), z), getSpawnAngle()); }

    @Override
    public void setSpawnAngle(float angle) { setSpawn(furnaceSpawn(), angle); }

    private BlockPos furnaceSpawn() {
        if (live == null) return scratchSpawn;
        var l = live.getSpawnLocation();
        return new BlockPos(l.getBlockX(), l.getBlockY(), l.getBlockZ());
    }

    @Override
    public float getSpawnAngle() { return live == null ? scratchSpawnAngle : live.getSpawnLocation().getYaw(); }

    @Override
    public void setSpawn(BlockPos pos, float angle) {
        if (live == null) {
            scratchSpawn = pos;
            scratchSpawnAngle = angle;
        } else {
            live.setSpawnLocation(pos.getX(), pos.getY(), pos.getZ(), angle);
        }
    }

    @Override
    public long getGameTime() { return live == null ? scratchGameTime : live.getGameTime(); }

    @Override
    public void setGameTime(long time) {
        if (live != null) throw new UnsupportedNmsCall("PrimaryLevelData#setGameTime", "the game time of a server world is kept by the server clock");
        scratchGameTime = time;
    }

    @Override
    public long getDayTime() { return live == null ? scratchDayTime : live.getFullTime(); }

    @Override
    public void setDayTime(long time) {
        if (live == null) scratchDayTime = time;
        else live.setFullTime(time);
    }

    @Override
    public boolean isThundering() { return live == null ? scratchThundering : live.isThundering(); }

    @Override
    public void setThundering(boolean thundering) {
        if (live == null) scratchThundering = thundering;
        else live.setThundering(thundering);
    }

    /** Paper: 까닭을 실어 천둥을 바꾼다(ThunderChangeEvent 가 취소하면 그대로). */
    public void setThundering(boolean thundering, org.bukkit.event.weather.ThunderChangeEvent.Cause cause) {
        if (live == null) scratchThundering = thundering;
        else org.domi.furnace.compat.nms.NmsLevels.bridge().changeWeather(live.furnaceHandle(), null, thundering, weatherCause(cause.name()));
    }

    /** 서버 날씨 이벤트에 없는 까닭(UNKNOWN)은 플러그인이 부른 것이다. */
    private static String weatherCause(String cause) { return cause.equals("UNKNOWN") ? "PLUGIN" : cause; }

    @Override
    public boolean isRaining() { return live == null ? scratchRaining : live.hasStorm(); }

    @Override
    public void setRaining(boolean raining) {
        if (live == null) scratchRaining = raining;
        else live.setStorm(raining);
    }

    /** Paper: 까닭을 실어 비를 바꾼다(WeatherChangeEvent 가 취소하면 그대로). */
    public void setRaining(boolean raining, org.bukkit.event.weather.WeatherChangeEvent.Cause cause) {
        if (live == null) scratchRaining = raining;
        else org.domi.furnace.compat.nms.NmsLevels.bridge().changeWeather(live.furnaceHandle(), raining, null, weatherCause(cause.name()));
    }

    @Override
    public int getRainTime() { return live == null ? scratchRainTime : live.getWeatherDuration(); }

    @Override
    public void setRainTime(int time) {
        if (live == null) scratchRainTime = time;
        else live.setWeatherDuration(time);
    }

    @Override
    public int getThunderTime() { return live == null ? scratchThunderTime : live.getThunderDuration(); }

    @Override
    public void setThunderTime(int time) {
        if (live == null) scratchThunderTime = time;
        else live.setThunderDuration(time);
    }

    @Override
    public int getClearWeatherTime() { return live == null ? scratchClearTime : live.getClearWeatherDuration(); }

    @Override
    public void setClearWeatherTime(int time) {
        if (live == null) scratchClearTime = time;
        else live.setClearWeatherDuration(time);
    }

    // 떠돌이 상인 값은 상인이 오는 월드(주 오버월드)만 갖는다. 다른 월드는 바닐라 level.dat 의 처음 값(0·0·없음)이고 바꿀 수 없다.

    private org.domi.furnace.api.internal.LevelInternals.TraderValues trader() {
        var v = org.domi.furnace.compat.nms.NmsLevels.bridge().wanderingTrader(live.furnaceHandle());
        return v == null ? new org.domi.furnace.api.internal.LevelInternals.TraderValues(0, 0, null) : v;
    }

    private void trader(String what, int delay, int chance, UUID id) {
        if (!org.domi.furnace.compat.nms.NmsLevels.bridge().setWanderingTrader(live.furnaceHandle(),
                new org.domi.furnace.api.internal.LevelInternals.TraderValues(delay, chance, id))) {
            throw new UnsupportedNmsCall("PrimaryLevelData#" + what, "wandering traders only come to the main overworld");
        }
    }

    @Override
    public int getWanderingTraderSpawnDelay() { return live == null ? scratchTraderDelay : trader().spawnDelay(); }

    @Override
    public void setWanderingTraderSpawnDelay(int delay) {
        if (live == null) {
            scratchTraderDelay = delay;
            return;
        }
        var v = trader();
        trader("setWanderingTraderSpawnDelay", delay, v.spawnChance(), v.traderId());
    }

    @Override
    public int getWanderingTraderSpawnChance() { return live == null ? scratchTraderChance : trader().spawnChance(); }

    @Override
    public void setWanderingTraderSpawnChance(int chance) {
        if (live == null) {
            scratchTraderChance = chance;
            return;
        }
        var v = trader();
        trader("setWanderingTraderSpawnChance", v.spawnDelay(), chance, v.traderId());
    }

    @Override
    public UUID getWanderingTraderId() { return live == null ? scratchTraderId : trader().traderId(); }

    @Override
    public void setWanderingTraderId(UUID id) {
        if (live == null) {
            scratchTraderId = id;
            return;
        }
        var v = trader();
        trader("setWanderingTraderId", v.spawnDelay(), v.spawnChance(), id);
    }

    @Override
    public boolean isInitialized() { return live != null || scratchInitialized; }

    @Override
    public void setInitialized(boolean initialized) {
        if (live == null) scratchInitialized = initialized;
    }

    private boolean mainWorld() { return live == org.bukkit.craftbukkit.CraftServer.INSTANCE.furnaceMainWorld(); }

    /** 바닐라 getScheduledEvents: /schedule 로 건 함수. */
    @Override
    public synchronized net.minecraft.world.level.timers.TimerQueue<net.minecraft.server.MinecraftServer> getScheduledEvents() {
        if (scheduled == null) {
            scheduled = live == null ? new net.minecraft.world.level.timers.TimerQueue<>(net.minecraft.world.level.timers.TimerCallbacks.SERVER_CALLBACKS)
                    : new org.domi.furnace.compat.nms.NmsScheduledEvents(mainWorld());
        }
        return scheduled;
    }

    // 월드 경계·드래곤 전투·보스바의 저장 값: 바닐라는 월드를 저장할 때마다 살아 있는 값으로 덮어쓰고 월드를 켤 때만 읽는다. 서버 월드의 쓰기는 그 덮어쓰기가 바로
    // 일어난 것과 같아 남지 않는다(살아 있는 값은 ServerLevel 의 경계·전투로 바꾼다).

    /** 바닐라 getWorldBorder: 저장하는 월드 경계 값. */
    @Override
    public net.minecraft.world.level.border.WorldBorder.Settings getWorldBorder() {
        if (live != null) return live.getHandle().getWorldBorder().createSettings();
        if (scratchBorder == null) scratchBorder = net.minecraft.world.level.border.WorldBorder.DEFAULT_SETTINGS;   // 처음 물을 때(생성자에서 경계 클래스를 켜지 않는다)
        return scratchBorder;
    }

    @Override
    public void setWorldBorder(net.minecraft.world.level.border.WorldBorder.Settings settings) { if (live == null) scratchBorder = settings; }

    /** 바닐라 endDragonFightData: 마지막으로 저장한 드래곤 전투(전투가 없는 월드는 처음 값). */
    @Override
    public net.minecraft.world.level.dimension.end.EndDragonFight.Data endDragonFightData() {
        if (live == null) return scratchDragonFight == null ? net.minecraft.world.level.dimension.end.EndDragonFight.Data.DEFAULT : scratchDragonFight;
        var saved = org.domi.furnace.compat.nms.NmsLevels.bridge().savedDragonFight(live.furnaceHandle());
        return saved == null ? net.minecraft.world.level.dimension.end.EndDragonFight.Data.DEFAULT : org.domi.furnace.compat.nms.NmsLevelCodecs.dragonFight(saved);
    }

    @Override
    public void setEndDragonFightData(net.minecraft.world.level.dimension.end.EndDragonFight.Data data) { if (live == null) scratchDragonFight = data; }

    @Override
    public boolean isHardcore() { return settings.hardcore(); }

    @Override
    public GameRules getGameRules() { return settings.gameRules(); }

    @Override
    public Difficulty getDifficulty() { return live == null ? scratchDifficulty : settings.difficulty(); }

    @Override
    public void setDifficulty(Difficulty difficulty) {
        if (live == null) scratchDifficulty = difficulty;
        else live.setDifficulty(org.bukkit.Difficulty.getByValue(difficulty.getId()));
    }

    @Override
    public boolean isDifficultyLocked() { return live == null ? scratchDifficultyLocked : live.furnaceHandle().difficultyLocked(); }

    @Override
    public void setDifficultyLocked(boolean locked) {
        if (live == null) {
            scratchDifficultyLocked = locked;
        } else if (!org.domi.furnace.compat.nms.NmsLevels.bridge().setDifficultyLocked(live.furnaceHandle(), locked)) {
            throw new UnsupportedNmsCall("PrimaryLevelData#setDifficultyLocked", "this world does not store a difficulty lock of its own");
        }
    }

    @Override
    public GameType getGameType() { return live == null ? scratchGameType : settings.gameType(); }

    @Override
    public void setGameType(GameType type) {
        if (live == null) {
            scratchGameType = type;
        } else if (mainWorld()) {   // 바닐라: 서버의 기본 게임 모드는 주 월드의 값이다
            org.domi.furnace.compat.CompatInternals.get().setDefaultGameMode(type.getName());
        } else if (type != getGameType()) {
            throw new UnsupportedNmsCall("PrimaryLevelData#setGameType", "the default game mode belongs to the main world");
        }
    }

    @Override
    public boolean getAllowCommands() { return settings.allowCommands(); }

    @Override
    public ServerLevelData overworldData() { return this; }

    @Override
    public WorldDataConfiguration getDataConfiguration() { return settings.getDataConfiguration(); }

    @Override
    public void setDataConfiguration(WorldDataConfiguration configuration) {
        if (live == null) {
            settings = new LevelSettings(settings.levelName(), settings.gameType(), settings.hardcore(), settings.difficulty(), settings.allowCommands(), settings.gameRules(), configuration);
            return;
        }
        throw new UnsupportedNmsCall("PrimaryLevelData#setDataConfiguration", "the enabled feature set is fixed by the server");
    }

    /** Furnace 서버는 바닐라 데이터 팩만 쓰는 서버로 알린다(수정된 서버 표시를 저장하지 않는다). */
    @Override
    public boolean wasModded() { return live == null && scratchModded; }

    @Override
    public Set<String> getKnownServerBrands() { return live == null ? Set.copyOf(scratchBrands) : Set.of(); }

    @Override
    public Set<String> getRemovedFeatureFlags() { return live == null ? Set.copyOf(scratchRemovedFeatures) : Set.of(); }

    @Override
    public void setModdedInfo(String brand, boolean modded) {
        if (live == null) {
            scratchBrands.add(brand);
            scratchModded |= modded;
            return;
        }
        throw new UnsupportedNmsCall("PrimaryLevelData#setModdedInfo", "Furnace does not save a modded-server marker");
    }

    @Override
    public CompoundTag getLoadedPlayerTag() {
        updatePlayerTag();
        return scratchPlayer;
    }

    private void updatePlayerTag() {
        if (upgradedPlayerTag || scratchPlayer == null) return;
        if (playerDataVersion < net.minecraft.SharedConstants.getCurrentVersion().getDataVersion().getVersion()) {
            if (fixerUpper == null) throw new NullPointerException("Fixer Upper not set inside LevelData, and the player tag is not upgraded.");
            scratchPlayer = org.domi.furnace.compat.nms.NmsLevelCodecs.playerTag(fixerUpper, playerDataVersion, scratchPlayer);
        }
        upgradedPlayerTag = true;
    }

    @Override
    public CompoundTag getCustomBossEvents() { return scratchBossEvents; }

    @Override
    public void setCustomBossEvents(CompoundTag tag) {
        if (live == null) scratchBossEvents = tag;
    }

    @Override
    public int getVersion() { return scratchVersion; }

    @Override
    public Lifecycle worldGenSettingsLifecycle() { return lifecycle; }
}
