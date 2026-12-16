package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.HolderGetter;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsNoiseData;
import org.domi.furnace.compat.nms.NmsRandomStates;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.gen.NoiseRouter;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.domi.furnace.server.world.gen.df.DensityFunction;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * RandomState(2026-12-16 레벨 shim 2차) — shim 쪽. {@link RandomStateShellTest} 가 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다.
 * {@code ServerChunkCache#randomState()} 가 Paper {@code create} 로 만든 진짜 상태인지, 그 라우터 15칸·기후 표본기·광석/대수층 난수가 서버 생성기(같은 바닐라 데이터의
 * 바닐라 식 이식)와 칸마다 같은지 본다 — 오버월드(살아 있는 월드), 네더·엔드(legacy 난수 — 서버 생성기를 따로 만들어 견줌), 평지(dummy, 전부 0).
 * Paper 전용 멤버는 손 shim 컴파일 틀에 없어 이름으로 부른다.
 */
public final class ShimRandomStateProbe {
    static final long SEED = 7_331_090_211L;
    static BlockRegistry blocks;
    static RegistrySet registries;

    private ShimRandomStateProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    static Object call(Object target, String name, Object... args) throws ReflectiveOperationException {
        for (Method m : target.getClass().getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                m.setAccessible(true);   // 공개 메서드라도 공개 아닌 클래스·인터페이스에 선언된 것
                return m.invoke(target, args);
            }
        }
        throw new NoSuchMethodException(target.getClass().getName() + "#" + name + "/" + args.length);
    }

    /** Paper 라우터 칸 이름 ↔ 서버 라우터 칸(서버는 vegetation 을 humidity 라 부른다). */
    static final String[][] ROUTER = {
            {"barrierNoise", "barrierNoise"}, {"fluidLevelFloodednessNoise", "fluidLevelFloodednessNoise"}, {"fluidLevelSpreadNoise", "fluidLevelSpreadNoise"},
            {"lavaNoise", "lavaNoise"}, {"temperature", "temperature"}, {"vegetation", "humidity"}, {"continents", "continents"}, {"erosion", "erosion"},
            {"depth", "depth"}, {"ridges", "ridges"}, {"initialDensityWithoutJaggedness", "initialDensityWithoutJaggedness"}, {"finalDensity", "finalDensity"},
            {"veinToggle", "veinToggle"}, {"veinRidged", "veinRidged"}, {"veinGap", "veinGap"}};

    static NoiseRouter serverRouter(NoiseWorldSource src) throws ReflectiveOperationException {
        Method m = NoiseWorldSource.class.getDeclaredMethod("router");
        m.setAccessible(true);
        return (NoiseRouter) m.invoke(src);
    }

    /** 칸 수백 개에서 Paper 상태와 서버 생성기를 견준다. */
    static void compare(List<String> out, String dim, Object state, NoiseWorldSource src, int minY, int maxY) throws ReflectiveOperationException {
        NoiseRouter server = serverRouter(src);
        Object router = call(state, "router"), sampler = call(state, "sampler");
        Class<?> ctxClass = Class.forName("net.minecraft.world.level.levelgen.DensityFunction$SinglePointContext", true, state.getClass().getClassLoader());
        var ctxCtor = ctxClass.getConstructor(int.class, int.class, int.class);
        java.util.Random pick = new java.util.Random(SEED ^ dim.hashCode());
        int mismatches = 0, varied = 0;
        for (int i = 0; i < 160 && mismatches < 8; i++) {
            int x = pick.nextInt(20_000) - 10_000, z = pick.nextInt(20_000) - 10_000, y = minY + pick.nextInt(maxY - minY);
            Object ctx = ctxCtor.newInstance(x, y, z);
            var sctx = new DensityFunction.SinglePointContext(x, y, z);
            for (String[] f : ROUTER) {
                double paper = (double) call(call(router, f[0]), "compute", ctx);
                double ours = ((DensityFunction) NoiseRouter.class.getMethod(f[1]).invoke(server)).compute(sctx);
                if (f[0].equals("finalDensity") && paper != 0.0) varied++;
                if (Double.compare(paper, ours) != 0) {
                    mismatches++;
                    out.add(dim + " router." + f[0] + " at " + x + "," + y + "," + z + ": Paper " + paper + " server " + ours);
                }
            }
            if ((i & 3) == 0) {
                int qx = x >> 2, qy = y >> 2, qz = z >> 2;
                Object t = call(sampler, "sample", qx, qy, qz);
                long[] paperTarget = {(long) call(t, "temperature"), (long) call(t, "humidity"), (long) call(t, "continentalness"), (long) call(t, "erosion"),
                        (long) call(t, "depth"), (long) call(t, "weirdness")};
                check(out, dim + " climate at " + qx + "," + qy + "," + qz, java.util.Arrays.toString(src.climateTarget(qx, qy, qz)), java.util.Arrays.toString(paperTarget));
                check(out, dim + " ore random at " + x + "," + y + "," + z, server.oreRandom().at(x, y, z).nextLong(), call(call(call(state, "oreRandom"), "at", x, y, z), "nextLong"));
                check(out, dim + " aquifer random at " + x + "," + y + "," + z, server.aquiferRandom().at(x, y, z).nextLong(),
                        call(call(call(state, "aquiferRandom"), "at", x, y, z), "nextLong"));
            }
        }
        check(out, dim + " final density varies (the comparison is not all zeros)", true, varied > 40);
    }

    static Object paperState(String settingsId) throws Throwable {
        Method create = RandomState.class.getMethod("create", NoiseGeneratorSettings.class, HolderGetter.class, long.class);
        return create.invoke(null, NmsNoiseData.settings(settingsId), NmsNoiseData.noises(), SEED);
    }

    public static List<String> run() {
        List<String> out = new ArrayList<>();
        FurnaceTestServer server = null;
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).seed(SEED)
                    .generator((b, r) -> {
                        blocks = b;
                        registries = r;
                        return NoiseWorldSource.overworld(SEED, b, r, "minecraft:overworld");
                    }, 100).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            check(out, "Paper bodies present", true, NmsRandomStates.paperBodies());
            var tp = server.join("RandomStateProbe");
            server.tick(2);
            ServerLevel level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
            RandomState state = level.getChunkSource().randomState();
            check(out, "same object", true, state == level.getChunkSource().randomState());
            check(out, "bound to the world", level.getWorld().furnaceHandle(), state.furnaceWorld());
            check(out, "noise settings id from the server", "minecraft:overworld",
                    org.domi.furnace.api.Furnace.server().internals().scratchWorlds().noiseSettings(level.getWorld().furnaceHandle()));
            check(out, "router present", true, call(state, "router") != null);
            check(out, "surface system present", true, call(state, "surfaceSystem") != null);
            var overworld = NoiseWorldSource.of(((org.domi.furnace.server.plugin.WorldHandle) level.getWorld().furnaceHandle()).handle().worldSource());
            compare(out, "overworld", state, overworld, -64, 320);
            compare(out, "nether", paperState("minecraft:nether"), NoiseWorldSource.nether(SEED, blocks, registries), 0, 128);
            compare(out, "end", paperState("minecraft:end"), NoiseWorldSource.end(SEED, blocks, registries), 0, 256);
            Object flat = call(paperState(null), "sampler");
            Object t = call(flat, "sample", 100, 10, -40);
            check(out, "flat (dummy) climate", 0L, (long) call(t, "temperature") | (long) call(t, "continentalness") | (long) call(t, "weirdness"));
        } catch (Throwable t) {
            var w = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(w));
            out.add("threw: " + w);
        } finally {
            if (server != null) server.close();
        }
        return out;
    }
}
