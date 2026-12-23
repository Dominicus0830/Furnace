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
 * (시드·구조물·평지/디버그), 플러그인이 만든 것(Paper 의 따로 떨어진 레벨에 넘기는 것)은 받은 값 그대로다. 저장 형식(NBT)은 없다.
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
        return switch (org.domi.furnace.api.Furnace.server().internals().scratchWorlds().generatorKind(live.furnaceHandle())) {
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
    public BlockPos getSpawnPos() {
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

    private boolean mainWorld() { return live.equals(org.bukkit.Bukkit.getWorlds().get(0)); }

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
        return live == null ? scratchBorder : live.getHandle().getWorldBorder().createSettings();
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
            org.domi.furnace.api.internal.Internals.get().setDefaultGameMode(type.getName());
        } else if (type != getGameType()) {
            throw new UnsupportedNmsCall("PrimaryLevelData#setGameType", "the default game mode belongs to the main world");
        }
    }

    @Override
    public boolean isAllowCommands() { return settings.allowCommands(); }

    @Override
    public ServerLevelData overworldData() { return this; }

    @Override
    public WorldDataConfiguration getDataConfiguration() { return settings.getDataConfiguration(); }

    @Override
    public void setDataConfiguration(WorldDataConfiguration configuration) {
        throw new UnsupportedNmsCall("PrimaryLevelData#setDataConfiguration", "the enabled feature set is fixed by the server");
    }

    /** Furnace 서버는 바닐라 데이터 팩만 쓰는 서버로 알린다(수정된 서버 표시를 저장하지 않는다). */
    @Override
    public boolean wasModded() { return false; }

    @Override
    public Set<String> getKnownServerBrands() { return Set.of(); }

    @Override
    public Set<String> getRemovedFeatureFlags() { return Set.of(); }

    @Override
    public void setModdedInfo(String brand, boolean modded) {
        throw new UnsupportedNmsCall("PrimaryLevelData#setModdedInfo", "Furnace does not save a modded-server marker");
    }

    @Override
    public CompoundTag getLoadedPlayerTag() { return null; }

    @Override
    public CompoundTag getCustomBossEvents() { return scratchBossEvents; }

    @Override
    public void setCustomBossEvents(CompoundTag tag) {
        if (live == null) scratchBossEvents = tag;
    }

    @Override
    public int getVersion() { return ANVIL_VERSION_ID; }

    @Override
    public Lifecycle worldGenSettingsLifecycle() { return lifecycle; }
}
