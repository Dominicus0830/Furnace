// 멀리 뛰기 후보: 몹 둘레 상자의 칸(가운데 빼고)을 거리 제곱 가중으로 하나씩 뽑아 없앤다. 바닐라는 목록을 뽑을 때마다 두 번 훑는다(후보 약 1,300개를 한 틱에
// 다 뽑기도 해서 백만 번이 넘는다). 여기서는 가중치 누적합 나무로 같은 난수에서 같은 칸을 고른다. 칸 번호는 바닐라가 목록에 넣는 차례(z, y, x)다.
package org.domi.furnace.server.entity.ai.behavior;

import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;

public final class JumpCandidates {
    private final Pos center;
    private final int width, height, side;
    /** 남은 가중치의 누적합 나무(1 부터). */
    private final int[] tree;
    private int total, left;

    /** 후보가 없는 것. */
    public JumpCandidates() {
        center = Pos.ZERO;
        width = height = side = 0;
        tree = new int[1];
    }

    public JumpCandidates(Pos center, int width, int height) {
        this.center = center;
        this.width = width;
        this.height = height;
        this.side = width * 2 + 1;
        int n = side * side * (height * 2 + 1);
        tree = new int[n + 1];
        for (int i = 0; i < n; i++) {
            int w = weight(i);
            total += w;
            if (w > 0) left++;
            tree[i + 1] += w;
            int up = i + 1 + (i + 1 & -(i + 1));
            if (up <= n) tree[up] += tree[i + 1];
        }
    }

    private int dx(int i) { return i % side - width; }

    private int dy(int i) { return i / side % (height * 2 + 1) - height; }

    private int dz(int i) { return i / side / (height * 2 + 1) - width; }

    /** 거리 제곱. 가운데 칸만 0 이라 뽑히지 않는다. */
    private int weight(int i) {
        int dx = dx(i), dy = dy(i), dz = dz(i);
        return dx * dx + dy * dy + dz * dz;
    }

    public boolean isEmpty() { return left == 0; }

    /** WeightedRandom.getRandomItem 뒤 목록에서 빼기: nextInt(남은 합) 이 떨어지는 첫 칸. 비었으면 null. */
    public Pos take(RandomSource random) {
        if (left == 0) return null;
        int roll = random.nextInt(total), i = 0;
        for (int step = Integer.highestOneBit(tree.length - 1); step > 0; step >>= 1) {   // 앞 합이 roll 이하인 가장 긴 앞부분
            if (i + step < tree.length && tree[i + step] <= roll) {
                i += step;
                roll -= tree[i];
            }
        }
        int w = weight(i);
        total -= w;
        left--;
        for (int k = i + 1; k < tree.length; k += k & -k) tree[k] -= w;
        return center.offset(dx(i), dy(i), dz(i));
    }
}
