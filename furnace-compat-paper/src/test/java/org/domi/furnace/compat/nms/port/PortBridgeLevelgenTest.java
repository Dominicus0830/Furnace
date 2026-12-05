package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.SplittableRandom;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.nms.port.gen.LevelgenPorts;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** 영역 6 이식 줄(값 계산, check=pure): 바닐라 식 그대로 짠 기준과 같은 값이 나오는가. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PortBridgeLevelgenTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    /** 바닐라 PerlinNoise.wrap(Mth.lfloor) 그대로. */
    static double vanillaWrap(double d) {
        double q = d / 3.3554432E7 + 0.5;
        long l = (long) q;
        return d - (double) (q < (double) l ? l - 1L : l) * 3.3554432E7;
    }

    @Test
    void perlinNoiseWrapMatchesVanillaIncludingHugeValues() {
        double[] edges = {0.0, -0.0, 8388607.5, 8388608.0, -8388608.0, 3.3554432E7, -3.3554432E7, 1.6777216E7, 7.3e16, -7.3e16, 1e17, 1e300, Double.POSITIVE_INFINITY, Double.NaN};
        for (double e : edges) {
            assertEquals(Double.doubleToLongBits(vanillaWrap(e)), Double.doubleToLongBits(LevelgenPorts.PerlinNoise$wrap(e)), "wrap " + e);
        }
        SplittableRandom r = new SplittableRandom(7L);
        for (int i = 0; i < 20000; i++) {
            double v = (r.nextDouble() * 2 - 1) * Math.pow(2, r.nextInt(-10, 62));
            assertEquals(Double.doubleToLongBits(vanillaWrap(v)), Double.doubleToLongBits(LevelgenPorts.PerlinNoise$wrap(v)), "wrap " + v);
        }
    }

    @Test
    void debugLevelSourceGridMatchesTheVanillaFormula() {
        int total = org.domi.furnace.server.block.Blocks.get().stateCount();
        int width = (int) Math.ceil((float) Math.sqrt((float) total));
        int height = (int) Math.ceil((float) total / (float) width);
        BlockState air = LevelgenPorts.DebugLevelSource$getBlockStateFor(0, 0);
        assertEquals(org.domi.furnace.server.world.StateIds.AIR, air.furnaceStateId());
        SplittableRandom r = new SplittableRandom(11L);
        for (int n = 0; n < 5000; n++) {
            int x = r.nextInt(-5, 2 * width + 6), z = r.nextInt(-5, 2 * height + 6);
            int expect = org.domi.furnace.server.world.StateIds.AIR;
            if (x > 0 && z > 0 && x % 2 != 0 && z % 2 != 0) {
                int hx = x / 2, hz = z / 2;
                if (hx <= width && hz <= height) {
                    int i = Math.abs(hx * width + hz);
                    if (i < total) expect = i;
                }
            }
            assertEquals(expect, LevelgenPorts.DebugLevelSource$getBlockStateFor(x, z).furnaceStateId(), "(" + x + "," + z + ")");
        }
        // 칸 (3,1) 은 상태 번호 width(두 번째 줄 첫 칸)
        assertEquals(width, LevelgenPorts.DebugLevelSource$getBlockStateFor(3, 1).furnaceStateId());
    }

    @Test
    void seedSlimeChunkReturnsTheVanillaLegacyRandomState() {
        SplittableRandom r = new SplittableRandom(3L);
        for (int n = 0; n < 500; n++) {
            int cx = r.nextInt(-2000, 2000), cz = r.nextInt(-2000, 2000);
            long seed = r.nextLong(), salt = r.nextLong();
            long expect = seed + (long) (cx * cx * 4987142) + (long) (cx * 5947611) + (long) (cz * cz) * 4392871L + (long) (cz * 389711) ^ salt;
            net.minecraft.util.RandomSource got = LevelgenPorts.WorldgenRandom$seedSlimeChunk(cx, cz, seed, salt);
            java.util.Random ref = new java.util.Random(expect);   // 바닐라 옛 LCG 는 java.util.Random 과 같은 수열
            assertEquals(ref.nextInt(10), got.nextInt(10), "slime chunk " + cx + "," + cz);
            assertEquals(ref.nextLong(), got.nextLong());
            assertEquals(ref.nextInt(), got.nextInt());
            assertEquals(ref.nextDouble(), got.nextDouble());
            assertEquals(ref.nextBoolean(), got.nextBoolean());
        }
        // 돌려받은 난수는 shim 그대로 — 씨앗을 다시 심고 갈라 쓸 수 있다
        net.minecraft.util.RandomSource a = LevelgenPorts.WorldgenRandom$seedSlimeChunk(1, 2, 3L, 4L);
        a.setSeed(99L);
        assertEquals(new java.util.Random(99L).nextInt(1000), a.nextInt(1000));
    }
}
