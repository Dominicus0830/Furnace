// 서버 ServerBossEvent 의 API 접근 객체(LiveBossBar) — 위더(MobState.witherBossBar) 등. 소유 스레드에서 막대를 그대로 읽고 고친다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.domi.furnace.api.bossbar.BossBar;
import org.domi.furnace.api.bossbar.LiveBossBar;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.bossbar.ServerBossEvent;
import org.domi.furnace.server.entity.Player;

final class ServerBossBarAccess implements LiveBossBar {

    private final ServerBossEvent bar;
    private final ChunkLevel level;

    ServerBossBarAccess(ServerBossEvent bar, ChunkLevel level) {
        this.bar = bar;
        this.level = level;
    }

    @Override public UUID barId() { return bar.id(); }

    @Override
    public Bar bar() {
        Set<BossBar.Flag> flags = EnumSet.noneOf(BossBar.Flag.class);
        for (BossBar.Flag f : BossBar.Flag.values()) if ((bar.flags() & 1 << f.ordinal()) != 0) flags.add(f);
        List<UUID> players = new ArrayList<>();
        for (Player p : bar.players()) players.add(p.uuid());
        return new Bar(bar.name(), bar.progress(), BossBar.Color.values()[bar.color()], BossBar.Overlay.values()[bar.overlay()], flags, bar.isVisible(), players);
    }

    @Override public void barName(Text name) { bar.setName(java.util.Objects.requireNonNull(name, "name")); }
    @Override public void barProgress(float progress) { bar.setProgress(progress); }
    @Override public void barStyle(BossBar.Color color, BossBar.Overlay overlay) { bar.setStyle(color.ordinal(), overlay.ordinal()); }

    @Override
    public void barFlags(Set<BossBar.Flag> flags) {
        int bits = 0;
        for (BossBar.Flag f : flags) bits |= 1 << f.ordinal();
        bar.setFlags(bits);
    }

    @Override public void barVisible(boolean visible) { bar.setVisible(visible); }

    @Override
    public void addBarPlayer(UUID player) {
        Player[] found = {null};
        level.forEachPlayer(p -> { if (p.uuid().equals(player)) found[0] = p; });
        if (found[0] != null) bar.addPlayer(found[0]);
    }

    @Override
    public void removeBarPlayer(UUID player) {
        for (Player p : new ArrayList<>(bar.players())) if (p.uuid().equals(player)) bar.removePlayer(p);
    }

    @Override public void clearBarPlayers() { bar.removeAllPlayers(); }
}
