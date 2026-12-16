package org.domi.furnace.compat.nms;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathTypeCache;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

/**
 * 서버 레벨 shim 의 길 종류 캐시(바닐라 {@code ServerLevel.pathTypesByPosCache}). 바닐라·Paper 는 칸별 해시 배열에 넣어 두고 {@code sendBlockUpdated} 가
 * 무효화한다. Furnace 서버 길찾기는 길 종류가 블록 상태 하나로 정해지므로 칸별 캐시 없이 늘 그 칸의 지금 상태로 정한다 — 이 하위 클래스도 같다:
 * {@link #getOrCompute} 는 늘 바닐라 {@code WalkNodeEvaluator.getPathTypeFromState}(Paper 몸통)로 계산하고 {@link #invalidate} 는 할 일이 없다.
 * 그래서 낡은 값이 없고(Paper 캐시는 플래그 2 없는 쓰기 뒤 낡을 수 있다 — 의도한 차이), 여러 region 스레드가 나눠 써도 안전하다.
 * 껍데기의 비공개 배열은 쓰지 않는다(공개 멤버를 전부 덮는다).
 */
public final class NmsPathTypeCache extends PathTypeCache {

    private NmsPathTypeCache() {}

    /**
     * 레벨 shim 이 만들 때 부른다. 껍데기 jar 없이 호환 jar 만 올린 경우(축소 빌드·일반 시험)에는 상위 클래스가 참조 틀이라 생성자가 던진다 — 그때는 null
     * (그 경우 이 칸을 읽는 Paper 몸통 {@code getPathTypeCache} 도 껍데기에만 있어 아무도 읽지 않는다). 실제 서버는 껍데기가 이겨 늘 만들어진다.
     */
    public static PathTypeCache create() {
        try {
            return new NmsPathTypeCache();
        } catch (UnsupportedNmsCall noShells) {
            return null;
        }
    }

    @Override
    public PathType getOrCompute(BlockGetter level, BlockPos pos) {
        return Access.pathTypeFromState(level, pos);
    }

    @Override
    public void invalidate(BlockPos pos) {}

    /** 바닐라 {@code getPathTypeFromState} 는 보호 정적 메서드다 — 바닐라 캐시는 같은 패키지라 부르고, 여기서는 하위 클래스 안에서 부른다(만들지 않는다). */
    private static final class Access extends WalkNodeEvaluator {
        private Access() {}

        static PathType pathTypeFromState(BlockGetter level, BlockPos pos) { return getPathTypeFromState(level, pos); }
    }
}
