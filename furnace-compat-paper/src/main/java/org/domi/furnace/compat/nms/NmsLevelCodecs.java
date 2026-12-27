package org.domi.furnace.compat.nms;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.domi.furnace.api.nbt.NbtCompound;

/** 레벨 데이터·게임 이벤트의 Paper 코덱 변환(2026-12-23). DataFixerUpper 타입을 직접 쓰므로 부르는 클래스에서 떼어 놓았다(부를 때만 올라간다). */
public final class NmsLevelCodecs {
    private NmsLevelCodecs() {}

    /** 서버가 저장한 드래곤 전투(바닐라 EndDragonFight.Data 의 저장 꼴). */
    public static EndDragonFight.Data dragonFight(NbtCompound saved) {
        return NmsDfuResults.orThrow(EndDragonFight.Data.CODEC.parse(NbtOps.INSTANCE, (Tag) CompoundTag.fromFurnace(saved)),
                m -> new IllegalStateException("the saved dragon fight does not parse: " + m + " in " + saved));
    }

    /** 이름 붙은 난수 순서 하나의 저장 꼴. */
    public static Tag randomSequence(net.minecraft.world.RandomSequence sequence) {
        return net.minecraft.world.RandomSequence.CODEC.encodeStart(NbtOps.INSTANCE, sequence).result().orElseThrow();
    }

    // ------------------------------------------------------------------ level.dat 의 Data 묶음(PrimaryLevelData.parse·createTag)

    /** level.dat 의 Data 에서 읽은 값(레벨 설정·월드 생성 값은 부르는 쪽이 따로 준다). */
    public record LevelDat(boolean modded, net.minecraft.core.BlockPos spawn, float spawnAngle, long gameTime, long dayTime, int clearTime,
                           int rainTime, boolean raining, int thunderTime, boolean thundering, boolean initialized, boolean difficultyLocked,
                           net.minecraft.world.level.border.WorldBorder.Settings border, int traderDelay, int traderChance, java.util.UUID traderId,
                           java.util.Set<String> brands, java.util.Set<String> removedFeatures,
                           net.minecraft.world.level.timers.TimerQueue<net.minecraft.server.MinecraftServer> events, CompoundTag bossEvents, EndDragonFight.Data dragonFight) {}

    /** 바닐라 {@code PrimaryLevelData.parse}: 없는 칸은 바닐라와 같은 기본값. */
    public static LevelDat levelDat(com.mojang.serialization.Dynamic<?> d) {
        long time = d.get("Time").asLong(0L);
        return new LevelDat(
                d.get("WasModded").asBoolean(false),
                new net.minecraft.core.BlockPos(d.get("SpawnX").asInt(0), d.get("SpawnY").asInt(0), d.get("SpawnZ").asInt(0)),
                d.get("SpawnAngle").asFloat(0.0F),
                time,
                d.get("DayTime").asLong(time),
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

    /** level.dat 에 든 혼자 하기 플레이어 태그: 옛 판이면 지금 판으로 고친다(바닐라 updatePlayerTag). */
    public static CompoundTag playerTag(com.mojang.datafixers.DataFixer fixer, int version, CompoundTag tag) {
        if (tag == null || version >= net.minecraft.SharedConstants.getCurrentVersion().getDataVersion().getVersion()) return tag;
        return (CompoundTag) net.minecraft.util.datafix.DataFixTypes.PLAYER.updateToCurrentVersion(fixer, new com.mojang.serialization.Dynamic<Tag>(NbtOps.INSTANCE, tag), version).getValue();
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
        var dims = new net.minecraft.world.level.levelgen.WorldDimensions(from);
        net.minecraft.world.level.levelgen.WorldGenSettings.encode(ops, options, dims).resultOrPartial(m -> LOG.error("WorldGenSettings: {}", m))
                .ifPresent(t -> tag.put("WorldGenSettings", t));
    }

    public static Tag dragonFightTag(EndDragonFight.Data data) { return NmsDfuResults.orThrow(EndDragonFight.Data.CODEC.encodeStart(NbtOps.INSTANCE, data), IllegalStateException::new); }

    /** 데이터 팩·기능 칸({@code DataPacks}·{@code enabled_features}). */
    public static void putDataConfiguration(CompoundTag tag, net.minecraft.world.level.WorldDataConfiguration configuration) {
        var encoded = net.minecraft.world.level.WorldDataConfiguration.CODEC.encodeStart(NbtOps.INSTANCE, configuration);
        encoded.result().ifPresent(t -> tag.merge((CompoundTag) t));
        encoded.error().ifPresent(e -> LOG.warn("Failed to encode configuration {}", e.message()));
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
