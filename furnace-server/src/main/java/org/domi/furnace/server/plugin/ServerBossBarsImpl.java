// ServerBossBars 구현 — 서버 CustomBossEvents(/bossbar 가 쓰는 같은 맵) 위의 얇은 껍데기. 저장·접속 복귀는 서버가 이미 한다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.bossbar.BossBar;
import org.domi.furnace.api.bossbar.ServerBossBars;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.bossbar.CustomBossEvent;
import org.domi.furnace.server.data.ResourceId;

final class ServerBossBarsImpl implements ServerBossBars {

    private final ServerCore core;
    private final PluginHost host;

    ServerBossBarsImpl(ServerCore core, PluginHost host) {
        this.core = core;
        this.host = host;
    }

    private static ResourceId id(String key) {
        Objects.requireNonNull(key, "key");
        ResourceId id = ResourceId.tryParse(key);
        if (id == null) throw new IllegalArgumentException("invalid key: " + key);
        return id;
    }

    @Override
    public Entry create(String key, Text name) {
        Objects.requireNonNull(name, "name");
        return new EntryImpl(core.customBossEvents().create(id(key), name));
    }

    @Override
    public Entry get(String key) {
        ResourceId id = ResourceId.tryParse(Objects.requireNonNull(key, "key"));
        CustomBossEvent e = id == null ? null : core.customBossEvents().get(id);
        return e == null ? null : new EntryImpl(e);
    }

    @Override
    public Collection<Entry> all() {
        List<Entry> out = new ArrayList<>();
        for (CustomBossEvent e : core.customBossEvents().events()) out.add(new EntryImpl(e));
        return out;
    }

    @Override
    public boolean remove(String key) {
        ResourceId id = ResourceId.tryParse(Objects.requireNonNull(key, "key"));
        CustomBossEvent e = id == null ? null : core.customBossEvents().get(id);
        if (e == null) return false;
        core.customBossEvents().remove(e);
        return true;
    }

    @Override
    public boolean forget(String key) {
        ResourceId id = ResourceId.tryParse(Objects.requireNonNull(key, "key"));
        CustomBossEvent e = id == null ? null : core.customBossEvents().get(id);
        if (e == null) return false;
        core.customBossEvents().forget(e);
        return true;
    }

    @Override
    public org.domi.furnace.api.nbt.NbtCompound save() { return ApiNbt.toApi(core.customBossEvents().save()); }

    @Override
    public void load(org.domi.furnace.api.nbt.NbtCompound tag) {
        core.customBossEvents().load(ApiNbt.toServer(Objects.requireNonNull(tag, "tag")));
    }

    @Override
    public void onPlayerConnect(org.domi.furnace.api.entity.Player player) { core.customBossEvents().onPlayerConnect(server(player)); }

    @Override
    public void onPlayerDisconnect(org.domi.furnace.api.entity.Player player) { core.customBossEvents().onPlayerDisconnect(server(player)); }

    private static org.domi.furnace.server.entity.Player server(org.domi.furnace.api.entity.Player p) {
        return ((PlayerHandle) Objects.requireNonNull(p, "player")).handle();
    }

    private final class EntryImpl implements Entry {
        private final CustomBossEvent e;

        EntryImpl(CustomBossEvent e) { this.e = e; }

        @Override public String key() { return e.id().toString(); }

        @Override public Text name() { return e.name(); }

        @Override public void name(Text name) { e.setName(Objects.requireNonNull(name, "name")); }

        @Override public BossBar.Color color() { return BossBar.Color.valueOf(e.color().name()); }

        @Override public void color(BossBar.Color color) { e.setColor(CustomBossEvent.Color.valueOf(color.name())); }

        @Override public BossBar.Overlay overlay() { return BossBar.Overlay.valueOf(e.overlay().name()); }

        @Override public void overlay(BossBar.Overlay overlay) { e.setOverlay(CustomBossEvent.Overlay.valueOf(overlay.name())); }

        @Override
        public boolean hasFlag(BossBar.Flag flag) {
            return switch (flag) {
                case DARKEN_SCREEN -> e.darkenScreen();
                case PLAY_BOSS_MUSIC -> e.playBossMusic();
                case CREATE_WORLD_FOG -> e.createWorldFog();
            };
        }

        @Override
        public void setFlag(BossBar.Flag flag, boolean on) {
            switch (flag) {
                case DARKEN_SCREEN -> e.setDarkenScreen(on);
                case PLAY_BOSS_MUSIC -> e.setPlayBossMusic(on);
                case CREATE_WORLD_FOG -> e.setCreateWorldFog(on);
            }
        }

        @Override public float progress() { return e.progress(); }

        @Override public void progress(float progress) { e.setProgress(progress); }

        @Override public boolean visible() { return e.isVisible(); }

        @Override public void visible(boolean visible) { e.setVisible(visible); }

        @Override
        public Collection<org.domi.furnace.api.entity.Player> players() {
            List<org.domi.furnace.api.entity.Player> out = new ArrayList<>();
            for (var p : e.players()) out.add(host.player(p));
            return out;
        }

        @Override public void addPlayer(org.domi.furnace.api.entity.Player player) { e.addPlayer(server(player)); }

        @Override public void removePlayer(org.domi.furnace.api.entity.Player player) { e.removePlayer(server(player)); }

        @Override public void removeAll() { e.removeAllPlayers(); }

        @Override public java.util.UUID uuid() { return e.uuid(); }

        @Override public int value() { return e.value(); }

        @Override public void value(int value) { e.setValue(value); }

        @Override public int max() { return e.max(); }

        @Override public void max(int max) { e.setMax(max); }

        @Override public java.util.Set<java.util.UUID> playerIds() { return e.playerIds(); }

        @Override public void hide(org.domi.furnace.api.entity.Player player) { e.onPlayerDisconnect(server(player)); }

        @Override public void addOfflinePlayer(java.util.UUID id) { e.addOfflinePlayer(Objects.requireNonNull(id, "id")); }

        @Override
        public boolean setPlayers(Collection<org.domi.furnace.api.entity.Player> players) {
            List<org.domi.furnace.server.entity.Player> wanted = new ArrayList<>();
            for (var p : players) wanted.add(server(p));
            return e.setPlayers(wanted);
        }

        @Override public Text displayName() { return e.displayName(); }
    }
}
