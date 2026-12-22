// 플러그인 레벨 통로(T-211)의 나무 가장자리 모양 갱신용 레벨: Paper BlockStateListPopulator(+DummyGeneratorAccess)가 블록 동작의 updateShape 에 주는 것과
// 같은 답 — 블록은 이번 배치 사본(월드 + 받아들인 쓰기), 유체는 실제 월드(populator 는 유체를 감싼 레벨에서 읽고 나무 기록은 유체를 모른다),
// 예약 틱은 버린다(DummyGeneratorAccess). updateShape 가 그 밖의 것을 물으면 UnsupportedOperationException(호환 계층이 UnsupportedNmsCall 로).
package org.domi.furnace.server.world;

import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.ReadOnlyLevel;
import org.domi.furnace.server.world.gen.feature.FeatureWorldView;

final class SinkShapeLevel extends ReadOnlyLevel {

    /** 실제 월드 블록(사본 전) — 유체 읽기용. */
    interface OriginBlocks { int blockAt(int x, int y, int z); }

    private final FeatureWorldView view;
    private final OriginBlocks origin;

    SinkShapeLevel(FeatureWorldView view, OriginBlocks origin) {
        this.view = view;
        this.origin = origin;
    }

    @Override
    protected RuntimeException no(String what) {
        return new UnsupportedOperationException(what + " while updating tree edge shapes through a plugin level");
    }

    @Override public int getBlockState(Pos pos) { return view.getBlock(pos.x(), pos.y(), pos.z()); }

    @Override
    public int getFluidState(Pos pos) {
        if (isOutsideBuildHeight(pos.y())) return org.domi.furnace.server.block.Fluids.EMPTY;
        int s = origin.blockAt(pos.x(), pos.y(), pos.z());
        return BlockBehaviors.of(s).getFluidState(s);
    }

    @Override public int minBuildHeight() { return view.minBuildHeight(); }
    @Override public int maxBuildHeight() { return view.maxBuildHeight(); }

    // DummyGeneratorAccess: 예약 틱은 버린다
    @Override public void scheduleTick(Pos pos, int block, int delay, int priority) {}
    @Override public void scheduleFluidTick(Pos pos, int fluidType, int delay) {}
}
