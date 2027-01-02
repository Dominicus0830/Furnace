// 디버그 구독 종류(바닐라 DebugSubscriptions). 선언 순서가 곧 debug_subscription 레지스트리 번호다(DebugKindTest 가 대조).
package org.domi.furnace.server.debug;

import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.util.debug.DebugSubscription", "net.minecraft.util.debug.DebugSubscriptions"})
public enum DebugKind {
    DEDICATED_SERVER_TICK_TIME, BEES, BRAINS, BREEZES, GOAL_SELECTORS, ENTITY_PATHS, ENTITY_BLOCK_INTERSECTIONS, BEE_HIVES, POIS,
    REDSTONE_WIRE_ORIENTATIONS, VILLAGE_SECTIONS, RAIDS, STRUCTURES, GAME_EVENT_LISTENERS, NEIGHBOR_UPDATES, GAME_EVENTS;

    public static final int COUNT = values().length;

    public int bit() { return 1 << ordinal(); }

    /** 레지스트리 이름(네임스페이스 없이). */
    public String path() { return name().toLowerCase(java.util.Locale.ROOT); }
}
