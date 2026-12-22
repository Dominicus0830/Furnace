// 플러그인 틱 구역(API TickZones)의 한 차원 몫 불변 사본. 플러그인 쪽(TickZonesImpl)이 바꿀 때마다 새로 만들어 World 에 걸고,
// region 틱이 머리에서 한 번 읽는다(volatile 읽기 하나 — 잠금 없음). 아무것도 바꾸지 않는 구역은 넣지 않아, 효과가 없으면 EMPTY 다.
package org.domi.furnace.server.world;

import java.util.List;

public final class TickZoneSet {

    /** {@code TickZone#step} 한 번의 표. region 마다 이 표로 남은 틱을 센다(객체 동일성으로 구별). */
    public static final class Step {
        final int ticks;
        final long issuedAt;

        public Step(int ticks, long issuedAt) {
            this.ticks = ticks;
            this.issuedAt = issuedAt;
        }

        /** 이 표를 처음 보는 region 이 진행할 틱 수 — 나온 지 오래면(나중에 갈라진 region) 0. */
        int firstSeen(long gameTime) { return gameTime > issuedAt + ticks + 20 ? 0 : ticks; }
    }

    /** 구역 하나(청크 사각형, 양 끝 포함). speed·activation 이 음수면 서버 값을 따른다. step 은 진행 중인 표(없으면 null). */
    public record Zone(int minX, int minZ, int maxX, int maxZ, boolean frozen, int speed, int activation, Step step) {
        boolean covers(int cx, int cz) { return cx >= minX && cx <= maxX && cz >= minZ && cz <= maxZ; }
    }

    public static final TickZoneSet EMPTY = new TickZoneSet(new Zone[0]);

    /** 만든 차례. */
    private final Zone[] zones;
    private final boolean anyFrozen;
    private final boolean anyStep;
    private final int maxActivation;

    private TickZoneSet(Zone[] zones) {
        this.zones = zones;
        boolean f = false, st = false;
        int a = -1;
        for (Zone z : zones) {
            f |= z.frozen;
            st |= z.frozen && z.step != null;
            a = Math.max(a, z.activation);
        }
        this.anyFrozen = f;
        this.anyStep = st;
        this.maxActivation = a;
    }

    /** 효과 있는 구역만 남겨 만든다(만든 차례 그대로). */
    public static TickZoneSet of(List<Zone> zones) {
        Zone[] kept = zones.stream().filter(z -> z.frozen || z.speed >= 0 || z.activation >= 0).toArray(Zone[]::new);
        return kept.length == 0 ? EMPTY : new TickZoneSet(kept);
    }

    /** 진행 중인 표가 있는가. */
    public boolean anyStep() { return anyStep; }

    /**
     * 이 region 의 이번 틱 모습: 진행할 틱이 남은 얼린 구역은 안 언 것으로. left 는 그 region 이 표마다 남긴 틱 수(여기서 하나 쓴다).
     */
    TickZoneSet thaw(java.util.Map<Step, Integer> left, long gameTime) {
        left.keySet().removeIf(s -> !has(s));
        Zone[] out = zones.clone();
        for (int i = 0; i < out.length; i++) {
            Zone z = out[i];
            if (!z.frozen || z.step == null) continue;
            int n = left.computeIfAbsent(z.step, s -> s.firstSeen(gameTime));
            if (n <= 0) continue;
            left.put(z.step, n - 1);
            out[i] = new Zone(z.minX, z.minZ, z.maxX, z.maxZ, false, z.speed, z.activation, z.step);
        }
        return new TickZoneSet(out);
    }

    private boolean has(Step s) {
        for (Zone z : zones) if (z.step == s) return true;
        return false;
    }

    /** 활성 범위를 정한 구역이 있는가. */
    public boolean anyActivation() { return maxActivation >= 0; }

    /** 구역들이 정한 활성 범위의 최댓값(없으면 -1). */
    public int maxActivationRange() { return maxActivation; }

    /** 그 청크의 활성 범위 — 덮는 구역 중 나중에 만든 것의 값, 없으면 -1(설정). */
    public int activationRangeAt(int cx, int cz) {
        for (int i = zones.length - 1; i >= 0; i--) {
            Zone z = zones[i];
            if (z.activation >= 0 && z.covers(cx, cz)) return z.activation;
        }
        return -1;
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
