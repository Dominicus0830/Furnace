// 바닐라 BlockLightEngine: 발광 블록에서 퍼지는 빛. 이웃 = 자기 값 − max(1, 이웃의 빛 막는 정도), 면이 가리면 못 지나간다.
package org.domi.furnace.server.light;

import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.level.lighting.BlockLightEngine")
public final class BlockLightEngine extends LightEngine {

    public BlockLightEngine(LightWorld world) { super(world); }

    @Override protected byte[] layer(ChunkLight cl, int section) { return cl.block(section); }

    @Override protected byte[] writableLayer(ChunkLight cl, int section) { return cl.writableBlock(section); }

    @Override protected boolean isSky() { return false; }

    private int emission(ChunkLight cl, int x, int y, int z, int state) {
        if (!cl.lightEnabled) return 0;
        return Math.max(0, Math.max(LightTables.lightEmission(state), world.extraEmission(x, y, z)));
    }

    @Override
    protected void checkNode(long pos) {
        int x = px(pos), y = py(pos), z = pz(pos);
        if (y < lightMinY || y >= lightMaxY) return;
        ChunkLight cl = world.light(x >> 4, z >> 4);
        if (cl == null) return;
        int state = world.state(x, y, z);
        int em = emission(cl, x, y, z, state);
        int stored = ChunkLight.get(cl.block(cl.sectionIndex(y)), x, y, z);
        if (em < stored) {
            setLevel(cl, x, y, z, 0);
            enqueueDecrease(pos, decreaseAllDirections(stored));
        } else {
            enqueueDecrease(pos, CHECK_NODE);
        }
        if (em > 0) enqueueIncrease(pos, increaseLightFromEmission(em, LightTables.isEmptyShape(state)));
    }

    @Override
    protected void propagateDecrease(long pos, long flags) {
        int lvl = fromLevel(flags);
        int x = px(pos), y = py(pos), z = pz(pos), cx = x >> 4, cz = z >> 4;
        ChunkLight home = world.light(cx, cz);
        for (int dir = 0; dir < 6; dir++) {
            if (!shouldPropagateInDirection(flags, dir)) continue;
            int nx = x + DX[dir], ny = y + DY[dir], nz = z + DZ[dir];
            if (ny < lightMinY || ny >= lightMaxY) continue;
            ChunkLight cl = lightNear(home, cx, cz, nx, nz);
            if (cl == null) {
                world.decreaseBlocked(nx, ny, nz);
                continue;
            }
            int nl = ChunkLight.get(cl.block(cl.sectionIndex(ny)), nx, ny, nz);
            if (nl == 0) continue;
            long np = pack(nx, ny, nz);
            if (nl <= lvl - 1) {
                int ns = world.state(nx, ny, nz);
                int em = emission(cl, nx, ny, nz, ns);
                setLevel(cl, nx, ny, nz, 0);
                if (em < nl) enqueueDecrease(np, decreaseSkipOneDirection(nl, dir ^ 1));
                if (em > 0) enqueueIncrease(np, increaseLightFromEmission(em, LightTables.isEmptyShape(ns)));
            } else {
                enqueueIncrease(np, increaseOnlyOneDirection(nl, false, dir ^ 1));
            }
        }
    }

    /**
     * propagateLightSources: 그 청크의 발광 블록을 모두 증가 대기열에 넣는다. 바닐라 findBlockLightSources 처럼 팔레트에 발광 상태가
     * 없는 구역은 칸을 훑지 않는다(넣는 항목과 순서는 그대로 — 그런 구역에서는 원래 아무것도 넣지 않는다).
     */
    public void propagateLightSources(int cx, int cz) {
        int minY = world.minY(), maxY = world.maxY();
        for (int y = minY; y < maxY; y++) {
            if ((y & 15) == 0 && y + 16 <= maxY && !world.sectionMayEmit(cx, y >> 4, cz)) {
                y += 15;   // 구역 하나를 건너뛴다(for 의 y++ 가 다음 구역 맨 아래로)
                continue;
            }
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int s = world.state(cx * 16 + x, y, cz * 16 + z);
                    int e = LightTables.lightEmission(s);
                    if (e > 0) enqueueIncrease(pack(cx * 16 + x, y, cz * 16 + z), increaseLightFromEmission(e, LightTables.isEmptyShape(s)));
                }
            }
        }
    }

}
