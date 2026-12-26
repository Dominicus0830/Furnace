// 플레이어가 이번 틱에 지나간 길과 그 길에 닿은 칸(1.21.4 바닐라 Entity.movementThisTick·checkInsideBlocks).
package org.domi.furnace.server.entity;

import java.util.HashSet;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.InsideBlocks;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Shape;

/** 주인 region 스레드 전용. */
public final class PassedBlocks {

    private static final int LAVA = B.id("lava");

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
     * 적어 둔 이동과 (f → t) 이동에 닿은 칸마다 한 번씩 부른다. 공기는 건너뛴다. 불이나 용암 칸이 있었으면 참.
     *
     * @param body 발 자리를 주면 그 자리의 몸통(바닐라 makeBoundingBox)
     */
    public boolean walk(ChunkLevel level, BoxAt body, double fx, double fy, double fz, double tx, double ty, double tz, Cell cell) {
        AABB box = body.at(tx, ty, tz).deflate(1.0E-5F);
        if (!level.hasChunksAt(Entity.floor(box.minX()), Entity.floor(box.minZ()), Entity.floor(box.maxX()), Entity.floor(box.maxZ()))) return false;
        HashSet<Pos> visited = count == 0 ? null : new HashSet<>();
        boolean burning = false;
        for (int i = 0; i <= count; i++) {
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
            AABB from = body.at(ax, ay, az);
            for (Pos p : BoxTraversal.passed(ax, ay, az, bx, by, bz, body.at(bx, by, bz).deflate(1.0E-5F))) {
                int s = level.getBlockState(p);
                if (B.isAir(s) || visited != null && !visited.add(p)) continue;
                Shape shape = InsideBlocks.shape(s, level, p);
                if (shape != null && !BoxTraversal.touches(from, ax, ay, az, bx, by, bz, p, shape)) continue;
                boolean go = cell.inside(p, s);
                burning |= B.is(s, LAVA) || B.isTag(s, "minecraft:fire");
                if (!go) return burning;
            }
        }
        return burning;
    }

    /** 발 자리를 주면 그 자리의 몸통. */
    @FunctionalInterface
    public interface BoxAt {
        AABB at(double x, double y, double z);
    }
}
