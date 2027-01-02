package org.domi.furnace.compat.nms;

/** 필드 리다이렉트 대상(level-chunk.spec 의 {@code =>} 줄): 레벨 shim 의 Paper 인스턴스 필드를 서버 월드의 값으로 보여 준다. */
public final class NmsLevelFields {

    private NmsLevelFields() {}

    /** Paper Level#levelData: 서버 월드에서는 {@code serverLevelData} 와 같은 객체다(ServerLevel 생성자가 둘에 같은 것을 넣는다). */
    public static net.minecraft.world.level.storage.WritableLevelData levelData(net.minecraft.world.level.Level self) {
        return ((net.minecraft.server.level.ServerLevel) self).serverLevelData;
    }

    /** Paper Level#pvpMode(CraftWorld#getPVP 가 읽는 칸): 서버 월드의 pvp 값. 아무 스레드. */
    public static net.kyori.adventure.util.TriState pvpMode(net.minecraft.world.level.Level self) {
        return net.kyori.adventure.util.TriState.byBoolean(self.getWorld().furnaceHandle().isPvp());
    }

    /** Paper Level#pvpMode 쓰기(CraftWorld#setPVP 와 같다): 서버 월드의 pvp 를 바꾼다. 정하지 않음이면 서버 기본값(저장되지 않는다). 아무 스레드. */
    public static void pvpMode(net.minecraft.world.level.Level self, net.kyori.adventure.util.TriState on) {
        self.getWorld().furnaceHandle().setPvp(on.toBooleanOrElseGet(
                () -> Boolean.parseBoolean(org.domi.furnace.compat.CompatInternals.get().serverProperties().getProperty("pvp", "true"))));
    }

    /** {@code Level.rainLevel}: 서버 날씨 시계의 비 세기(보간 전). */
    public static float rainLevel(net.minecraft.world.level.Level self) { return self.getWorld().furnaceHandle().rainStrength(); }

    /** {@code Level.thunderLevel}: 서버 날씨 시계의 천둥 세기(보간 전, 비 세기를 곱하지 않은 값). */
    public static float thunderLevel(net.minecraft.world.level.Level self) { return self.getWorld().furnaceHandle().thunderStrength(); }

    /** {@code ChunkMap.chunkGeneratorState}: 이 레벨의 구조물 배치 상태(처음 물을 때 만든다). */
    public static net.minecraft.world.level.chunk.ChunkGeneratorStructureState chunkGeneratorState(net.minecraft.server.level.ChunkMap self) { return self.furnaceStructureState(); }

    /** {@code ServerLevel.structureCheck}. */
    public static net.minecraft.world.level.levelgen.structure.StructureCheck structureCheck(net.minecraft.server.level.ServerLevel self) { return self.furnaceStructureCheck(); }

    /** {@code ServerLevel.wireHandler}: 대체 레드스톤 계산기(alternate-current). 서버 레드스톤은 이것을 쓰지 않고, 플러그인이 부르면 이 레벨에 쓴다. */
    public static alternate.current.wire.WireHandler wireHandler(net.minecraft.server.level.ServerLevel self) { return self.furnaceWireHandler(); }

    /** {@code DistanceManager.playersPerChunk}: 플레이어가 있는 청크 → 그 플레이어들(지금 자리로 만든 사본 — 서버가 플레이어를 옮길 때 스스로 센다). */
    public static it.unimi.dsi.fastutil.longs.Long2ObjectMap<it.unimi.dsi.fastutil.objects.ObjectSet<net.minecraft.server.level.ServerPlayer>> playersPerChunk(
            net.minecraft.server.level.DistanceManager self) {
        var out = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<it.unimi.dsi.fastutil.objects.ObjectSet<net.minecraft.server.level.ServerPlayer>>();
        for (var p : self.moonrise$getChunkMap().level.players()) {
            out.computeIfAbsent(p.chunkPosition().toLong(), k -> new it.unimi.dsi.fastutil.objects.ObjectOpenHashSet<>()).add(p);
        }
        return it.unimi.dsi.fastutil.longs.Long2ObjectMaps.unmodifiable(out);
    }

    /** 폭발 가림 값 한 틱치. */
    public record Densities(long tick, java.util.Map<Object, Object> values) {}

    /** {@code Level.explosionDensityCache}: Paper 는 틱마다 비운다 — 틱이 바뀌면 새 표를 준다. 여러 region 이 함께 써도 되는 표다. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static java.util.Map explosionDensityCache(net.minecraft.world.level.Level self) {
        long now = org.domi.furnace.api.Furnace.server().currentTick();
        Densities d = self.furnaceDensities;
        if (d == null || d.tick() != now) self.furnaceDensities = d = new Densities(now, new java.util.concurrent.ConcurrentHashMap<>());
        return d.values();
    }

    /** 바닐라 {@code LevelAccessor#dayTime} 의 기본 몸통 {@code level.getLevelData().getDayTime()}. 레벨 데이터 형식이 없는 얇은 틀에서는 UnsupportedNmsCall. */
    public static long dayTimeOfData(net.minecraft.world.level.LevelAccessor level) {
        Class<?> data;
        try {
            data = Class.forName("net.minecraft.world.level.storage.LevelData", false, NmsLevelFields.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new UnsupportedNmsCall("LevelAccessor#dayTime", "the level (" + level.getClass().getName() + ") has no level data in the shim");
        }
        Object d = NmsShellCalls.invoke(net.minecraft.world.level.LevelAccessor.class, "getLevelData", java.lang.invoke.MethodType.methodType(data), level);
        return (Long) NmsShellCalls.invoke(data, "getDayTime", java.lang.invoke.MethodType.methodType(long.class), d);
    }
}
