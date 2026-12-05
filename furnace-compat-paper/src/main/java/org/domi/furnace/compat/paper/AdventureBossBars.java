package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.bossbar.BossBarImplementation;
import net.kyori.adventure.bossbar.BossBarViewer;
import net.kyori.adventure.text.Component;
import org.bukkit.craftbukkit.entity.CraftPlayer;

/**
 * Adventure 보스바의 서버 쪽(Paper BossBarImplementationImpl 과 같은 규칙). Adventure 가 서비스로 찾는다 — 호환 jar 와 Adventure 가 한 로더라 보인다.
 * 처음 보여 줄 때 Furnace 보스바를 만들고 Adventure 바에 듣는 이를 단다. 마지막 사람이 숨기면 떼고 버린다. 바뀐 값은 보는 사람 모두에게 간다.
 */
public final class AdventureBossBars implements BossBarImplementation.Provider {

    @Override
    public BossBarImplementation create(BossBar bar) { return new Impl(bar); }

    public static Impl of(BossBar bar) { return BossBarImplementation.get(bar, Impl.class); }

    public static final class Impl implements BossBar.Listener, BossBarImplementation {
        private final BossBar bar;
        private org.domi.furnace.api.bossbar.BossBar vanilla;
        private final Set<CraftPlayer> players = new LinkedHashSet<>();

        Impl(BossBar bar) { this.bar = bar; }

        public synchronized void playerShow(CraftPlayer player) {
            if (vanilla == null) {
                vanilla = org.domi.furnace.api.bossbar.BossBar.of(AdventureBridge.textOrEmpty(bar.name()), bar.progress(), color(bar.color()), overlay(bar.overlay()));
                vanilla.flags(flags(bar.flags()));
                bar.addListener(this);
            }
            players.add(player);
            player.furnaceHandle().showBossBar(vanilla);
        }

        public synchronized void playerHide(CraftPlayer player) {
            if (vanilla == null) return;
            players.remove(player);
            player.furnaceHandle().hideBossBar(vanilla);
            if (players.isEmpty()) {
                bar.removeListener(this);
                vanilla = null;
            }
        }

        private synchronized org.domi.furnace.api.bossbar.BossBar live() { return vanilla; }

        @Override
        public void bossBarNameChanged(BossBar b, Component oldName, Component newName) {
            var v = live();
            if (v != null) v.name(AdventureBridge.textOrEmpty(newName));
        }

        @Override
        public void bossBarProgressChanged(BossBar b, float oldProgress, float newProgress) {
            var v = live();
            if (v != null) v.progress(newProgress);
        }

        @Override
        public void bossBarColorChanged(BossBar b, BossBar.Color oldColor, BossBar.Color newColor) {
            var v = live();
            if (v != null) v.color(color(newColor));
        }

        @Override
        public void bossBarOverlayChanged(BossBar b, BossBar.Overlay oldOverlay, BossBar.Overlay newOverlay) {
            var v = live();
            if (v != null) v.overlay(overlay(newOverlay));
        }

        @Override
        public void bossBarFlagsChanged(BossBar b, Set<BossBar.Flag> added, Set<BossBar.Flag> removed) {
            var v = live();
            if (v != null) v.flags(flags(b.flags()));
        }

        /** 지금 보는 사람(아무도 없으면 빈 묶음). */
        @Override
        public synchronized Iterable<? extends BossBarViewer> viewers() {
            if (vanilla == null) return Set.of();
            List<BossBarViewer> out = new ArrayList<>(players.size());
            out.addAll(players);
            return out;
        }
    }

    // 세 열거형은 Adventure 와 Furnace 가 같은 이름이다(바닐라 BossEvent 순서)
    static org.domi.furnace.api.bossbar.BossBar.Color color(BossBar.Color c) { return org.domi.furnace.api.bossbar.BossBar.Color.valueOf(c.name()); }

    static org.domi.furnace.api.bossbar.BossBar.Overlay overlay(BossBar.Overlay o) { return org.domi.furnace.api.bossbar.BossBar.Overlay.valueOf(o.name()); }

    static Set<org.domi.furnace.api.bossbar.BossBar.Flag> flags(Set<BossBar.Flag> in) {
        Set<org.domi.furnace.api.bossbar.BossBar.Flag> out = java.util.EnumSet.noneOf(org.domi.furnace.api.bossbar.BossBar.Flag.class);
        for (BossBar.Flag f : in) out.add(org.domi.furnace.api.bossbar.BossBar.Flag.valueOf(f.name()));
        return out;
    }
}
