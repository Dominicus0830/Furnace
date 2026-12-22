// 플레이어 통계 다리 구현: 접속한 플레이어는 그 사람 통계(PlayerStats), 아니면 world/stats/<uuid>.json 을 읽고(쓰면 바로 저장) 고친다.
package org.domi.furnace.server.plugin;

import java.util.UUID;
import org.domi.furnace.api.internal.StatsInternals;
import org.domi.furnace.server.stats.PlayerStats;

final class StatsInternalsImpl implements StatsInternals {

    private final PluginHost host;

    StatsInternalsImpl(PluginHost host) { this.host = host; }

    @Override
    public boolean valid(String stat) { return PlayerStats.isValid(PlayerStats.parse(stat)); }

    @Override
    public int get(UUID player, String stat) {
        PlayerStats live = live(player);
        if (live != null) return live.get(stat);
        PlayerStats file = offline(player);
        return file == null ? 0 : file.get(stat);
    }

    @Override
    public void set(UUID player, String stat, int value) {
        var p = host.core().playerByUuid(player);
        if (p != null && p.stats() != null) {
            p.setStatFromApi(stat, value);
            return;
        }
        PlayerStats file = offline(player);   // Paper CraftOfflinePlayer: 고치고 바로 저장
        if (file == null) return;
        file.set(stat, value);
        file.save();
    }

    @Override
    public void setValue(UUID player, String stat, int value) {
        PlayerStats live = live(player);
        if (live != null) live.set(stat, value);
        else set(player, stat, value);
    }

    @Override
    public java.util.Map<String, Integer> all(UUID player) {
        PlayerStats live = live(player);
        if (live != null) return live.all();
        PlayerStats file = offline(player);
        return file == null ? java.util.Map.of() : file.all();
    }

    @Override
    public java.util.List<String> dirty(UUID player) {
        PlayerStats live = live(player);
        return live == null ? java.util.List.of() : live.dirtyNames();
    }

    @Override
    public void markDirty(UUID player, String stat) {
        PlayerStats live = live(player);
        if (live != null) live.markDirty(stat);
    }

    @Override
    public void clearDirty(UUID player) {
        PlayerStats live = live(player);
        if (live != null) live.clearDirty();
    }

    @Override
    public java.nio.file.Path file(UUID player) {
        var dir = host.core().world().worldDir();
        return dir == null ? null : dir.resolve("stats").resolve(player + ".json");
    }

    private PlayerStats live(UUID player) {
        var p = host.core().playerByUuid(player);
        return p != null ? p.stats() : null;
    }

    /** 저장 폴더가 없는 서버(시험)는 null. */
    private PlayerStats offline(UUID player) {
        var dir = host.core().world().worldDir();
        return dir == null ? null : new PlayerStats(dir, player);
    }
}
