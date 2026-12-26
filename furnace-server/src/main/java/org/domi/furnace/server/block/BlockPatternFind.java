// 바닐라 BlockPattern.find(level, pos): pos..pos+(n-1) 상자의 각 칸을 왼쪽 위 앞 칸으로 삼아 24 방향(앞·위)마다 모양을 맞춰 본다.
// 눕히거나 뒤집은 모양도 맞는다. 골렘·위더 소환과 발사기의 바탕 모양 판정에 쓴다. 깊이 1 짜리만 다룬다.
package org.domi.furnace.server.block;

import java.util.function.IntPredicate;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.level.block.state.pattern.BlockPattern")
public final class BlockPatternFind {

    private BlockPatternFind() {}

    /** BlockPatternMatch: 왼쪽 위 앞 칸과 앞(forwards)·위(up) 방향, 모양의 너비·높이. */
    public record Match(Pos frontTopLeft, int forwards, int up, int width, int height) {

        /** getBlock(i, j, 0).getPos(). */
        public Pos cell(int i, int j) {
            int fx = Dir.DX[forwards], fy = Dir.DY[forwards], fz = Dir.DZ[forwards];
            int ux = Dir.DX[up], uy = Dir.DY[up], uz = Dir.DZ[up];
            return frontTopLeft.offset(-ux * j + (fy * uz - fz * uy) * i, -uy * j + (fz * ux - fx * uz) * i, -uz * j + (fx * uy - fy * ux) * i);
        }

        /** clearPatternBlocks·updatePatternBlocks 의 순서(열마다 위에서 아래로). */
        public Pos[] cells() {
            Pos[] out = new Pos[width * height];
            for (int i = 0; i < width; i++) for (int j = 0; j < height; j++) out[i * height + j] = cell(i, j);
            return out;
        }
    }

    /** rows[j] 의 i 번째 글자: '#' 는 base, '^' 는 head, '~' 는 공기, ' ' 는 아무것. 못 찾으면 null. */
    public static Match find(BlockLevel level, Pos pos, String[] rows, IntPredicate base, IntPredicate head) {
        int height = rows.length, width = rows[0].length();
        int n = Math.max(width, height);
        // BlockPos.betweenClosed 순서: x 가 가장 빨리 돌고 그다음 y, z. 먼저 맞는 것이 지울 칸과 소환 자리를 정한다.
        for (int z = 0; z < n; z++) {
            for (int y = 0; y < n; y++) {
                for (int x = 0; x < n; x++) {
                    Pos p = pos.offset(x, y, z);
                    for (int forwards : Dir.ALL) {
                        for (int up : Dir.ALL) {
                            if (up == forwards || up == Dir.opposite(forwards)) continue;
                            Match m = new Match(p, forwards, up, width, height);
                            if (matches(level, m, rows, base, head)) return m;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static boolean matches(BlockLevel level, Match m, String[] rows, IntPredicate base, IntPredicate head) {
        for (int i = 0; i < m.width(); i++) {
            for (int j = 0; j < m.height(); j++) {
                char c = rows[j].charAt(i);
                if (c == ' ') continue;
                int s = level.getBlockState(m.cell(i, j));
                boolean ok = switch (c) {
                    case '~' -> B.isAir(s);
                    case '^' -> head.test(s);
                    default -> base.test(s);
                };
                if (!ok) return false;
            }
        }
        return true;
    }
}
