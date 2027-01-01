package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.api.bossbar.BossBar;
import org.domi.furnace.api.bossbar.LiveBossBar;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.LiveBossBarView;

/**
 * 서버가 가진 보스바(위더 {@code bossEvent}·드래곤 전투 {@code dragonEvent}·습격 {@code raidEvent})를 비추는 {@code ServerBossEvent}(2026-12-22,
 * docs/compat/dragon-wither-2026-12-22.md). 읽기는 서버 막대의 값, 쓰기는 서버 막대로 가고 패킷은 서버가 보낸다. 스레드 규칙은 Bukkit 쪽 보기
 * ({@link LiveBossBarView})와 같다. 바닐라가 필드로 읽는 {@code name}·{@code color}·{@code overlay} 는 읽기·쓰기 메서드마다 서버 값으로 맞춘다.
 *
 * <p>월드 밖 위더의 막대는 아직 서버에 없다: 그동안의 쓰기는 이 객체에만 두었다가 위더가 월드에 들어갈 때 바꾼 것만 서버 막대로 옮긴다({@link #attached}).
 * 보는 사람 넣고 빼기와 막대 번호는 서버 막대가 있어야 뜻이 있어 {@link UnsupportedNmsCall}.
 */
public final class NmsLiveBossEvent extends ServerBossEvent {

    /** 상위 생성자 안에서는 아직 null. */
    private volatile LiveBossBarView bar;
    /** 월드 밖에서 쓴 것(무엇을 → 서버 막대에 하는 일). 서버에 이어졌으면 null. */
    private Map<String, Consumer<LiveBossBar>> pending;
    private boolean ownVisible = true;

    private NmsLiveBossEvent(LiveBossBarView bar, Component name, BossEvent.BossBarColor color, BossEvent.BossBarOverlay overlay) {
        super(name, color, overlay);
        this.bar = bar;
        if (bar != null) pull();
    }

    /** 서버 막대에 잇는다. */
    public static NmsLiveBossEvent of(LiveBossBarView bar) {
        return new NmsLiveBossEvent(java.util.Objects.requireNonNull(bar, "bar"), Component.empty(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);
    }

    /** 필드 {@code WitherBoss.bossEvent}(위더마다 같은 객체). */
    public static ServerBossEvent wither(net.minecraft.world.entity.boss.wither.WitherBoss self) {
        return self.furnacePaperValue("WitherBoss#bossEvent", () -> {
            if (!self.furnaceNotInWorld()) return of((LiveBossBarView) ((org.bukkit.entity.Wither) self.getBukkitEntity()).getBossBar());
            // 바닐라 생성자: 보라·통짜 막대, 화면 어둡게, 이름은 그때의 표시 이름(종류 이름 — 만들 때는 이름표가 없다)
            NmsLiveBossEvent own = new NmsLiveBossEvent(null, self.getType().getDescription(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
            own.darkenScreen = true;
            own.pending = new LinkedHashMap<>();
            return own;
        });
    }

    /** 필드 {@code Raid.raidEvent}. */
    public static ServerBossEvent raid(net.minecraft.world.entity.raid.Raid self) { return self.furnaceBossEvent(); }

    /** 호환 모듈 전용: 습격 하나의 막대. */
    public static ServerBossEvent raid(org.domi.furnace.compat.paper.RaidRef ref) { return of(new org.domi.furnace.compat.paper.RaidBossBar(ref)); }

    /** 호환 모듈 전용: 월드 밖 위더가 월드에 들어갔다 — 그동안 쓴 것을 서버 막대로 옮긴다. */
    public synchronized void attached(net.minecraft.world.entity.Entity wither) {
        if (pending == null) return;
        LiveBossBarView live = (LiveBossBarView) ((org.bukkit.entity.Wither) wither.getBukkitEntity()).getBossBar();
        for (var e : pending.entrySet()) live.furnaceWrite(e.getValue(), "BossEvent#" + e.getKey());
        pending = null;
        bar = live;
        pull();
    }

    private LiveBossBar.Bar now() { return bar.furnaceRead(LiveBossBar::bar); }

    private void pull() {
        LiveBossBar.Bar b = now();
        this.name = Component.fromFurnace(b.name());
        this.color = NmsCustomBossEvent.color(b.color());
        this.overlay = NmsCustomBossEvent.overlay(b.overlay());
        this.progress = b.progress();
        this.darkenScreen = b.flags().contains(BossBar.Flag.DARKEN_SCREEN);
        this.playBossMusic = b.flags().contains(BossBar.Flag.PLAY_BOSS_MUSIC);
        this.createWorldFog = b.flags().contains(BossBar.Flag.CREATE_WORLD_FOG);
    }

    /** 서버 막대에 하거나(이어졌으면 거짓을 돌려준다), 월드 밖이면 적어 두고 참 — 그때는 부른 쪽이 자기 필드를 바꾼다. */
    private boolean later(String what, Consumer<LiveBossBar> op) {
        if (bar == null) {
            synchronized (this) {
                if (pending != null) {
                    pending.put(what, op);
                    return true;
                }
            }
        }
        bar.furnaceWrite(op, "BossEvent#" + what);
        pull();
        return false;
    }

    private LiveBossBarView live(String what) {
        LiveBossBarView b = bar;
        if (b == null) throw new UnsupportedNmsCall("ServerBossEvent#" + what, "the wither of this boss bar is not in a world yet");
        return b;
    }

    // 손 BossEvent 와 틀뿐인 ServerBossEvent 에는 아래 메서드가 없다(전체 껍데기에서 Paper 몸통이 붙는다) — 그래서 @Override 없이 덮는다.

    public UUID getId() { return live("getId").furnaceRead(LiveBossBar::barId); }

    public Component getName() {
        if (bar != null) pull();
        return name;
    }

    public float getProgress() { return bar == null ? progress : now().progress(); }

    public BossEvent.BossBarColor getColor() {
        if (bar != null) pull();
        return color;
    }

    public BossEvent.BossBarOverlay getOverlay() {
        if (bar != null) pull();
        return overlay;
    }

    public boolean shouldDarkenScreen() { return bar == null ? darkenScreen : now().flags().contains(BossBar.Flag.DARKEN_SCREEN); }

    public boolean shouldPlayBossMusic() { return bar == null ? playBossMusic : now().flags().contains(BossBar.Flag.PLAY_BOSS_MUSIC); }

    public boolean shouldCreateWorldFog() { return bar == null ? createWorldFog : now().flags().contains(BossBar.Flag.CREATE_WORLD_FOG); }

    public void setProgress(float progress) {
        if (later("setProgress", b -> b.barProgress(progress))) this.progress = progress;
    }

    public void setColor(BossEvent.BossBarColor color) {
        BossBar.Color c = BossBar.Color.valueOf(color.name());
        if (later("setColor", b -> b.barStyle(c, b.bar().overlay()))) this.color = color;
    }

    public void setOverlay(BossEvent.BossBarOverlay overlay) {
        BossBar.Overlay o = BossBar.Overlay.valueOf(overlay.name());
        if (later("setOverlay", b -> b.barStyle(b.bar().color(), o))) this.overlay = overlay;
    }

    public void setName(Component name) {
        var text = Component.furnace(name);
        if (later("setName", b -> b.barName(text))) this.name = name;
    }

    private boolean flag(String what, BossBar.Flag f, boolean on) {
        return later(what, b -> {
            Set<BossBar.Flag> flags = EnumSet.noneOf(BossBar.Flag.class);
            flags.addAll(b.bar().flags());
            if (on ? flags.add(f) : flags.remove(f)) b.barFlags(flags);
        });
    }

    public BossEvent setDarkenScreen(boolean darkenSky) {
        if (flag("setDarkenScreen", BossBar.Flag.DARKEN_SCREEN, darkenSky)) this.darkenScreen = darkenSky;
        return this;
    }

    public BossEvent setPlayBossMusic(boolean dragonMusic) {
        if (flag("setPlayBossMusic", BossBar.Flag.PLAY_BOSS_MUSIC, dragonMusic)) this.playBossMusic = dragonMusic;
        return this;
    }

    public BossEvent setCreateWorldFog(boolean thickenFog) {
        if (flag("setCreateWorldFog", BossBar.Flag.CREATE_WORLD_FOG, thickenFog)) this.createWorldFog = thickenFog;
        return this;
    }

    public boolean isVisible() { return bar == null ? ownVisible : now().visible(); }

    public void setVisible(boolean visible) {
        if (later("setVisible", b -> b.barVisible(visible))) ownVisible = visible;
    }

    public void addPlayer(ServerPlayer player) {
        UUID id = player.getUUID();
        live("addPlayer").furnaceWrite(b -> b.addBarPlayer(id), "BossEvent#addPlayer");
    }

    public void removePlayer(ServerPlayer player) {
        UUID id = player.getUUID();
        live("removePlayer").furnaceWrite(b -> b.removeBarPlayer(id), "BossEvent#removePlayer");
    }

    public void removeAllPlayers() {
        if (bar != null) bar.furnaceWrite(LiveBossBar::clearBarPlayers, "BossEvent#removeAllPlayers");   // 월드 밖이면 아무도 없다
    }

    /** 지금 보는 사람. 바닐라처럼 바꿀 수 없는 모음. */
    public Collection<ServerPlayer> getPlayers() {
        List<ServerPlayer> out = new ArrayList<>();
        if (bar != null) for (UUID id : now().players()) if (org.bukkit.Bukkit.getPlayer(id) instanceof CraftPlayer p) out.add(p.getHandle());
        return java.util.Collections.unmodifiableList(out);
    }

    /** 바닐라 broadcast: 보이면 지금 보고 있는 사람마다 그 패킷을 보낸다. */
    public void broadcast(Function<BossEvent, ClientboundBossEventPacket> packetGetter) {
        if (bar == null || !isVisible()) return;
        ClientboundBossEventPacket packet = packetGetter.apply(this);
        for (ServerPlayer p : getPlayers()) p.connection.send(packet);
    }
}
