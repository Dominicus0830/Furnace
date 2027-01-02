package org.domi.furnace.compat.nms;

import java.util.Map;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raids;

/** 습격 목록 shim 의 필드(12-23). */
public final class NmsRaids {
    private NmsRaids() {}

    /** Paper {@code Raids.raidMap}(public final): 월드의 목록이면 지금 습격들의 바꿀 수 없는 사본, 플러그인이 만든 목록이면 그 표 자체. */
    public static it.unimi.dsi.fastutil.ints.Int2ObjectMap<Raid> raidMap(Raids self) { return self.furnaceRaidMap(); }
}
