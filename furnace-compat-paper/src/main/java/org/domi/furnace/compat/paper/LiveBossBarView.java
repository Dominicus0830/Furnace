// 서버가 가진 보스바(습격·위더·엔더 드래곤 싸움 — Paper CraftBossBar(ServerBossEvent))의 Bukkit 모습. 읽고 쓰기가 모두 그 막대에 닿는다.
// 어떻게 소유 스레드에 닿는지(읽기·쓰기)는 하위 클래스가 정한다.
package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarFlag;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.domi.furnace.api.bossbar.BossBar.Color;
import org.domi.furnace.api.bossbar.BossBar.Flag;
import org.domi.furnace.api.bossbar.BossBar.Overlay;
import org.domi.furnace.api.bossbar.LiveBossBar;

public abstract class LiveBossBarView extends org.bukkit.craftbukkit.boss.CraftBossBar {

    private net.minecraft.server.level.ServerBossEvent nms;

    protected LiveBossBarView() { super("", BarColor.WHITE, BarStyle.SOLID); }   // 모든 멤버를 서버 막대로 덮어쓴다(밑의 Furnace 막대는 안 쓴다)

    /** Paper getHandle: 이 막대를 비추는 NMS 보스바. */
    @Override
    public synchronized net.minecraft.server.level.ServerBossEvent getHandle() {
        if (nms == null) nms = org.domi.furnace.compat.nms.NmsLiveBossEvent.of(this);
        return nms;
    }

    /** 소유 스레드에서 막대를 읽는다. */
    protected abstract <T> T read(java.util.function.Function<LiveBossBar, T> op);

    /** 막대를 고친다(소유 스레드가 아니면 예약 — 하위 클래스 몫). */
    protected abstract void write(java.util.function.Consumer<LiveBossBar> op, String what);

    /** 호환 모듈 전용 — NMS 쪽 보기(NmsLiveBossEvent)가 같은 통로를 쓴다. */
    public final <T> T furnaceRead(java.util.function.Function<LiveBossBar, T> op) { return read(op); }

    public final void furnaceWrite(java.util.function.Consumer<LiveBossBar> op, String what) { write(op, what); }

    private <T> T bar(java.util.function.Function<LiveBossBar.Bar, T> op) { return read(a -> op.apply(a.bar())); }

    @Override
    public String getTitle() { return bar(b -> Compat.legacy(b.name())); }

    @Override
    public void setTitle(String title) { write(a -> a.barName(Compat.text(title == null ? "" : title)), "BossBar#setTitle"); }

    @Override
    public BarColor getColor() { return bar(b -> BarColor.valueOf(b.color().name())); }

    @Override
    public void setColor(BarColor color) {
        java.util.Objects.requireNonNull(color, "color");
        Color c = Color.valueOf(color.name());
        write(a -> a.barStyle(c, a.bar().overlay()), "BossBar#setColor");
    }

    @Override
    public BarStyle getStyle() {
        return switch (bar(LiveBossBar.Bar::overlay)) {
            case PROGRESS -> BarStyle.SOLID;
            case NOTCHED_6 -> BarStyle.SEGMENTED_6;
            case NOTCHED_10 -> BarStyle.SEGMENTED_10;
            case NOTCHED_12 -> BarStyle.SEGMENTED_12;
            case NOTCHED_20 -> BarStyle.SEGMENTED_20;
        };
    }

    @Override
    public void setStyle(BarStyle style) {
        Overlay o = overlay(java.util.Objects.requireNonNull(style, "style"));
        write(a -> a.barStyle(a.bar().color(), o), "BossBar#setStyle");
    }

    private static Overlay overlay(BarStyle s) {
        return switch (s) {
            case SOLID -> Overlay.PROGRESS;
            case SEGMENTED_6 -> Overlay.NOTCHED_6;
            case SEGMENTED_10 -> Overlay.NOTCHED_10;
            case SEGMENTED_12 -> Overlay.NOTCHED_12;
            case SEGMENTED_20 -> Overlay.NOTCHED_20;
        };
    }

    private static Flag flag(BarFlag f) {
        return switch (f) {
            case DARKEN_SKY -> Flag.DARKEN_SCREEN;
            case PLAY_BOSS_MUSIC -> Flag.PLAY_BOSS_MUSIC;
            case CREATE_FOG -> Flag.CREATE_WORLD_FOG;
        };
    }

    @Override
    public void removeFlag(BarFlag flag) {
        if (flag == null) return;
        Flag f = flag(flag);
        write(a -> {
            Set<Flag> s = EnumSet.noneOf(Flag.class);
            s.addAll(a.bar().flags());
            s.remove(f);
            a.barFlags(s);
        }, "BossBar#removeFlag");
    }

    @Override
    public void addFlag(BarFlag flag) {
        if (flag == null) return;
        Flag f = flag(flag);
        write(a -> {
            Set<Flag> s = EnumSet.noneOf(Flag.class);
            s.addAll(a.bar().flags());
            s.add(f);
            a.barFlags(s);
        }, "BossBar#addFlag");
    }

    @Override
    public boolean hasFlag(BarFlag flag) { return flag != null && bar(b -> b.flags().contains(flag(flag))); }

    @Override
    public void setProgress(double progress) {
        if (!(progress >= 0.0 && progress <= 1.0)) throw new IllegalArgumentException("Progress must be between 0.0 and 1.0 (" + progress + ")");
        write(a -> a.barProgress((float) progress), "BossBar#setProgress");
    }

    @Override
    public double getProgress() { return bar(LiveBossBar.Bar::progress); }

    @Override
    public void addPlayer(Player player) {
        if (player == null) throw new IllegalArgumentException("player == null");
        if (!player.isOnline()) throw new IllegalArgumentException("player is not fully connected (wait for PlayerJoinEvent)");
        UUID id = player.getUniqueId();
        write(a -> a.addBarPlayer(id), "BossBar#addPlayer");
    }

    @Override
    public void removePlayer(Player player) {
        if (player == null) throw new IllegalArgumentException("player == null");
        UUID id = player.getUniqueId();
        write(a -> a.removeBarPlayer(id), "BossBar#removePlayer");
    }

    @Override
    public void removeAll() { write(LiveBossBar::clearBarPlayers, "BossBar#removeAll"); }

    @Override
    public List<Player> getPlayers() {
        List<Player> out = new ArrayList<>();
        for (UUID id : bar(LiveBossBar.Bar::players)) {
            Player p = org.bukkit.Bukkit.getPlayer(id);
            if (p != null) out.add(p);
        }
        return java.util.Collections.unmodifiableList(out);
    }

    @Override
    public void setVisible(boolean visible) { write(a -> a.barVisible(visible), "BossBar#setVisible"); }

    @Override
    public boolean isVisible() { return bar(LiveBossBar.Bar::visible); }

    @Override
    @Deprecated
    public void show() { setVisible(true); }

    @Override
    @Deprecated
    public void hide() { setVisible(false); }
}
