// 주 월드의 네더·엔드가 주 오버월드와 갈라진 상태. 바닐라는 세 차원이 level.dat 하나(DerivedLevelData)를 함께 쓰고 Paper 는 차원마다
// level.dat 을 따로 둔다. Furnace 는 바닐라처럼 함께 쓰다가 플러그인이 한 월드만 바꾼 것(규칙 하나·시계·스폰)만 가르고, 갈라진 것만
// 주 level.dat 의 furnace:dimension_state 에 둔다. 칸 이름은 level.dat 과 같다(스폰은 1.21.9 앞 이름 SpawnX… 를 Furnace 칸으로 그대로 쓴다). 추가 월드는 자기 level.dat 이 있어 쓰지 않는다.
package org.domi.furnace.server.world;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.world.storage.LevelData;

public final class DimensionState {

    private DimensionState() {}

    /** 저장된 상태를 월드에 건다: 규칙은 main 을 따르게 하고, 저장된 시계·스폰이 있으면 따로 단다. saved 가 null 이면 모두 함께 쓴다. */
    public static void apply(World w, GameRules main, NbtCompound saved) {
        Map<String, String> rules = new LinkedHashMap<>();
        if (saved != null) {
            for (var e : saved.getCompound("GameRules").tags().entrySet()) if (e.getValue() instanceof String v) rules.put(e.getKey(), v);
            if (saved.contains("Time")) {
                WorldClock c = new WorldClock(w.dimension());
                c.restore(saved.getLong("Time"), saved.getLong("DayTime"), saved.getInt("clearWeatherTime"), saved.getInt("rainTime"),
                        saved.getInt("thunderTime"), saved.getBoolean("raining"), saved.getBoolean("thundering"));
                w.ownClock(c);
            }
            if (saved.contains("SpawnX")) {
                w.ownSpawn(new SpawnPoint(saved.getInt("SpawnX"), saved.getInt("SpawnY"), saved.getInt("SpawnZ"), saved.getFloat("SpawnAngle"),
                        saved.getFloat("SpawnPitch"), null));
            }
        }
        w.gameRules(main.derive(rules));
    }

    /** 저장할 상태. 갈라진 것이 없으면 null. */
    public static NbtCompound of(World w) {
        NbtCompound out = new NbtCompound();
        GameRules rules = w.gameRules();
        if (rules != null) putRules(out, rules.separated());
        if (w.hasOwnClock()) {
            WorldClock c = w.clock();
            synchronized (c) {
                putClock(out, c.gameTime(), c.dayTime(), c.clearWeatherTime(), c.rainTime(), c.thunderTime(), c.rainingFlag(), c.thunderingFlag());
            }
        }
        if (w.hasOwnSpawn()) {
            SpawnPoint sp = w.defaultSpawn();
            putSpawn(out, sp.x(), sp.y(), sp.z(), sp.yaw(), sp.pitch());
        }
        return out.tags().isEmpty() ? null : out;
    }

    /** Paper 의 world_nether·world_the_end level.dat(Data compound)에서 주 월드와 다른 것만. 모두 같으면 null. */
    public static NbtCompound ofLevelDat(NbtCompound data, LevelData main) {
        NbtCompound out = new NbtCompound();
        Map<String, String> rules = new TreeMap<>();
        for (var e : data.getCompound("GameRules").tags().entrySet()) {
            String mine = main.gameRules.get(e.getKey());
            if (e.getValue() instanceof String v && mine != null && !mine.equals(v)) rules.put(e.getKey(), v);
        }
        putRules(out, rules);
        LevelData d = LevelData.fromNbt(data);
        if (d.gameTime != main.gameTime || d.dayTime != main.dayTime || d.raining || d.thundering || rules.containsKey("doDaylightCycle")) {
            putClock(out, d.gameTime, d.dayTime, d.clearWeatherTime, d.rainTime, d.thunderTime, d.raining, d.thundering);
        }
        if (d.hadSpawn() && (d.spawnX != main.spawnX || d.spawnY != main.spawnY || d.spawnZ != main.spawnZ || d.spawnAngle != main.spawnAngle
                || d.spawnPitch != main.spawnPitch)) {
            putSpawn(out, d.spawnX, d.spawnY, d.spawnZ, d.spawnAngle, d.spawnPitch);
        }
        return out.tags().isEmpty() ? null : out;
    }

    private static void putRules(NbtCompound out, Map<String, String> rules) {
        if (rules.isEmpty()) return;
        NbtCompound n = new NbtCompound();
        rules.forEach(n::putString);
        out.putCompound("GameRules", n);
    }

    private static void putClock(NbtCompound out, long gameTime, long dayTime, int clear, int rain, int thunder, boolean raining, boolean thundering) {
        out.putLong("Time", gameTime);
        out.putLong("DayTime", dayTime);
        out.putInt("clearWeatherTime", clear);
        out.putInt("rainTime", rain);
        out.putInt("thunderTime", thunder);
        out.putBoolean("raining", raining);
        out.putBoolean("thundering", thundering);
    }

    private static void putSpawn(NbtCompound out, int x, int y, int z, float angle, float pitch) {
        out.putInt("SpawnX", x);
        out.putInt("SpawnY", y);
        out.putInt("SpawnZ", z);
        out.putFloat("SpawnAngle", angle);
        out.putFloat("SpawnPitch", pitch);
    }
}
