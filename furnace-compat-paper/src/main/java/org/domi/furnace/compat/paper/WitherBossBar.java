// 위더 보스바(Paper CraftWither#getBossBar 의 CraftBossBar(bossEvent))의 Bukkit 모습 — 읽고 쓰기가 모두 그 위더의 막대에 닿는다.
// 읽기는 위더를 든 region 스레드에서만, 쓰기는 소유 스레드가 아니면 예약한다. 위더가 사라진 뒤에는 마지막으로 본 모습을 읽는다(쓰기는 무시).
package org.domi.furnace.compat.paper;

import java.util.Set;
import java.util.UUID;
import org.domi.furnace.api.bossbar.BossBar;
import org.domi.furnace.api.bossbar.LiveBossBar;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.api.text.Text;

public final class WitherBossBar extends LiveBossBarView {

    private final Entity handle;
    private volatile LiveBossBar.Bar last;

    public WitherBossBar(Entity handle) { this.handle = handle; }

    @Override
    protected <T> T read(java.util.function.Function<LiveBossBar, T> op) {
        LiveBossBar live = EntityStates.read(handle, MobState.class, MobState::witherBossBar, null, "Wither#getBossBar");
        if (live == null) return op.apply(new Gone(last != null ? last : new LiveBossBar.Bar(Text.empty(), 1f, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS,
                Set.of(BossBar.Flag.DARKEN_SCREEN), true, java.util.List.of())));
        last = live.bar();
        return op.apply(live);
    }

    @Override
    protected void write(java.util.function.Consumer<LiveBossBar> op, String what) {
        EntityStates.write(handle, MobState.class, s -> op.accept(s.witherBossBar()), what);
    }

    /** 사라진 위더: 마지막 모습만 읽고 고치기는 버린다. */
    private record Gone(LiveBossBar.Bar bar) implements LiveBossBar {
        @Override public void barName(Text name) {}
        @Override public void barProgress(float progress) {}
        @Override public void barStyle(BossBar.Color color, BossBar.Overlay overlay) {}
        @Override public void barFlags(Set<BossBar.Flag> flags) {}
        @Override public void barVisible(boolean visible) {}
        @Override public void addBarPlayer(UUID player) {}
        @Override public void removeBarPlayer(UUID player) {}
        @Override public void clearBarPlayers() {}
    }
}
