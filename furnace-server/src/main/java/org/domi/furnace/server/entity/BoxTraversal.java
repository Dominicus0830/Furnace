// 1.21.3 바닐라 BlockGetter.boxTraverseBlocks 와 AABB.collidedAlongVector: 몸통이 지나온 길의 칸과, 그 길이 블록 모양에 닿았는지.
package org.domi.furnace.server.entity;

import java.util.LinkedHashSet;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Shape;

final class BoxTraversal {

    private BoxTraversal() {}

    private static final double SHORT_SQR = 0.99999F * 0.99999F;

    /** 거의 한 칸 이상 움직였는가. 아니면 몸통이 걸친 칸만 본다. */
    static boolean isLong(double fx, double fy, double fz, double tx, double ty, double tz) {
        double dx = tx - fx, dy = ty - fy, dz = tz - fz;
        return !(dx * dx + dy * dy + dz * dz < SHORT_SQR);
    }

    /** 지나간 칸: 짧게 움직였으면 몸통이 걸친 칸만(x 가 가장 빨리 돌고 y, z 순), 길면 지나온 길의 칸부터. */
    static Iterable<Pos> passed(double fx, double fy, double fz, double tx, double ty, double tz, AABB box) {
        if (isLong(fx, fy, fz, tx, ty, tz)) return cells(fx, fy, fz, tx, ty, tz, box);
        int x0 = floor(box.minX()), y0 = floor(box.minY()), z0 = floor(box.minZ());
        int x1 = floor(box.maxX()), y1 = floor(box.maxY()), z1 = floor(box.maxZ());
        var out = new java.util.ArrayList<Pos>((x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1));
        for (int z = z0; z <= z1; z++) for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) out.add(new Pos(x, y, z));
        return out;
    }

    /** 길게 움직였을 때의 칸 순서: 몸통의 작은 쪽 모서리가 지나온 길의 칸(17번까지), 그다음 몸통이 지금 걸친 칸. */
    static Iterable<Pos> cells(double fx, double fy, double fz, double tx, double ty, double tz, AABB box) {
        double dx = tx - fx, dy = ty - fy, dz = tz - fz;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double ex = dx / len * 1.0E-7, ey = dy / len * 1.0E-7, ez = dz / len * 1.0E-7;
        LinkedHashSet<Pos> out = new LinkedHashSet<>();
        alongTravel((x0, y0, z0, x1, y1, z1) -> {
            for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) out.add(new Pos(x, y, z));
            return true;
        }, box.minX() - dx - ex, box.minY() - dy - ey, box.minZ() - dz - ez, box.minX() + ex, box.minY() + ey, box.minZ() + ez, box);
        int x0 = floor(box.minX()), y0 = floor(box.minY()), z0 = floor(box.minZ());
        int x1 = floor(box.maxX()), y1 = floor(box.maxY()), z1 = floor(box.maxZ());
        for (int z = z0; z <= z1; z++) for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) out.add(new Pos(x, y, z));
        return out;
    }

    /**
     * {@link #cells} 가 낼 칸이 모두 공기인가. 폭발에 날아가는 TNT 수만 개는 대개 빈 곳만 지나는데, 칸 목록(겹침을 거르는 해시)을 만드는 값이
     * 읽는 값보다 훨씬 비싸다 — 같은 길을 목록 없이 먼저 읽어 보고, 공기뿐이면 할 일이 없다.
     */
    static boolean onlyAir(ChunkLevel level, double fx, double fy, double fz, double tx, double ty, double tz, AABB box) {
        if (!level.onlyAir(floor(box.minX()), floor(box.minY()), floor(box.minZ()), floor(box.maxX()), floor(box.maxY()), floor(box.maxZ()), false)) return false;
        double dx = tx - fx, dy = ty - fy, dz = tz - fz;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double ex = dx / len * 1.0E-7, ey = dy / len * 1.0E-7, ez = dz / len * 1.0E-7;
        double sx = box.minX() - dx - ex, sy = box.minY() - dy - ey, sz = box.minZ() - dz - ez;
        ex += box.minX();
        ey += box.minY();
        ez += box.minZ();
        // 걸을 수 있는 가장 넓은 상자가 드는 구역이 모두 비었으면 걷지 않아도 안다
        if (level.onlyAir(low(sx, ex), low(sy, ey), low(sz, ez), high(sx, ex, box.getXsize()), high(sy, ey, box.getYsize()), high(sz, ez, box.getZsize()), true)) return true;
        return alongTravel((x0, y0, z0, x1, y1, z1) -> level.onlyAir(x0, y0, z0, x1, y1, z1, false), sx, sy, sz, ex, ey, ez, box);
    }

    /** 한 축에서 {@link #alongTravel} 이 닿을 수 있는 가장 낮은·높은 칸: 출발 칸에서 걸음 수(17)까지, 도착 칸을 한 칸 넘게 지나치지 않는다. */
    private static int low(double s, double e) { return Math.max(floor(s) - MAX_STEPS, Math.min(floor(s), floor(e)) - 1); }

    private static int high(double s, double e, double size) { return Math.min(floor(s) + MAX_STEPS, Math.max(floor(s), floor(e)) + 1) + 1 + (int) Math.ceil(size); }

    private static final int MAX_STEPS = 17;

    /** 길에서 만난 칸 묶음(양 끝 포함) 하나. 거짓이면 그만 걷는다. */
    private interface CellBox {
        boolean visit(int x0, int y0, int z0, int x1, int y1, int z1);
    }

    /** 끝까지 걸었으면 참. */
    private static boolean alongTravel(CellBox out, double sx, double sy, double sz, double ex, double ey, double ez, AABB box) {
        double dx = ex - sx, dy = ey - sy, dz = ez - sz;
        int x = floor(sx), y = floor(sy), z = floor(sz);
        int stepX = sign(dx), stepY = sign(dy), stepZ = sign(dz);
        double perX = stepX == 0 ? Double.MAX_VALUE : stepX / dx;
        double perY = stepY == 0 ? Double.MAX_VALUE : stepY / dy;
        double perZ = stepZ == 0 ? Double.MAX_VALUE : stepZ / dz;
        double nextX = perX * (stepX > 0 ? 1.0 - frac(sx) : frac(sx));
        double nextY = perY * (stepY > 0 ? 1.0 - frac(sy) : frac(sy));
        double nextZ = perZ * (stepZ > 0 ? 1.0 - frac(sz) : frac(sz));
        int steps = 0;
        while (nextX <= 1.0 || nextY <= 1.0 || nextZ <= 1.0) {
            if (nextX < nextY) {
                if (nextX < nextZ) {
                    x += stepX;
                    nextX += perX;
                } else {
                    z += stepZ;
                    nextZ += perZ;
                }
            } else if (nextY < nextZ) {
                y += stepY;
                nextY += perY;
            } else {
                z += stepZ;
                nextZ += perZ;
            }
            if (steps++ >= MAX_STEPS) break;
            double[] hit = new AABB(x, y, z, x + 1, y + 1, z + 1).clip(sx, sy, sz, ex, ey, ez);
            if (hit == null) continue;
            int x1 = floor(Math.clamp(hit[0], x + (double) 1.0E-5F, x + 1.0 - 1.0E-5F) + box.getXsize());
            int y1 = floor(Math.clamp(hit[1], y + (double) 1.0E-5F, y + 1.0 - 1.0E-5F) + box.getYsize());
            int z1 = floor(Math.clamp(hit[2], z + (double) 1.0E-5F, z + 1.0 - 1.0E-5F) + box.getZsize());
            if (!out.visit(x, y, z, x1, y1, z1)) return false;
        }
        return true;
    }

    /** 몸통 bb 가 (f → t) 로 움직이는 길에서 칸 p 의 모양에 닿았는가. */
    static boolean touches(AABB bb, double fx, double fy, double fz, double tx, double ty, double tz, Pos p, Shape shape) {
        double cx = mid(bb.minX(), bb.maxX()), cy = mid(bb.minY(), bb.maxY()), cz = mid(bb.minZ(), bb.maxZ());
        AABB at = bb.move(-cx, -cy, -cz).move(tx, ty, tz);   // 도착점을 한가운데로 한 몸통
        double ex = cx + (fx - mid(at.minX(), at.maxX())), ey = cy + (fy - at.minY()), ez = cz + (fz - mid(at.minZ(), at.maxZ()));
        double hx = bb.getXsize() * 0.5, hy = bb.getYsize() * 0.5, hz = bb.getZsize() * 0.5;
        for (int i = 0; i < shape.boxCount(); i++) {
            AABB grown = new AABB(shape.boxValue(i, 0) + p.x(), shape.boxValue(i, 1) + p.y(), shape.boxValue(i, 2) + p.z(),
                    shape.boxValue(i, 3) + p.x(), shape.boxValue(i, 4) + p.y(), shape.boxValue(i, 5) + p.z()).inflate(hx, hy, hz);
            if (grown.contains(ex, ey, ez) || grown.contains(cx, cy, cz) || grown.clip(cx, cy, cz, ex, ey, ez) != null) return true;
        }
        return false;
    }

    private static double mid(double a, double b) { return a + 0.5 * (b - a); }

    private static double frac(double d) { return d - Math.floor(d); }

    private static int sign(double d) { return d == 0.0 ? 0 : d > 0.0 ? 1 : -1; }

    private static int floor(double d) { return (int) Math.floor(d); }
}
