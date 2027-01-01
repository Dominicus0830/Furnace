// Paper CraftKeyedBossbar — 서버가 저장하는 이름 붙은 보스바(/bossbar). Furnace ServerBossBars.Entry 위에 있다.
// 일회용 CraftBossBar 와 달리 보는 사람 목록·보임 여부는 서버(CustomBossEvent)가 갖는다.
package org.bukkit.craftbukkit.boss;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.NamespacedKey;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarFlag;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.KeyedBossBar;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.domi.furnace.api.bossbar.BossBar;
import org.domi.furnace.api.bossbar.ServerBossBars;
import org.domi.furnace.compat.paper.Compat;

public class CraftKeyedBossbar extends CraftBossBar implements KeyedBossBar {

    private final ServerBossBars.Entry e;

    public CraftKeyedBossbar(ServerBossBars.Entry e) {
        super("", BarColor.WHITE, BarStyle.SOLID);   // Paper 와 같은 상속(CraftKeyedBossbar extends CraftBossBar) — 모든 멤버를 서버 보스바로 덮어쓴다
        this.e = e;
    }

    /** Paper 생성자: 서버 보스바의 보기면 그 서버 보스바, 플러그인이 따로 만든 것이면 그 객체를 감싼다. */
    public CraftKeyedBossbar(net.minecraft.server.bossevents.CustomBossEvent bossEvent) {
        super(bossEvent);
        this.e = org.domi.furnace.compat.nms.NmsCustomBossEvents.entryOf(bossEvent);
    }

    /** Paper getHandle: /bossbar 가 쓰는 NMS 보스바. */
    public net.minecraft.server.bossevents.CustomBossEvent getHandle() {
        if (e == null) return (net.minecraft.server.bossevents.CustomBossEvent) super.getHandle();
        return org.domi.furnace.compat.nms.NmsCustomBossEvents.customBossEvents(net.minecraft.server.dedicated.DedicatedServer.INSTANCE)
                .get(net.minecraft.resources.ResourceLocation.parse(e.key()));
    }

    @Override
    public NamespacedKey getKey() { return NamespacedKey.fromString(e == null ? getHandle().getTextId().toString() : e.key()); }

    @Override
    public String getTitle() {
        if (e == null) return super.getTitle();
        return Compat.legacy(e.name());
    }

    @Override
    public void setTitle(String title) {
        if (e == null) {
            super.setTitle(title);
            return;
        }
        e.name(Compat.text(title == null ? "" : title));
    }

    @Override
    public BarColor getColor() {
        if (e == null) return super.getColor();
        return BarColor.valueOf(e.color().name());
    }

    @Override
    public void setColor(BarColor color) {
        if (e == null) {
            super.setColor(color);
            return;
        }
        java.util.Objects.requireNonNull(color, "color");
        e.color(BossBar.Color.valueOf(color.name()));
    }

    @Override
    public BarStyle getStyle() {
        if (e == null) return super.getStyle();
        return switch (e.overlay()) {
            case PROGRESS -> BarStyle.SOLID;
            case NOTCHED_6 -> BarStyle.SEGMENTED_6;
            case NOTCHED_10 -> BarStyle.SEGMENTED_10;
            case NOTCHED_12 -> BarStyle.SEGMENTED_12;
            case NOTCHED_20 -> BarStyle.SEGMENTED_20;
        };
    }

    @Override
    public void setStyle(BarStyle style) {
        if (e == null) {
            super.setStyle(style);
            return;
        }
        java.util.Objects.requireNonNull(style, "style");
        e.overlay(switch (style) {
            case SOLID -> BossBar.Overlay.PROGRESS;
            case SEGMENTED_6 -> BossBar.Overlay.NOTCHED_6;
            case SEGMENTED_10 -> BossBar.Overlay.NOTCHED_10;
            case SEGMENTED_12 -> BossBar.Overlay.NOTCHED_12;
            case SEGMENTED_20 -> BossBar.Overlay.NOTCHED_20;
        });
    }

    private static BossBar.Flag flag(BarFlag f) {
        return switch (f) {
            case DARKEN_SKY -> BossBar.Flag.DARKEN_SCREEN;
            case PLAY_BOSS_MUSIC -> BossBar.Flag.PLAY_BOSS_MUSIC;
            case CREATE_FOG -> BossBar.Flag.CREATE_WORLD_FOG;
        };
    }

    @Override
    public void removeFlag(BarFlag flag) {
        if (e == null) {
            super.removeFlag(flag);
            return;
        }
        if (flag != null) e.setFlag(flag(flag), false);
    }

    @Override
    public void addFlag(BarFlag flag) {
        if (e == null) {
            super.addFlag(flag);
            return;
        }
        if (flag != null) e.setFlag(flag(flag), true);
    }

    @Override
    public boolean hasFlag(BarFlag flag) {
        if (e == null) return super.hasFlag(flag);
        return flag != null && e.hasFlag(flag(flag));
    }

    @Override
    public void setProgress(double progress) {
        if (e == null) {
            super.setProgress(progress);
            return;
        }
        if (!(progress >= 0.0 && progress <= 1.0)) throw new IllegalArgumentException("Progress must be between 0.0 and 1.0 (" + progress + ")");
        e.progress((float) progress);
    }

    @Override
    public double getProgress() {
        if (e == null) return super.getProgress();
        return e.progress();
    }

    @Override
    public void addPlayer(Player player) {
        if (e == null) {
            super.addPlayer(player);
            return;
        }
        if (player == null) throw new IllegalArgumentException("player == null");
        if (!player.isOnline()) throw new IllegalArgumentException("player is not fully connected (wait for PlayerJoinEvent)");
        e.addPlayer(((CraftPlayer) player).furnaceHandle());
    }

    @Override
    public void removePlayer(Player player) {
        if (e == null) {
            super.removePlayer(player);
            return;
        }
        if (player == null) throw new IllegalArgumentException("player == null");
        e.removePlayer(((CraftPlayer) player).furnaceHandle());
    }

    @Override
    public void removeAll() {
        if (e == null) {
            super.removeAll();
            return;
        }
        e.removeAll();
    }

    @Override
    public List<Player> getPlayers() {
        if (e == null) return super.getPlayers();
        List<Player> out = new ArrayList<>();
        for (var fp : e.players()) out.add(Compat.player(fp));
        return java.util.Collections.unmodifiableList(out);
    }

    @Override
    public void setVisible(boolean visible) {
        if (e == null) {
            super.setVisible(visible);
            return;
        }
        e.visible(visible);
    }

    @Override
    public boolean isVisible() {
        if (e == null) return super.isVisible();
        return e.visible();
    }

    @Override
    @Deprecated
    public void show() { setVisible(true); }

    @Override
    @Deprecated
    public void hide() { setVisible(false); }
}
