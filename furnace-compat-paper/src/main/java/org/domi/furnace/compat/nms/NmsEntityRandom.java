package org.domi.furnace.compat.nms;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;

/**
 * 바닐라 {@code Entity.random} 값(필드 리다이렉트): 서버 엔티티의 난수를 그대로 돌리는 보기. 바닐라 엔티티 난수는 {@code LegacyRandomSource} 라
 * {@code fork}·{@code forkPositional} 도 그 꼴(다음 long 을 씨앗으로)이다. 매 호출 주인 스레드 검사(바닐라 엔티티 상태와 같은 규칙).
 */
public final class NmsEntityRandom implements RandomSource {
    private static final String WHAT = "Entity.random";
    private final Entity entity;

    public NmsEntityRandom(Entity entity) { this.entity = entity; }

    @Override public RandomSource fork() { return new LegacyRandomSource(nextLong()); }
    @Override public PositionalRandomFactory forkPositional() { return new LegacyRandomSource.LegacyPositionalRandomFactory(nextLong()); }
    @Override public void setSeed(long seed) { entity.furnaceRandomCall(WHAT, r -> { r.setSeed(seed); return null; }); }
    @Override public int nextInt() { return entity.furnaceRandomCall(WHAT, r -> r.nextInt()); }
    @Override public int nextInt(int bound) {
        if (bound <= 0) throw new IllegalArgumentException("Bound must be positive");   // 바닐라 LegacyRandomSource 와 같은 문구
        return entity.furnaceRandomCall(WHAT, r -> r.nextInt(bound));
    }
    @Override public long nextLong() { return entity.furnaceRandomCall(WHAT, r -> r.nextLong()); }
    @Override public boolean nextBoolean() { return entity.furnaceRandomCall(WHAT, r -> r.nextBoolean()); }
    @Override public float nextFloat() { return entity.furnaceRandomCall(WHAT, r -> r.nextFloat()); }
    @Override public double nextDouble() { return entity.furnaceRandomCall(WHAT, r -> r.nextDouble()); }
    @Override public double nextGaussian() { return entity.furnaceRandomCall(WHAT, r -> r.nextGaussian()); }
}
