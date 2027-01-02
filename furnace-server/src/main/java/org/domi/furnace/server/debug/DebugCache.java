// 디버그 값의 출처 하나(엔티티·블록 엔티티·청크)가 마지막으로 보낸 값(바닐라 TrackingDebugSynchronizer.ValueSource.lastSyncedValue).
// 출처 객체에 붙어 있어 region 이 나뉘고 합쳐져도 따라간다. 구독자가 있을 때만 생긴다.
package org.domi.furnace.server.debug;

import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.util.debug.TrackingDebugSynchronizer$ValueSource")
public final class DebugCache {
    public final int epoch;
    public final DebugValues.Value[] last = new DebugValues.Value[DebugKind.COUNT];

    private DebugCache(int epoch) { this.epoch = epoch; }

    /** 지금 세대의 것(낡았거나 없으면 새로). */
    public static DebugCache of(DebugCache old, int epoch) { return old != null && old.epoch == epoch ? old : new DebugCache(epoch); }
}
