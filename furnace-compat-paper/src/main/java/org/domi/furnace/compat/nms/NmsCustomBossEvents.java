package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.bossevents.CustomBossEvent;
import net.minecraft.server.bossevents.CustomBossEvents;
import net.minecraft.server.level.ServerPlayer;
import org.domi.furnace.api.bossbar.ServerBossBars;
import org.domi.furnace.compat.paper.Compat;

/**
 * 필드 리다이렉트 {@code MinecraftServer.customBossEvents}: 서버 보스바 목록(/bossbar·Bukkit {@code createBossBar(키, …)} 와 같은 맵)을 비추는
 * {@code CustomBossEvents}. 보스바마다 {@link NmsCustomBossEvent} 하나를 준다(서버 보스바의 UUID 로 기억하므로 같은 보스바는 같은 객체).
 * 바닐라처럼 {@link #remove} 는 맵에서만 빼고 보던 사람에게는 남긴다. 아무 스레드에서 불러도 된다(서버가 잠근다).
 */
public final class NmsCustomBossEvents extends CustomBossEvents {

    private static volatile NmsCustomBossEvents instance;

    /** 보스바 UUID → 비추는 객체. 맵에서 빠진 보스바는 다음 목록 읽기 때 잊는다(들고 있던 쪽은 계속 쓸 수 있다). */
    private final Map<UUID, NmsCustomBossEvent> views = new ConcurrentHashMap<>();

    private NmsCustomBossEvents() {}

    /** 리다이렉트 접근자(얇은 껍데기에서는 상위 생성자가 던지므로 처음 읽을 때 만든다). */
    public static CustomBossEvents customBossEvents(MinecraftServer self) {
        var i = instance;
        if (i != null) return i;
        synchronized (NmsCustomBossEvents.class) {
            if (instance == null) instance = new NmsCustomBossEvents();
            return instance;
        }
    }

    /** 서버 보스바의 보기면 그 서버 보스바. 플러그인이 만든 것은 같은 이름의 서버 보스바가 있어도 따로 산다(Paper 처럼) — null. */
    public static ServerBossBars.Entry entryOf(CustomBossEvent event) { return event instanceof NmsCustomBossEvent own ? own.entry() : null; }

    private static ServerBossBars bars() { return Compat.furnace().serverBossBars(); }

    private NmsCustomBossEvent view(ServerBossBars.Entry e) {
        return views.computeIfAbsent(e.uuid(), u -> new NmsCustomBossEvent(e));
    }

    @Override
    public CustomBossEvent get(ResourceLocation id) {
        var e = bars().get(id.toString());
        return e == null ? null : view(e);
    }

    @Override
    public CustomBossEvent create(ResourceLocation id, Component displayName) {
        return view(bars().create(id.toString(), Component.furnace(displayName)));
    }

    /** 바닐라 remove: 맵에서만 뺀다(보던 사람에게는 남는다 — /bossbar remove 는 먼저 removeAllPlayers 를 부른다). */
    @Override
    public void remove(CustomBossEvent bossBar) {
        bars().forget(bossBar.getTextId().toString());
    }

    @Override
    public Collection<ResourceLocation> getIds() {
        List<ResourceLocation> out = new ArrayList<>();
        for (var e : bars().all()) out.add(ResourceLocation.parse(e.key()));
        return out;
    }

    @Override
    public Collection<CustomBossEvent> getEvents() {
        Collection<ServerBossBars.Entry> all = bars().all();
        Set<UUID> live = new HashSet<>();
        List<CustomBossEvent> out = new ArrayList<>();
        for (var e : all) {
            live.add(e.uuid());
            out.add(view(e));
        }
        views.keySet().retainAll(live);
        return out;
    }

    @Override
    public CompoundTag save(HolderLookup.Provider registries) { return CompoundTag.fromFurnace(bars().save()); }

    @Override
    public void load(CompoundTag nbt, HolderLookup.Provider registries) { bars().load(nbt.furnace()); }

    @Override
    public void onPlayerConnect(ServerPlayer player) { bars().onPlayerConnect(player.getBukkitEntity().furnaceHandle()); }

    @Override
    public void onPlayerDisconnect(ServerPlayer player) { bars().onPlayerDisconnect(player.getBukkitEntity().furnaceHandle()); }
}
