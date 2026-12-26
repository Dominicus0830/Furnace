// Paper RandomSourceWrapper: 플러그인이 준 java.util.Random 을 서버 난수 자리에 꽂는다(Bukkit Structure#place, ItemFactory#enchantWithLevels). 값은 모두 그 Random 에서 꺼낸다.
package org.domi.furnace.server.plugin;

import java.util.Random;
import org.domi.furnace.server.world.gen.carver.LegacyRandom;

final class JavaRandomSource extends LegacyRandom implements org.domi.furnace.server.block.RandomSource {

    private final Random random;

    JavaRandomSource(Random random) {
        super(0L);
        this.random = java.util.Objects.requireNonNull(random, "random");
    }

    @Override public synchronized void setSeed(long seed) { if (random != null) random.setSeed(seed); }   // 부모 생성자가 부를 때는 아직 null

    @Override public int nextInt() { return random.nextInt(); }

    @Override public int nextInt(int bound) { return random.nextInt(bound); }

    @Override public long nextLong() { return random.nextLong(); }

    @Override public float nextFloat() { return random.nextFloat(); }

    @Override public double nextDouble() { return random.nextDouble(); }

    @Override public boolean nextBoolean() { return random.nextBoolean(); }

    @Override public synchronized double nextGaussian() { return random.nextGaussian(); }

    /** 바닐라 RandomSource#consumeCount 기본 몸통: nextInt() 를 count 번. */
    @Override public void consumeCount(int count) { for (int i = 0; i < count; i++) random.nextInt(); }

    @Override
    public org.domi.furnace.server.world.gen.noise.LegacyPositionalRandom forkPositional() { throw new UnsupportedOperationException("Not supported yet."); }
}
