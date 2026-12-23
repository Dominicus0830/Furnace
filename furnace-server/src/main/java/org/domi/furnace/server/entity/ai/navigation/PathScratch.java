// 길 하나를 찾는 동안 쓰는 표: 노드(해시 → Node), 칸마다의 종류와 바닥 높이, 몸 상자 충돌. 상자 객체 없는 열린 주소 해시라 노드 해시가 몰려도(바닐라
// createHash 는 아래 비트가 y·z 뿐) 트리로 바뀌지 않는다. 몹마다 들고 있지 않고 스레드마다 하나를 돌려 쓴다.
package org.domi.furnace.server.entity.ai.navigation;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.domi.furnace.server.entity.AABB;

final class PathScratch {
    private static final ThreadLocal<PathScratch> SPARE = new ThreadLocal<>();
    /** 이보다 커진 표는 돌려주지 않고 버린다(드물게 아주 큰 탐색 하나가 스레드마다 메모리를 붙잡지 않게). */
    private static final int KEEP_CAPACITY = 1 << 14;

    private int[] nodeKeys = new int[256];
    private Node[] nodes = new Node[256];
    private int nodeCount;

    private long[] cellKeys = new long[1024];
    private boolean[] cellUsed = new boolean[1024];
    private PathType[] types = new PathType[1024];
    /** NaN = 아직 모름. */
    private double[] floors = new double[1024];
    private int cellCount;

    final Map<AABB, Boolean> collisions = new HashMap<>();

    static PathScratch take() {
        PathScratch s = SPARE.get();
        if (s == null) return new PathScratch();
        SPARE.remove();   // 길찾기 도중 다른 길찾기(플러그인 훅)가 시작되면 새 것을 받는다
        return s;
    }

    void release() {
        if (nodes.length > KEEP_CAPACITY || cellKeys.length > KEEP_CAPACITY) return;
        clearNodes();
        clearCells();
        SPARE.set(this);
    }

    void clearNodes() {
        if (nodeCount > 0) Arrays.fill(nodes, null);
        nodeCount = 0;
    }

    private void clearCells() {
        if (cellCount > 0) {
            Arrays.fill(cellUsed, false);
            Arrays.fill(types, null);
        }
        cellCount = 0;
        collisions.clear();
    }

    /** 바닐라처럼 해시가 같으면 같은 노드다(좌표가 달라도 — 먼저 만든 것이 나온다). */
    Node node(int x, int y, int z) {
        int key = Node.createHash(x, y, z);
        int m = nodes.length - 1, i = mix(key) & m;
        for (Node n; (n = nodes[i]) != null; i = i + 1 & m) if (nodeKeys[i] == key) return n;
        if ((nodeCount + 1) * 2 > nodes.length) {
            growNodes();
            m = nodes.length - 1;
            for (i = mix(key) & m; nodes[i] != null; i = i + 1 & m) { }
        }
        nodeCount++;
        nodeKeys[i] = key;
        return nodes[i] = new Node(x, y, z);
    }

    private void growNodes() {
        int[] k = nodeKeys;
        Node[] v = nodes;
        nodeKeys = new int[k.length * 2];
        nodes = new Node[k.length * 2];
        int m = nodes.length - 1;
        for (int j = 0; j < v.length; j++) {
            if (v[j] == null) continue;
            int i = mix(k[j]) & m;
            while (nodes[i] != null) i = i + 1 & m;
            nodeKeys[i] = k[j];
            nodes[i] = v[j];
        }
    }

    /** 칸의 자리 번호(없으면 만든다). 다음 cell 을 부르기 전까지만 맞다. */
    int cell(long key) {
        int m = cellKeys.length - 1, i = mix(key) & m;
        for (; cellUsed[i]; i = i + 1 & m) if (cellKeys[i] == key) return i;
        if ((cellCount + 1) * 2 > cellKeys.length) {
            growCells();
            m = cellKeys.length - 1;
            for (i = mix(key) & m; cellUsed[i]; i = i + 1 & m) { }
        }
        cellCount++;
        cellUsed[i] = true;
        cellKeys[i] = key;
        floors[i] = Double.NaN;
        return i;
    }

    private void growCells() {
        long[] k = cellKeys;
        boolean[] u = cellUsed;
        PathType[] t = types;
        double[] f = floors;
        int cap = k.length * 2, m = cap - 1;
        cellKeys = new long[cap];
        cellUsed = new boolean[cap];
        types = new PathType[cap];
        floors = new double[cap];
        for (int j = 0; j < u.length; j++) {
            if (!u[j]) continue;
            int i = mix(k[j]) & m;
            while (cellUsed[i]) i = i + 1 & m;
            cellUsed[i] = true;
            cellKeys[i] = k[j];
            types[i] = t[j];
            floors[i] = f[j];
        }
    }

    PathType type(int cell) { return types[cell]; }

    void type(int cell, PathType t) { types[cell] = t; }

    double floor(int cell) { return floors[cell]; }

    void floor(int cell, double f) { floors[cell] = f; }

    private static int mix(int k) {
        int h = k * 0x9E3779B9;
        return h ^ h >>> 16;
    }

    private static int mix(long k) {
        long h = k * 0x9E3779B97F4A7C15L;
        return (int) (h ^ h >>> 32);
    }
}
