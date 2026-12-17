package org.domi.furnace.compat.shimgen.o3;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.dimension.DimensionType;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 차원 타입 나머지 값(2026-12-17) — shim 쪽. {@link LevelStorageShellTest} 가 따로 된 로더에서 부른다. 세 차원의 고정 시각·영원히 타는 블록 태그·하늘 효과·
 * 몬스터 설정이 바닐라 dimension_type JSON 값인지, 그리고 그 설정을 읽는 Paper 몸통({@code Monster.isDarkEnoughToSpawn})이 도는지 본다.
 */
public final class ShimDimensionTypeProbe {
    private ShimDimensionTypeProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    static String light(IntProvider p) {
        if (p instanceof ConstantInt c) return "const " + c.getValue();
        if (p instanceof UniformInt u) return "uniform " + u.getMinValue() + ".." + u.getMaxValue();
        return String.valueOf(p);
    }

    static void checkType(List<String> out, String name, DimensionType t, OptionalLong fixed, String infiniburn, String effects,
                          boolean piglinSafe, boolean raids, String light, int blockLimit) {
        check(out, name + " fixedTime", fixed, t.fixedTime());
        check(out, name + " infiniburn", infiniburn, t.infiniburn().location().toString());
        check(out, name + " effects", effects, t.effectsLocation().toString());
        var m = t.monsterSettings();
        check(out, name + " piglinSafe", piglinSafe, m.piglinSafe());
        check(out, name + " hasRaids", raids, m.hasRaids());
        check(out, name + " light", light, light(m.monsterSpawnLightTest()));
        check(out, name + " block light limit", blockLimit, m.monsterSpawnBlockLightLimit());
        check(out, name + " same settings", true, m == t.monsterSettings() && m.monsterSpawnLightTest() == t.monsterSpawnLightTest());
    }

    public static List<String> run() {
        List<String> out = new ArrayList<>();
        FurnaceTestServer server = null;
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).multiWorld(true).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            Bukkit.createWorld(new org.bukkit.WorldCreator("dt_nether").environment(World.Environment.NETHER));
            Bukkit.createWorld(new org.bukkit.WorldCreator("dt_end").environment(World.Environment.THE_END));
            int seen = 0;
            for (World bw : Bukkit.getWorlds()) {
                DimensionType t = ((CraftWorld) bw).getHandle().dimensionType();
                switch (bw.getEnvironment()) {
                    case NORMAL -> checkType(out, "overworld", t, OptionalLong.empty(), "minecraft:infiniburn_overworld", "minecraft:overworld",
                            false, true, "uniform 0..7", 0);
                    case NETHER -> checkType(out, "nether", t, OptionalLong.of(18000L), "minecraft:infiniburn_nether", "minecraft:the_nether",
                            true, false, "const 7", 15);
                    case THE_END -> {
                        checkType(out, "end", t, OptionalLong.of(6000L), "minecraft:infiniburn_end", "minecraft:the_end", false, true, "uniform 0..7", 0);
                    }
                    default -> { continue; }
                }
                seen++;
            }
            check(out, "three dimensions", 3, seen);

            // Paper 몸통: 오버월드 바닥(기반암 속, 하늘·블록 빛 0)은 늘 충분히 어둡다
            CraftWorld w = (CraftWorld) Bukkit.getWorlds().get(0);
            ServerLevel level = w.getHandle();
            int minY = w.getMinHeight();
            w.getChunkAt(0, 0);
            Class<?> monster = Class.forName("net.minecraft.world.entity.monster.Monster", true, ShimDimensionTypeProbe.class.getClassLoader());
            Class<?> accessor = Class.forName("net.minecraft.world.level.ServerLevelAccessor", false, ShimDimensionTypeProbe.class.getClassLoader());
            var dark = MethodHandles.publicLookup().findStatic(monster, "isDarkEnoughToSpawn",
                    MethodType.methodType(boolean.class, accessor, BlockPos.class, RandomSource.class));
            Object answer = w.furnaceHandle().scheduler(new org.domi.furnace.api.world.BlockPos(0, minY, 0)).submit(() -> {
                try {
                    return (Object) dark.invoke(level, new BlockPos(0, minY, 0), RandomSource.create(1L));
                } catch (Throwable t) {
                    return t.toString();
                }
            }).get(60, java.util.concurrent.TimeUnit.SECONDS);
            check(out, "isDarkEnoughToSpawn underground", true, answer);
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            out.add("threw: " + sw);
        } finally {
            if (server != null) server.close();
        }
        return out;
    }
}
