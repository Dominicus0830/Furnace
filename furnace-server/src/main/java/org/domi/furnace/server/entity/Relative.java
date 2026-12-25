// 바닐라 Relative(1.21.3): 순간이동 값 가운데 지금 값에 더할 축. 와이어와 같은 비트를 그대로 정수로 들고 다닌다.
package org.domi.furnace.server.entity;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.Relative")
public final class Relative {

    public static final int X = 1, Y = 1 << 1, Z = 1 << 2, Y_ROT = 1 << 3, X_ROT = 1 << 4;
    public static final int DELTA_X = 1 << 5, DELTA_Y = 1 << 6, DELTA_Z = 1 << 7;
    /** 속도를 회전 차이만큼 돌린다. */
    public static final int ROTATE_DELTA = 1 << 8;

    public static final int ROTATION = X_ROT | Y_ROT;
    public static final int DELTA = DELTA_X | DELTA_Y | DELTA_Z | ROTATE_DELTA;
    public static final int ALL = X | Y | Z | ROTATION | DELTA;

    private Relative() {}
}
