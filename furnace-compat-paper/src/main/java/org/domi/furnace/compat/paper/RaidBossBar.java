// 습격 보스바(Paper CraftRaid#getBossBar 의 CraftBossBar(raidEvent))의 Bukkit 모습 — 읽고 쓰기가 모두 그 습격의 막대에 닿는다.
// 읽기는 습격을 든 region 스레드에서만(아니면 ThreadOwnershipException), 쓰기는 소유 스레드가 아니면 예약한다.
package org.domi.furnace.compat.paper;

import org.domi.furnace.api.bossbar.LiveBossBar;

public final class RaidBossBar extends LiveBossBarView {

    private final RaidRef ref;

    public RaidBossBar(RaidRef ref) { this.ref = ref; }

    @Override
    protected <T> T read(java.util.function.Function<LiveBossBar, T> op) {
        return ref.read(op::apply, i -> { throw new IllegalStateException("raid " + i.id() + " is no longer loaded"); });
    }

    @Override
    protected void write(java.util.function.Consumer<LiveBossBar> op, String what) { ref.write(op::accept, what); }
}
