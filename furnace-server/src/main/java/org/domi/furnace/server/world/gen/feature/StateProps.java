// 상태 번호 → axis·waterlogged 만 바꾼 상태 번호. 나무·정동석이 블록을 놓을 때마다 묻기 때문에 처음 물은 것을 표에 적어 둔다.
package org.domi.furnace.server.world.gen.feature;

import org.domi.furnace.server.world.BlockRegistry;

public final class StateProps {

    private static final String[] AXES = {"x", "y", "z"};
    private static final int WET = 3, DRY = 4;

    private final BlockRegistry registry;
    /** [무엇으로][상태] = 바꾼 상태 + 1(0 은 아직 안 물음). 같은 값만 적히므로 여러 스레드가 함께 채워도 된다. */
    private final int[][] tables = new int[5][];

    public StateProps(BlockRegistry registry) { this.registry = registry; }

    /** BlockState.trySetValue(AXIS, 0=x 1=y 2=z) — axis 가 없는 블록은 그대로. */
    public int withAxis(int state, int axis) { return changed(axis, state, "axis", AXES[axis]); }

    /** hasProperty(WATERLOGGED) 면 바꾸고, 없으면 그대로. */
    public int withWaterlogged(int state, boolean wet) { return changed(wet ? WET : DRY, state, "waterlogged", Boolean.toString(wet)); }

    private int changed(int table, int state, String property, String value) {
        int[] t = tables[table];
        if (t == null) tables[table] = t = new int[registry.totalStateCount()];
        int r = t[state];
        if (r == 0) {
            int s = BlockStates.trySetValue(registry, state, property, value);
            t[state] = r = (s < 0 ? state : s) + 1;
        }
        return r - 1;
    }
}
