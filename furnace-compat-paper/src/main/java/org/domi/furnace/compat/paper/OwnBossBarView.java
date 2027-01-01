// Bukkit.createBossBar 로 만든 막대를 서버 막대와 같은 통로(LiveBossBarView)로 보인다 — CraftBossBar#getHandle 의 ServerBossEvent 가 이것을 읽고 쓴다.
// 이 막대는 region 소유가 없어 부른 스레드에서 바로 한다.
package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.bukkit.craftbukkit.boss.CraftBossBar;
import org.domi.furnace.api.bossbar.BossBar;
import org.domi.furnace.api.bossbar.LiveBossBar;
import org.domi.furnace.api.text.Text;

public final class OwnBossBarView extends LiveBossBarView {

    private final LiveBossBar live;

    public OwnBossBarView(CraftBossBar bar) { this.live = new Own(bar); }

    @Override
    protected <T> T read(java.util.function.Function<LiveBossBar, T> op) { return op.apply(live); }

    @Override
    protected void write(java.util.function.Consumer<LiveBossBar> op, String what) { op.accept(live); }

    private record Own(CraftBossBar own) implements LiveBossBar {

        private BossBar handle() { return own.furnaceHandle(); }

        @Override public UUID barId() { return handle().uuid(); }

        @Override
        public Bar bar() {
            List<UUID> players = new ArrayList<>();
            for (var p : own.getPlayers()) players.add(p.getUniqueId());
            BossBar h = handle();
            return new Bar(h.name(), h.progress(), h.color(), h.overlay(), h.flags(), own.isVisible(), players);
        }

        @Override public void barName(Text name) { handle().name(name); }

        @Override public void barProgress(float progress) { handle().progress(progress); }

        @Override public void barStyle(BossBar.Color color, BossBar.Overlay overlay) { handle().color(color).overlay(overlay); }

        @Override public void barFlags(Set<BossBar.Flag> flags) { handle().flags(flags); }

        @Override public void barVisible(boolean visible) { own.setVisible(visible); }

        @Override
        public void addBarPlayer(UUID player) {
            var p = org.bukkit.Bukkit.getPlayer(player);
            if (p != null) own.addPlayer(p);
        }

        @Override
        public void removeBarPlayer(UUID player) {
            for (var p : own.getPlayers()) if (p.getUniqueId().equals(player)) own.removePlayer(p);
        }

        @Override public void clearBarPlayers() { own.removeAll(); }
    }
}
