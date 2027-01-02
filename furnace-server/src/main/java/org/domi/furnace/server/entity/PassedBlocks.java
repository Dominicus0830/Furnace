// 플레이어가 이번 틱에 지나간 길과 그 길에 닿은 칸(1.21.8 바닐라 Entity.movementThisTick·checkInsideBlocks).
package org.domi.furnace.server.entity;

import java.util.HashSet;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.FluidTicker;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.InsideBlocks;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Shape;

/** 주인 region 스레드 전용. */
public final class PassedBlocks {

    /** 이동 패킷이 옮긴 길(출발·도착 좌표 여섯 개씩). */
    private double[] moves = new double[12];
    private int count;

    /** 칸 하나에 할 일. 거짓을 돌려주면 순회를 멈춘다(죽거나 월드에서 빠짐). */
    @FunctionalInterface
    public interface Cell { boolean inside(Pos pos, int state); }

    /** 받아들인 이동 패킷 하나가 옮긴 길을 적는다. 제자리 패킷은 틱 끝의 이동이 같은 칸을 보므로 적지 않는다. */
    public void record(double fx, double fy, double fz, double tx, double ty, double tz) {
        if (fx == tx && fy == ty && fz == tz) return;
        int at = count * 6;
        if (at == moves.length) moves = java.util.Arrays.copyOf(moves, at * 2);
        moves[at] = fx;
        moves[at + 1] = fy;
        moves[at + 2] = fz;
        moves[at + 3] = tx;
        moves[at + 4] = ty;
        moves[at + 5] = tz;
        count++;
    }

    /** 틱이 끝났거나 순간이동했다. */
    public void clear() { count = 0; }

    /**
     * 적어 둔 이동과 (f → t) 이동에 닿은 칸마다 한 번씩 부른다. 공기는 건너뛴다. 이동은 바닐라처럼 축별로 나눠 걷는다.
     *
     * @param body    발 자리를 주면 그 자리의 몸통(바닐라 makeBoundingBox)
     * @param effects 걸음 번호와 유체의 효과를 받는 곳. 속도만 보는 순회면 null
     * @param fluid   유체에 닿은 칸(effects 가 있을 때만)
     */
    public void walk(ChunkLevel level, BoxAt body, double fx, double fy, double fz, double tx, double ty, double tz, Cell cell,
                     InsideBlockEffectApplier effects, Cell fluid) {
        AABB box = body.at(tx, ty, tz).deflate(1.0E-5F);
        if (!level.hasChunksAt(Entity.floor(box.minX()), Entity.floor(box.minZ()), Entity.floor(box.maxX()), Entity.floor(box.maxZ()))) return;
        HashSet<Pos> visited = new HashSet<>();
        boolean[] go = {true};
        for (int i = 0; i <= count && go[0]; i++) {
            int at = i * 6;
            double ax = fx, ay = fy, az = fz, bx = tx, by = ty, bz = tz;
            if (i < count) {
                ax = moves[at];
                ay = moves[at + 1];
                az = moves[at + 2];
                bx = moves[at + 3];
                by = moves[at + 4];
                bz = moves[at + 5];
            }
            BoxTraversal.byAxis(ax, ay, az, bx, by, bz, (x0, y0, z0, x1, y1, z1) -> {
                if (!go[0]) return;
                AABB from = body.at(x0, y0, z0);
                BoxTraversal.forEach(x0, y0, z0, x1, y1, z1, body.at(x1, y1, z1).deflate(1.0E-5F), (p, step) -> {
                    int s = level.getBlockState(p);
                    if (B.isAir(s) || !visited.add(p)) return true;
                    Shape shape = InsideBlocks.shape(s, level, p);
                    if (shape == null || BoxTraversal.touches(from, x0, y0, z0, x1, y1, z1, p, shape)) {
                        if (effects != null) effects.advanceStep(step);
                        if (!cell.inside(p, s)) return go[0] = false;
                    }
                    if (effects == null) return true;
                    int f = level.getFluidState(p);
                    if (!Fluids.isEmpty(f) && BoxTraversal.touchesFluid(from, x0, y0, z0, x1, y1, z1, p, FluidTicker.height(f, level, p))) {
                        effects.advanceStep(step);
                        if (!fluid.inside(p, f)) return go[0] = false;
                    }
                    return true;
                });
            });
        }
    }

    /** 발 자리를 주면 그 자리의 몸통. */
    @FunctionalInterface
    public interface BoxAt {
        AABB at(double x, double y, double z);
    }
}
