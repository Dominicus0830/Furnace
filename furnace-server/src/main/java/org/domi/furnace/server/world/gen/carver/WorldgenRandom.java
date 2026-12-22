// 바닐라 WorldgenRandom 포팅 — carver origin chunk별 시드 초기화
package org.domi.furnace.server.world.gen.carver;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.WorldgenRandom")
public class WorldgenRandom extends LegacyRandom {

    public WorldgenRandom() {
        super(0L);
    }

    /**
     * 시드를 다시 정해도 남은 정규분포 값을 버리지 않는 것 — 바닐라 WorldgenRandom.setSeed 는 감싼 난수에만 시드를 넘기고 자기 gaussianSource 는
     * 그대로 둔다. 바닐라 카버는 정규분포를 쓰지 않아 차이가 없고, 데이터 팩 카버(clamped_normal)에서만 드러난다.
     */
    public static WorldgenRandom keepingGaussian() {
        return new WorldgenRandom() {
            @Override
            public void setSeed(long seed) {
                boolean pending = gaussianPending();
                double value = pendingGaussian();
                super.setSeed(seed);
                if (pending) restoreState(debugState(), true, value);
            }
        };
    }

    /** 바닐라 WorldgenRandom.setLargeFeatureSeed — vanilla: chunkX*rand ^ chunkZ*rand1 ^ baseSeed */
    public void setLargeFeatureSeed(long worldSeed, int x, int z) {
        setSeed(worldSeed);
        long randomLong  = nextLong();
        long randomLong1 = nextLong();
        setSeed((long)x * randomLong ^ (long)z * randomLong1 ^ worldSeed);
    }

    /** 바닐라 WorldgenRandom.setLargeFeatureWithSalt — random_spread placement용 region seed. */
    public void setLargeFeatureWithSalt(long worldSeed, int regionX, int regionZ, int salt) {
        setSeed((long) regionX * 341873128712L + (long) regionZ * 132897987541L + worldSeed + salt);
    }

    /** 바닐라 WorldgenRandom.setDecorationSeed — features/decoration per-chunk seed. */
    public long setDecorationSeed(long worldSeed, int blockX, int blockZ) {
        setSeed(worldSeed);
        long randomLong  = nextLong() | 1L;
        long randomLong1 = nextLong() | 1L;
        long decorationSeed = ((long) blockX * randomLong + (long) blockZ * randomLong1) ^ worldSeed;
        setSeed(decorationSeed);
        return decorationSeed;
    }

    /** 바닐라 WorldgenRandom.setFeatureSeed — featureIndex is the step-local sorter index. */
    public void setFeatureSeed(long decorationSeed, int featureIndex, int stepOrdinal) {
        setSeed(decorationSeed + featureIndex + 10000L * stepOrdinal);
    }
}
