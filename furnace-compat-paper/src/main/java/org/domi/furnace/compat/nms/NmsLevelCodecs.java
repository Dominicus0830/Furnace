package org.domi.furnace.compat.nms;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.domi.furnace.api.nbt.NbtCompound;

/** 레벨 데이터·게임 이벤트의 Paper 코덱 변환(2026-12-23). DataFixerUpper 타입을 직접 쓰므로 부르는 클래스에서 떼어 놓았다(부를 때만 올라간다). */
public final class NmsLevelCodecs {
    private NmsLevelCodecs() {}

    private static final java.util.Map<String, net.minecraft.core.Holder<net.minecraft.world.level.gameevent.GameEvent>> EVENTS = new java.util.concurrent.ConcurrentHashMap<>();

    /** 이벤트 이름 → 등록표 묶음(Paper 의 GameEvent 코덱이 서버 등록표에서 찾는다). */
    public static net.minecraft.core.Holder<net.minecraft.world.level.gameevent.GameEvent> gameEvent(String name) {
        return EVENTS.computeIfAbsent(name, n -> {
            var ops = net.minecraft.resources.RegistryOps.create(NbtOps.INSTANCE, net.minecraft.server.MinecraftServer.getServer().registryAccess());
            return net.minecraft.world.level.gameevent.GameEvent.CODEC.parse(ops, net.minecraft.nbt.StringTag.valueOf(n))
                    .getOrThrow(m -> new IllegalStateException("unknown game event " + n + ": " + m));
        });
    }

    /** 서버가 저장한 드래곤 전투(바닐라 EndDragonFight.Data 의 저장 꼴). */
    public static EndDragonFight.Data dragonFight(NbtCompound saved) {
        return EndDragonFight.Data.CODEC.parse(NbtOps.INSTANCE, (Tag) CompoundTag.fromFurnace(saved))
                .getOrThrow(m -> new IllegalStateException("the saved dragon fight does not parse: " + m + " in " + saved));
    }

    // ------------------------------------------------------------------ level.dat 의 Data 묶음(PrimaryLevelData.parse·createTag)

    /** level.dat 의 Data 에서 읽은 값(레벨 설정·월드 생성 값은 부르는 쪽이 따로 준다). */
    public record LevelDat(CompoundTag player, boolean modded, net.minecraft.core.BlockPos spawn, float spawnAngle, long gameTime, long dayTime, int version, int clearTime,
                           int rainTime, boolean raining, int thunderTime, boolean thundering, boolean initialized, boolean difficultyLocked,
                           net.minecraft.world.level.border.WorldBorder.Settings border, int traderDelay, int traderChance, java.util.UUID traderId,
                           java.util.Set<String> brands, java.util.Set<String> removedFeatures,
                           net.minecraft.world.level.timers.TimerQueue<net.minecraft.server.MinecraftServer> events, CompoundTag bossEvents, EndDragonFight.Data dragonFight) {}

    /** 바닐라 {@code PrimaryLevelData.parse}: 없는 칸은 바닐라와 같은 기본값. */
    public static LevelDat levelDat(com.mojang.serialization.Dynamic<?> d) {
        long time = d.get("Time").asLong(0L);
        return new LevelDat(
                d.get("Player").result().map(e -> e.convert(NbtOps.INSTANCE).getValue() instanceof CompoundTag t ? t.copy() : null).orElse(null),
                d.get("WasModded").asBoolean(false),
                new net.minecraft.core.BlockPos(d.get("SpawnX").asInt(0), d.get("SpawnY").asInt(0), d.get("SpawnZ").asInt(0)),
                d.get("SpawnAngle").asFloat(0.0F),
                time,
                d.get("DayTime").asLong(time),
                net.minecraft.world.level.storage.LevelVersion.parse(d).levelDataVersion(),
                d.get("clearWeatherTime").asInt(0),
                d.get("rainTime").asInt(0),
                d.get("raining").asBoolean(false),
                d.get("thunderTime").asInt(0),
                d.get("thundering").asBoolean(false),
                d.get("initialized").asBoolean(true),
                d.get("DifficultyLocked").asBoolean(false),
                net.minecraft.world.level.border.WorldBorder.Settings.read(d, net.minecraft.world.level.border.WorldBorder.DEFAULT_SETTINGS),
                d.get("WanderingTraderSpawnDelay").asInt(0),
                d.get("WanderingTraderSpawnChance").asInt(0),
                d.get("WanderingTraderId").read(net.minecraft.core.UUIDUtil.CODEC).result().orElse(null),
                strings(d, "ServerBrands").collect(java.util.stream.Collectors.toCollection(java.util.LinkedHashSet::new)),
                strings(d, "removed_features").collect(java.util.stream.Collectors.toSet()),
                new net.minecraft.world.level.timers.TimerQueue<>(net.minecraft.world.level.timers.TimerCallbacks.SERVER_CALLBACKS, d.get("ScheduledEvents").asStream()),
                (CompoundTag) d.get("CustomBossEvents").orElseEmptyMap().getValue(),
                d.get("DragonFight").read(EndDragonFight.Data.CODEC).resultOrPartial(LOG::error).orElse(EndDragonFight.Data.DEFAULT));
    }

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(net.minecraft.world.level.storage.PrimaryLevelData.class);

    private static java.util.stream.Stream<String> strings(com.mojang.serialization.Dynamic<?> d, String key) {
        return d.get(key).asStream().flatMap(e -> e.asString().result().stream());
    }

    /** 월드 생성 설정 칸({@code WorldGenSettings}): 차원 줄기 목록은 레벨이 가진 것, 없으면 레지스트리 묶음의 것. */
    public static void putWorldGen(CompoundTag tag, net.minecraft.core.RegistryAccess access, net.minecraft.world.level.levelgen.WorldOptions options,
                                   net.minecraft.core.Registry<net.minecraft.world.level.dimension.LevelStem> stems) {
        var ops = net.minecraft.resources.RegistryOps.create(NbtOps.INSTANCE, access);
        @SuppressWarnings("unchecked")
        var from = stems != null ? stems : (net.minecraft.core.Registry<net.minecraft.world.level.dimension.LevelStem>) (net.minecraft.core.Registry<?>)
                access.registryOrThrow(net.minecraft.core.registries.Registries.LEVEL_STEM);
        var byKey = new java.util.HashMap<net.minecraft.resources.ResourceKey<net.minecraft.world.level.dimension.LevelStem>, net.minecraft.world.level.dimension.LevelStem>();
        for (var e : from.entrySet()) byKey.put(e.getKey(), e.getValue());
        var dims = new net.minecraft.world.level.levelgen.WorldDimensions(byKey);
        net.minecraft.world.level.levelgen.WorldGenSettings.encode(ops, options, dims).resultOrPartial(m -> LOG.error("WorldGenSettings: {}", m))
                .ifPresent(t -> tag.put("WorldGenSettings", t));
    }

    public static Tag dragonFightTag(EndDragonFight.Data data) { return EndDragonFight.Data.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow(); }

    /** 데이터 팩·기능 칸({@code DataPacks}·{@code enabled_features}). */
    public static void putDataConfiguration(CompoundTag tag, net.minecraft.world.level.WorldDataConfiguration configuration) {
        net.minecraft.world.level.WorldDataConfiguration.CODEC.encodeStart(NbtOps.INSTANCE, configuration)
                .ifSuccess(t -> tag.merge((CompoundTag) t)).ifError(e -> LOG.warn("Failed to encode configuration {}", e.message()));
    }

    /** level.dat 의 Data 를 지금 판으로 올린다(플레이어와 월드 생성 설정은 따로) — LevelStorageSource#readLevelDataTagFixed. */
    public static com.mojang.serialization.Dynamic<?> fixLevelData(CompoundTag data, com.mojang.datafixers.DataFixer dataFixer) {
        int version = data.contains("DataVersion", 99) ? data.getInt("DataVersion") : -1;
        var out = net.minecraft.util.datafix.DataFixTypes.LEVEL.updateToCurrentVersion(dataFixer,
                new com.mojang.serialization.Dynamic<>(NbtOps.INSTANCE, (Tag) data), version);
        out = out.update("Player", d -> net.minecraft.util.datafix.DataFixTypes.PLAYER.updateToCurrentVersion(dataFixer, d, version));
        return out.update("WorldGenSettings", d -> net.minecraft.util.datafix.DataFixTypes.WORLD_GEN_SETTINGS.updateToCurrentVersion(dataFixer, d, version));
    }
}
