package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.bossevents.CustomBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.api.bossbar.BossBar;
import org.domi.furnace.api.bossbar.ServerBossBars;
import org.domi.furnace.compat.paper.Compat;

/**
 * 서버 보스바(/bossbar 가 만드는 것, 서버 {@code CustomBossEvents} 의 한 줄)를 비추는 {@code CustomBossEvent}. 읽기는 서버 값을, 쓰기는 서버로
 * 보내므로 /bossbar·Bukkit {@code KeyedBossBar}·이 객체가 같은 보스바를 본다(패킷은 서버가 보낸다). 바닐라가 직접 읽는 공개 필드
 * ({@code name}·{@code color}·{@code overlay})는 읽기·쓰기 때마다 서버 값으로 맞춘다. 서버 보스바는 잠그고 바꾸므로 아무 스레드에서 불러도 된다.
 *
 * <p>{@link NmsCustomBossEvents} 가 서버 보스바 하나에 이 객체 하나를 준다(같은 보스바는 같은 객체).
 */
public final class NmsCustomBossEvent extends CustomBossEvent {

    /** 생성자 안(상위 생성자가 setProgress 를 부를 때)에는 아직 null — 그때는 원래 몸통. */
    private final ServerBossBars.Entry entry;
    private org.bukkit.boss.KeyedBossBar bukkit;

    NmsCustomBossEvent(ServerBossBars.Entry entry) {
        super(ResourceLocation.parse(entry.key()), Component.fromFurnace(entry.name()));
        this.entry = entry;
        pull();
    }

    ServerBossBars.Entry entry() { return entry; }

    /** 바닐라가 필드로 읽는 값을 서버 값으로 맞춘다. */
    private void pull() {
        this.name = Component.fromFurnace(entry.name());
        this.color = color(entry.color());
        this.overlay = overlay(entry.overlay());
        this.progress = entry.progress();
        this.darkenScreen = entry.hasFlag(BossBar.Flag.DARKEN_SCREEN);
        this.playBossMusic = entry.hasFlag(BossBar.Flag.PLAY_BOSS_MUSIC);
        this.createWorldFog = entry.hasFlag(BossBar.Flag.CREATE_WORLD_FOG);
    }

    static BossEvent.BossBarColor color(BossBar.Color c) { return BossEvent.BossBarColor.valueOf(c.name()); }

    static BossEvent.BossBarOverlay overlay(BossBar.Overlay o) { return BossEvent.BossBarOverlay.valueOf(o.name()); }

    private static org.domi.furnace.api.entity.Player furnace(ServerPlayer p) {
        return p.getBukkitEntity().furnaceHandle();
    }

    // ------------------------------------------------------------------ BossEvent

    // 손 BossEvent 에는 이 읽기 메서드가 없고(전체 껍데기에서 Paper 몸통이 붙는다) 그래서 @Override 없이 덮는다. 생성자 안에서는 불리지 않는다.

    /** 클라이언트가 보는 보스바 id = 서버 보스바의 UUID. */
    public UUID getId() { return entry.uuid(); }

    public Component getName() {
        pull();
        return name;
    }

    public float getProgress() { return entry.progress(); }

    public BossEvent.BossBarColor getColor() { return color(entry.color()); }

    public BossEvent.BossBarOverlay getOverlay() { return overlay(entry.overlay()); }

    public boolean shouldDarkenScreen() { return entry.hasFlag(BossBar.Flag.DARKEN_SCREEN); }

    public boolean shouldPlayBossMusic() { return entry.hasFlag(BossBar.Flag.PLAY_BOSS_MUSIC); }

    public boolean shouldCreateWorldFog() { return entry.hasFlag(BossBar.Flag.CREATE_WORLD_FOG); }

    // ------------------------------------------------------------------ ServerBossEvent(바꾸면 서버가 보고 있는 사람에게 패킷을 보낸다)
    // ServerBossEvent 는 틀이 아니라(얇은 껍데기에 이 메서드가 없다) @Override 없이 덮는다.

    public void setProgress(float progress) {
        if (entry == null) { this.progress = progress; return; }   // 상위 생성자의 setProgress(0) — 서버 값은 pull 이 채운다
        entry.progress(progress);
        pull();
    }

    public void setColor(BossEvent.BossBarColor color) {
        entry.color(BossBar.Color.valueOf(color.name()));
        pull();
    }

    public void setOverlay(BossEvent.BossBarOverlay overlay) {
        entry.overlay(BossBar.Overlay.valueOf(overlay.name()));
        pull();
    }

    public BossEvent setDarkenScreen(boolean darkenSky) {
        entry.setFlag(BossBar.Flag.DARKEN_SCREEN, darkenSky);
        pull();
        return this;
    }

    public BossEvent setPlayBossMusic(boolean dragonMusic) {
        entry.setFlag(BossBar.Flag.PLAY_BOSS_MUSIC, dragonMusic);
        pull();
        return this;
    }

    public BossEvent setCreateWorldFog(boolean thickenFog) {
        entry.setFlag(BossBar.Flag.CREATE_WORLD_FOG, thickenFog);
        pull();
        return this;
    }

    public void setName(Component name) {
        entry.name(Component.furnace(name));
        pull();
    }

    /** 바닐라 broadcast: 보이면 지금 보고 있는 사람마다 그 패킷을 보낸다. */
    public void broadcast(Function<BossEvent, ClientboundBossEventPacket> packetGetter) {
        if (!entry.visible()) return;
        ClientboundBossEventPacket packet = packetGetter.apply(this);
        for (ServerPlayer p : getPlayers()) p.connection.send(packet);
    }

    public boolean isVisible() { return entry.visible(); }

    public void setVisible(boolean visible) {
        entry.visible(visible);
        pull();
    }

    /** 지금 보고 있는(접속한) 사람. 바닐라처럼 바꿀 수 없는 모음. */
    public Collection<ServerPlayer> getPlayers() {
        List<ServerPlayer> out = new ArrayList<>();
        for (var p : entry.players()) out.add(((CraftPlayer) Compat.player(p)).getHandle());
        return java.util.Collections.unmodifiableList(out);
    }

    // ------------------------------------------------------------------ CustomBossEvent

    @Override
    public org.bukkit.boss.KeyedBossBar getBukkitEntity() {
        var b = bukkit;
        if (b == null) bukkit = b = new org.bukkit.craftbukkit.boss.CraftKeyedBossbar(entry);
        return b;
    }

    @Override
    public void addPlayer(ServerPlayer player) { entry.addPlayer(furnace(player)); }

    @Override
    public void addOfflinePlayer(UUID player) { entry.addOfflinePlayer(player); }

    @Override
    public void removePlayer(ServerPlayer player) { entry.removePlayer(furnace(player)); }

    @Override
    public void removeAllPlayers() { entry.removeAll(); }

    @Override
    public int getValue() { return entry.value(); }

    @Override
    public int getMax() { return entry.max(); }

    @Override
    public void setValue(int value) {
        entry.value(value);
        pull();
    }

    @Override
    public void setMax(int max) {
        entry.max(max);
        pull();
    }

    @Override
    public boolean setPlayers(Collection<ServerPlayer> players) {
        List<org.domi.furnace.api.entity.Player> wanted = new ArrayList<>();
        for (ServerPlayer p : players) wanted.add(furnace(p));
        return entry.setPlayers(wanted);
    }

    /** 바닐라 save: 서버 저장 형식(같은 칸·같은 값)에서 이 보스바 몫. */
    @Override
    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag all = CompoundTag.fromFurnace(Compat.furnace().serverBossBars().save());
        CompoundTag own = all.getCompound(entry.key());
        if (own.isEmpty()) {
            // 맵에서 빠진(remove 된) 보스바 — 서버 저장에 없으니 같은 형식으로 직접 쓴다
            own = new CompoundTag();
            own.putString("Name", Component.Serializer.toJson(getName(), registries));
            own.putBoolean("Visible", isVisible());
            own.putInt("Value", getValue());
            own.putInt("Max", getMax());
            own.putString("Color", entry.color().name().toLowerCase(java.util.Locale.ROOT));
            own.putString("Overlay", entry.overlay().name().toLowerCase(java.util.Locale.ROOT));
            own.putBoolean("DarkenScreen", shouldDarkenScreen());
            own.putBoolean("PlayBossMusic", shouldPlayBossMusic());
            own.putBoolean("CreateWorldFog", shouldCreateWorldFog());
            net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
            for (UUID u : entry.playerIds()) {
                long m = u.getMostSignificantBits(), l = u.getLeastSignificantBits();
                list.add(new net.minecraft.nbt.IntArrayTag(new int[] {(int) (m >> 32), (int) m, (int) (l >> 32), (int) l}));
            }
            own.put("Players", list);
        }
        return own;
    }

    @Override
    public void onPlayerConnect(ServerPlayer player) {
        if (entry.playerIds().contains(player.getUUID())) addPlayer(player);
    }

    @Override
    public void onPlayerDisconnect(ServerPlayer player) {
        // 바닐라: 보여 주던 것만 거두고(보이면 지우는 패킷) 대상 목록에는 남긴다
        entry.hide(furnace(player));
    }
}
