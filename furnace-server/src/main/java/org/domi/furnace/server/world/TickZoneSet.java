// 플러그인 틱 구역(API TickZones)의 한 차원 몫 불변 사본. 플러그인 쪽(TickZonesImpl)이 바꿀 때마다 새로 만들어 World 에 걸고,
// region 틱이 머리에서 한 번 읽는다(volatile 읽기 하나 — 잠금 없음). 아무것도 바꾸지 않는 구역은 넣지 않아, 효과가 없으면 EMPTY 다.
package org.domi.furnace.server.world;

import java.util.List;

public final class TickZoneSet {

    /** 구역 하나(청크 사각형, 양 끝 포함). speed 가 음수면 게임 규칙을 따른다. */
    public record Zone(int minX, int minZ, int maxX, int maxZ, boolean frozen, int speed) {}

    public static final TickZoneSet EMPTY = new TickZoneSet(new Zone[0]);

    /** 만든 차례. */
    private final Zone[] zones;
    private final boolean anyFrozen;

    private TickZoneSet(Zone[] zones) {
        this.zones = zones;
        boolean f = false;
        for (Zone z : zones) f |= z.frozen;
        this.anyFrozen = f;
    }

    /** 효과 있는 구역만 남겨 만든다(만든 차례 그대로). */
    public static TickZoneSet of(List<Zone> zones) {
        Zone[] kept = zones.stream().filter(z -> z.frozen || z.speed >= 0).toArray(Zone[]::new);
        return kept.length == 0 ? EMPTY : new TickZoneSet(kept);
    }

    public boolean isEmpty() { return zones.length == 0; }

    /** 얼린 구역이 하나라도 있는가. */
    public boolean anyFrozen() { return anyFrozen; }

    /** 그 청크가 얼린 구역 안인가. */
    public boolean frozenAt(int cx, int cz) {
        if (!anyFrozen) return false;
        for (Zone z : zones) {
            if (z.frozen && cx >= z.minX && cx <= z.maxX && cz >= z.minZ && cz <= z.maxZ) return true;
        }
        return false;
    }

    /** 청크 키(x << 32 | z)판. */
    public boolean frozenAt(long key) { return frozenAt((int) (key >> 32), (int) key); }

    /** 그 청크의 무작위 틱 속도 — 덮는 구역 중 나중에 만든 것의 값, 없으면 gameRule. */
    public int randomTickSpeedAt(int cx, int cz, int gameRule) {
        for (int i = zones.length - 1; i >= 0; i--) {
            Zone z = zones[i];
            if (z.speed >= 0 && cx >= z.minX && cx <= z.maxX && cz >= z.minZ && cz <= z.maxZ) return z.speed;
        }
        return gameRule;
    }
}
