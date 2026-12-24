// SPDX-License-Identifier: GPL-3.0-only
// 변환기가 쓰는 net.minecraft.util.Mth 조각.
package org.domi.furnace.datafix.shim;

public final class Mth {
    private Mth() {}

    public static int clamp(int v, int min, int max) { return Math.min(Math.max(v, min), max); }

    public static int floor(float v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }

    public static int floor(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }

    public static boolean isPowerOfTwo(int v) { return v != 0 && (v & (v - 1)) == 0; }
}
