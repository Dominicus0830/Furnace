// SPDX-License-Identifier: GPL-3.0-only
// 변환기가 쓰는 com.mojang.datafixers.DataFixUtils 조각.
package org.domi.furnace.datafix.shim;

public final class DataFixUtils {
    private DataFixUtils() {}

    /** 2 를 몇 번 곱해야 v 이상이 되는가(v ≤ 1 이면 0). */
    public static int ceillog2(int v) { return v <= 1 ? 0 : Integer.SIZE - Integer.numberOfLeadingZeros(v - 1); }
}
