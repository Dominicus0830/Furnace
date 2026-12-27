package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarFlag;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.util.CraftChatMessage;
import org.bukkit.entity.Player;

/**
 * 플러그인이 건넨 {@code ServerBossEvent} 의 Bukkit 모습(Paper {@code CraftBossBar(ServerBossEvent)} 의 몸통). 이름·색·모양은 Paper 처럼 필드에 쓰고 늘 알린다 —
 * 서버 막대의 보기({@link NmsLiveBossEvent}·{@link NmsCustomBossEvent})는 필드가 서버 값의 사본이라 쓰기 메서드로 보낸다.
 */
public final class NmsWrappedBossBar implements BossBar {

    private final ServerBossEvent handle;
    private final boolean live;

    public NmsWrappedBossBar(ServerBossEvent handle) {
        this.handle = java.util.Objects.requireNonNull(handle, "bossBattleServer");
        this.live = handle instanceof NmsLiveBossEvent || handle instanceof NmsCustomBossEvent;
    }

    public ServerBossEvent handle() { return handle; }

    private static ClientboundBossEventPacket packet(String kind, BossEvent bar) {
        return (ClientboundBossEventPacket) NmsShellCalls.invokeStatic(ClientboundBossEventPacket.class, kind,
                java.lang.invoke.MethodType.methodType(ClientboundBossEventPacket.class, BossEvent.class), bar);
    }

    @Override
    public String getTitle() { return CraftChatMessage.fromComponent(live ? handle.getName() : handle.name); }

    @Override
    public void setTitle(String title) {
        var name = CraftChatMessage.fromString(title, true)[0];
        if (live) {
            handle.setName(name);
            return;
        }
        handle.name = name;
        handle.broadcast(b -> packet("createUpdateNamePacket", b));
    }

    @Override
    public BarColor getColor() { return BarColor.valueOf((live ? handle.getColor() : handle.color).name()); }

    @Override
    public void setColor(BarColor color) {
        var c = BossEvent.BossBarColor.valueOf(color.name());
        if (live) {
            handle.setColor(c);
            return;
        }
        handle.color = c;
        handle.broadcast(b -> packet("createUpdateStylePacket", b));
    }

    @Override
    public BarStyle getStyle() {
        return switch (live ? handle.getOverlay() : handle.overlay) {
            case PROGRESS -> BarStyle.SOLID;
            case NOTCHED_6 -> BarStyle.SEGMENTED_6;
            case NOTCHED_10 -> BarStyle.SEGMENTED_10;
            case NOTCHED_12 -> BarStyle.SEGMENTED_12;
            case NOTCHED_20 -> BarStyle.SEGMENTED_20;
        };
    }

    @Override
    public void setStyle(BarStyle style) {
        var o = switch (style) {
            case SOLID -> BossEvent.BossBarOverlay.PROGRESS;
            case SEGMENTED_6 -> BossEvent.BossBarOverlay.NOTCHED_6;
            case SEGMENTED_10 -> BossEvent.BossBarOverlay.NOTCHED_10;
            case SEGMENTED_12 -> BossEvent.BossBarOverlay.NOTCHED_12;
            case SEGMENTED_20 -> BossEvent.BossBarOverlay.NOTCHED_20;
        };
        if (live) {
            handle.setOverlay(o);
            return;
        }
        handle.overlay = o;
        handle.broadcast(b -> packet("createUpdateStylePacket", b));
    }

    private void flag(BarFlag flag, boolean on) {
        if (flag == null) return;
        switch (flag) {
            case DARKEN_SKY -> handle.setDarkenScreen(on);
            case PLAY_BOSS_MUSIC -> handle.setPlayBossMusic(on);
            case CREATE_FOG -> handle.setCreateWorldFog(on);
        }
    }

    @Override
    public void addFlag(BarFlag flag) { flag(flag, true); }

    @Override
    public void removeFlag(BarFlag flag) { flag(flag, false); }

    @Override
    public boolean hasFlag(BarFlag flag) {
        if (flag == null) return false;
        return switch (flag) {
            case DARKEN_SKY -> handle.shouldDarkenScreen();
            case PLAY_BOSS_MUSIC -> handle.shouldPlayBossMusic();
            case CREATE_FOG -> handle.shouldCreateWorldFog();
        };
    }

    @Override
    public void setProgress(double progress) {
        if (!(progress >= 0.0 && progress <= 1.0)) throw new IllegalArgumentException("Progress must be between 0.0 and 1.0 (" + progress + ")");
        handle.setProgress((float) progress);
    }

    @Override
    public double getProgress() { return handle.getProgress(); }

    @Override
    public void addPlayer(Player player) {
        if (player == null) throw new IllegalArgumentException("player == null");
        if (!player.isOnline()) throw new IllegalArgumentException("player is not fully connected (wait for PlayerJoinEvent)");
        handle.addPlayer(((CraftPlayer) player).getHandle());
    }

    @Override
    public void removePlayer(Player player) {
        if (player == null) throw new IllegalArgumentException("player == null");
        handle.removePlayer(((CraftPlayer) player).getHandle());
    }

    @Override
    public void removeAll() { for (Player p : getPlayers()) removePlayer(p); }

    @Override
    public List<Player> getPlayers() {
        List<Player> out = new ArrayList<>();
        for (ServerPlayer p : handle.getPlayers()) out.add(p.getBukkitEntity());
        return java.util.Collections.unmodifiableList(out);
    }

    @Override
    public void setVisible(boolean visible) { handle.setVisible(visible); }

    @Override
    public boolean isVisible() { return handle.isVisible(); }

    @Override
    @Deprecated
    public void show() { handle.setVisible(true); }

    @Override
    @Deprecated
    public void hide() { handle.setVisible(false); }
}
