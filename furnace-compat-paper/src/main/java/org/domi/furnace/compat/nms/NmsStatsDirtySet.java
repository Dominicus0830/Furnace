package org.domi.furnace.compat.nms;

import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.stats.Stat;
import org.domi.furnace.compat.CompatInternals;

/**
 * NMS {@code ServerStatsCounter.dirty}(클라이언트에 아직 안 보낸 통계 집합)의 서버 보기(12-21): 서버 통계 {@code PlayerStats} 의 바뀐 표시를 비춘다.
 * 훑기는 그때그때 사본이다. 접속하지 않은 플레이어는 늘 비어 있고 더하기는 무시된다(서버가 접속 중인 통계만 클라이언트로 보낸다).
 * <p>Paper 와 다른 점: 하나씩 빼기·조건 제거는 없다(비우기뿐 — 서버는 보낼 때 한꺼번에 비운다).
 */
public final class NmsStatsDirtySet extends AbstractSet<Stat<?>> {

    private final UUID owner;

    public NmsStatsDirtySet(UUID owner) { this.owner = java.util.Objects.requireNonNull(owner, "owner"); }

    private List<Stat<?>> snapshot() {
        List<Stat<?>> out = new ArrayList<>();
        for (String name : CompatInternals.get().stats().dirty(owner)) {
            Stat<?> stat = NmsStatsMap.statOf(name);
            if (stat != null) out.add(stat);
        }
        return out;
    }

    @Override
    public Iterator<Stat<?>> iterator() { return java.util.Collections.unmodifiableList(snapshot()).iterator(); }

    @Override
    public int size() { return CompatInternals.get().stats().dirty(owner).size(); }

    @Override
    public boolean contains(Object o) { return o instanceof Stat<?> stat && CompatInternals.get().stats().dirty(owner).contains(NmsStatsMap.serverName(stat)); }

    @Override
    public boolean add(Stat<?> stat) {
        String name = NmsStatsMap.serverName(stat);
        boolean had = CompatInternals.get().stats().dirty(owner).contains(name);
        if (!had) CompatInternals.get().stats().markDirty(owner, name);
        return !had && CompatInternals.get().stats().dirty(owner).contains(name);
    }

    @Override
    public void clear() { CompatInternals.get().stats().clearDirty(owner); }
}
