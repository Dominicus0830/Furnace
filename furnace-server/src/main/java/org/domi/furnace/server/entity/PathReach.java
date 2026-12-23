// 진행 중인 길찾기들이 "길을 다시 찾을 만큼 가깝다"고 볼 범위를 한 번 모아 두고, 칸이 바뀔 때마다 모든 몹을 훑는 대신 그 범위만 본다.
// 모아 둔 범위는 PathNavigation.shouldRecomputePath 보다 넓기만 하면 된다(걸리면 부르는 쪽이 원래대로 몹마다 묻는다). 몹이 움직이거나 길이 바뀌면
// 버리고, 바뀜 없이 몇 번 이어서 물을 때만 모은다 — 몹 틱 사이에 블록이 하나씩 바뀌는 보통 때는 예전과 같은 일만 한다.
package org.domi.furnace.server.entity;

import java.util.Collection;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ai.navigation.PathNavigation;

final class PathReach {
    /** 이보다 적으면 그냥 훑는 것이 싸다. */
    private static final int FEW = 8;
    /** 바뀜 없이 이만큼 이어서 물으면 모은다. */
    private static final int SETTLE = 4;

    private int asked;
    private boolean ready;
    /** 범위마다 {x, y, z, 반지름 제곱}. */
    private double[] balls = new double[64];
    private int n;
    /** 모든 범위를 감싸는 상자. */
    private double x0, y0, z0, x1, y1, z1;

    void changed() {
        asked = 0;
        ready = false;
    }

    boolean mayReach(Collection<Mob> mobs, Pos pos) {
        if (!ready) {
            if (mobs.size() < FEW || ++asked <= SETTLE) return true;
            gather(mobs);
        }
        double x = pos.x() + 0.5, y = pos.y() + 0.5, z = pos.z() + 0.5;
        if (x < x0 || x > x1 || y < y0 || y > y1 || z < z0 || z > z1) return false;
        for (int i = 0; i < n; i += 4) {
            double dx = x - balls[i], dy = y - balls[i + 1], dz = z - balls[i + 2];
            if (dx * dx + dy * dy + dz * dz < balls[i + 3]) return true;
        }
        return false;
    }

    private void gather(Collection<Mob> mobs) {
        n = 0;
        x0 = y0 = z0 = Double.POSITIVE_INFINITY;
        x1 = y1 = z1 = Double.NEGATIVE_INFINITY;
        for (Mob m : mobs) {
            PathNavigation own = m.navigationField(), used = m.getNavigation();   // 탈것을 조종하는 몹은 탈것 것을 쓴다
            add(own);
            if (used != own) add(used);
        }
        ready = true;
    }

    private void add(PathNavigation nav) {
        double[] b = nav == null ? null : nav.recomputeReach();
        if (b == null) return;
        if (n + 4 > balls.length) balls = java.util.Arrays.copyOf(balls, balls.length * 2);
        balls[n] = b[0];
        balls[n + 1] = b[1];
        balls[n + 2] = b[2];
        balls[n + 3] = b[3] * b[3];
        n += 4;
        double r = b[3] + 1.0;   // 상자는 거르기만 한다 — 끝자리 반올림에 걸리지 않게 넉넉히
        x0 = Math.min(x0, b[0] - r);
        y0 = Math.min(y0, b[1] - r);
        z0 = Math.min(z0, b[2] - r);
        x1 = Math.max(x1, b[0] + r);
        y1 = Math.max(y1, b[1] + r);
        z1 = Math.max(z1, b[2] + r);
    }
}
