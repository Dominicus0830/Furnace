package org.domi.furnace.compat.nms;

import org.domi.furnace.api.internal.LevelInternals;

/** 레벨에 붙은 작은 자리들의 서버 다리({@link LevelInternals}, 2026-12-23). */
public final class NmsLevels {
    private NmsLevels() {}

    public static LevelInternals bridge() { return org.domi.furnace.api.Furnace.server().internals().levels(); }
}
