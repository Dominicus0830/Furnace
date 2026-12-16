// 습격 보스바(Paper CraftRaid#getBossBar 의 CraftBossBar(raidEvent))의 Bukkit 모습 — 읽고 쓰기가 모두 그 습격의 막대에 닿는다.
// 읽기는 습격을 든 region 스레드에서만(아니면 ThreadOwnershipException), 쓰기는 소유 스레드가 아니면 예약한다.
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
import org.domi.furnace.api.world.RaidAccess;

public final class RaidBossBar implements BossBar {

    private final RaidRef ref;

    public RaidBossBar(RaidRef ref) { this.ref = ref; }

    private <T> T bar(java.util.function.Function<RaidAccess.Bar, T> op) {
        return ref.read(a -> op.apply(a.bar()), i -> { throw new IllegalStateException("raid " + i.id() + " is no longer loaded"); });
    }

    @Override
    public String getTitle() { return bar(b -> Compat.legacy(b.name())); }

    @Override
    public void setTitle(String title) { ref.write(a -> a.barName(Compat.text(title == null ? "" : title)), "BossBar#setTitle"); }

    @Override
    public BarColor getColor() { return bar(b -> BarColor.valueOf(b.color().name())); }

    @Override
    public void setColor(BarColor color) {
        java.util.Objects.requireNonNull(color, "color");
        Color c = Color.valueOf(color.name());
        ref.write(a -> a.barStyle(c, a.bar().overlay()), "BossBar#setColor");
    }

    @Override
    public BarStyle getStyle() {
        return switch (bar(RaidAccess.Bar::overlay)) {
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
        ref.write(a -> a.barStyle(a.bar().color(), o), "BossBar#setStyle");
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
        ref.write(a -> {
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
        ref.write(a -> {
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
        ref.write(a -> a.barProgress((float) progress), "BossBar#setProgress");
    }

    @Override
    public double getProgress() { return bar(RaidAccess.Bar::progress); }

    @Override
    public void addPlayer(Player player) {
        if (player == null) throw new IllegalArgumentException("player == null");
        if (!player.isOnline()) throw new IllegalArgumentException("player is not fully connected (wait for PlayerJoinEvent)");
        UUID id = player.getUniqueId();
        ref.write(a -> a.addBarPlayer(id), "BossBar#addPlayer");
    }

    @Override
    public void removePlayer(Player player) {
        if (player == null) throw new IllegalArgumentException("player == null");
        UUID id = player.getUniqueId();
        ref.write(a -> a.removeBarPlayer(id), "BossBar#removePlayer");
    }

    @Override
    public void removeAll() { ref.write(RaidAccess::clearBarPlayers, "BossBar#removeAll"); }

    @Override
    public List<Player> getPlayers() {
        List<Player> out = new ArrayList<>();
        for (UUID id : bar(RaidAccess.Bar::players)) {
            Player p = org.bukkit.Bukkit.getPlayer(id);
            if (p != null) out.add(p);
        }
        return java.util.Collections.unmodifiableList(out);
    }

    @Override
    public void setVisible(boolean visible) { ref.write(a -> a.barVisible(visible), "BossBar#setVisible"); }

    @Override
    public boolean isVisible() { return bar(RaidAccess.Bar::visible); }

    @Override
    @Deprecated
    public void show() { setVisible(true); }

    @Override
    @Deprecated
    public void hide() { setVisible(false); }
}
