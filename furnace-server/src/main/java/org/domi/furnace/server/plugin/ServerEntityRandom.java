package org.domi.furnace.server.plugin;

import org.domi.furnace.api.internal.ChunkInternals;
import org.domi.furnace.server.block.LegacyRandomSource;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.entity.Entity;

/**
 * 호환 {@code Entity.random} 보기: 서버 엔티티의 난수 객체를 그대로 돌린다(사본이 아니라 호출 순서·수열이 바닐라와 같다).
 * 엔티티 난수는 바닐라처럼 {@code LegacyRandomSource} 다(씨앗 있는 생성·플레이어 포함). 부르는 쪽(호환)이 주인 스레드·세션 잠금을 지킨다.
 */
final class ServerEntityRandom implements ChunkInternals.EntityRandomView {
    private final RandomSource r;

    ServerEntityRandom(RandomSource r) { this.r = r; }

    @Override public int nextInt() { return r.nextInt(); }
    @Override public int nextInt(int bound) { return r.nextInt(bound); }
    @Override public long nextLong() { return r.nextLong(); }
    @Override public float nextFloat() { return r.nextFloat(); }
    @Override public double nextDouble() { return r.nextDouble(); }
    @Override public boolean nextBoolean() { return r.nextBoolean(); }
    @Override public double nextGaussian() { return r.nextGaussian(); }

    @Override
    public void setSeed(long seed) { legacy(r).setSeed(seed); }

    @Override
    public ChunkInternals.EntityOp.RandomState state() {
        LegacyRandomSource l = legacy(r);
        return new ChunkInternals.EntityOp.RandomState(l.rawState(), l.gaussianPending(), l.pendingGaussian());
    }

    /** 기록한 상태로 맞춘다(월드 밖에서 돌린 난수를 넣은 엔티티에 잇는다). */
    static void restore(Entity e, ChunkInternals.EntityOp.RandomState s) { legacy(e.random()).restoreState(s.raw(), s.haveGaussian(), s.gaussian()); }

    private static LegacyRandomSource legacy(RandomSource r) {
        if (r instanceof LegacyRandomSource l) return l;
        throw new IllegalStateException("entity random is not a legacy random source: " + r.getClass().getName());
    }
}
