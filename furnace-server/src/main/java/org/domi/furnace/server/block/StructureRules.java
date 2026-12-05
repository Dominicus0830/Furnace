// 바닐라 StructurePiece 의 정적 칸 판정: 이식 줄이 레벨(주인 region)과 칸으로 부른다(구조물 생성기의 PostCtx 판은 world.gen.structure.StructurePiece).
package org.domi.furnace.server.block;

import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.level.levelgen.structure.StructurePiece")
public final class StructureRules {
    private StructureRules() {}

    private static final String[] HORIZONTAL = {"north", "east", "south", "west"};   // Direction.Plane.HORIZONTAL 순서
    private static final int[][] STEP = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};            // (dx, dz)

    /**
     * 바닐라 StructurePiece.reorient(level, pos, state): 상자 상태의 방향을 이웃 네 칸으로 고른다. 이웃이 상자면 그대로,
     * 꽉 찬 가림 블록이 정확히 하나면 그 반대쪽, 아니면 원래 방향에서 막힌 만큼 돌린다(반대 → 시계 방향 → 반대, 마지막 이웃 계산은 바닐라도 안 쓴다).
     * state 에 facing 속성이 없으면 바닐라 setValue/getValue 처럼 IllegalArgumentException.
     */
    public static int reorient(BlockLevel level, Pos pos, int state) {
        Prop facing = B.prop("facing");
        int found = -1;
        for (int d = 0; d < 4; d++) {
            int n = level.getBlockState(pos.offset(STEP[d][0], 0, STEP[d][1]));
            if (Blocks.get().nameOfState(n).equals("minecraft:chest")) return state;
            if (B.isFullOcclusion(n)) {
                if (found != -1) { found = -1; break; }
                found = d;
            }
        }
        if (found != -1) return withFacing(facing, state, HORIZONTAL[(found + 2) & 3]);
        int f = java.util.Arrays.asList(HORIZONTAL).indexOf(facing.valueName(state));
        if (f < 0) throw new IllegalArgumentException("Cannot get property facing as it does not exist (or is not horizontal) on " + Blocks.get().nameOfState(state));
        if (solid(level, pos, f)) f = (f + 2) & 3;   // getOpposite
        if (solid(level, pos, f)) f = (f + 1) & 3;   // getClockWise
        if (solid(level, pos, f)) f = (f + 2) & 3;   // getOpposite
        return withFacing(facing, state, HORIZONTAL[f]);
    }

    private static boolean solid(BlockLevel level, Pos pos, int dir) {
        return B.isFullOcclusion(level.getBlockState(pos.offset(STEP[dir][0], 0, STEP[dir][1])));
    }

    private static int withFacing(Prop facing, int state, String value) {
        if (facing.indexOf(state, value) < 0) throw new IllegalArgumentException("Cannot set property facing to " + value + " on " + Blocks.get().nameOfState(state));
        return facing.with(state, value);
    }
}
