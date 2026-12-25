package org.domi.furnace.compat.nms;

import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;

/**
 * {@code ServerPlayer.enderPearls} 의 살아 있는 보기: 서버 플레이어가 던져 놓은 진주들. 읽기는 그때그때의 사본이고 다른 레벨의 진주도 나온다.
 * 넣기·빼기는 서버 집합에 바로 간다 — 진주 자신의 등록(던짐·주인 바꿈·사라짐)과 같은 집합이다.
 */
final class NmsEnderPearlsView extends AbstractSet<ThrownEnderpearl> {
    private static final String KEY = "ServerPlayer#enderPearls";
    private final ServerPlayer player;

    NmsEnderPearlsView(ServerPlayer player) { this.player = player; }

    @SuppressWarnings("unchecked")
    private List<UUID> ids() { return (List<UUID>) NmsEntityFields.named(player, KEY); }

    private List<ThrownEnderpearl> pearls() {
        List<ThrownEnderpearl> out = new ArrayList<>();
        for (UUID id : ids()) {
            if (org.bukkit.Bukkit.getEntity(id) instanceof org.bukkit.craftbukkit.entity.CraftEntity e && e.getHandle() instanceof ThrownEnderpearl p) out.add(p);
        }
        return out;
    }

    @Override
    public int size() { return pearls().size(); }

    @Override
    public boolean contains(Object o) { return o instanceof ThrownEnderpearl p && ids().contains(p.getUUID()); }

    @Override
    public boolean add(ThrownEnderpearl p) {
        List<UUID> ids = new ArrayList<>(ids());
        if (ids.contains(p.getUUID())) return false;
        ids.add(p.getUUID());
        NmsEntityFields.setNamed(player, KEY, ids);
        return true;
    }

    @Override
    public boolean remove(Object o) {
        List<UUID> ids = new ArrayList<>(ids());
        if (!(o instanceof ThrownEnderpearl p) || !ids.remove(p.getUUID())) return false;
        NmsEntityFields.setNamed(player, KEY, ids);
        return true;
    }

    @Override
    public void clear() { NmsEntityFields.setNamed(player, KEY, List.of()); }

    @Override
    public Iterator<ThrownEnderpearl> iterator() {
        Iterator<ThrownEnderpearl> it = pearls().iterator();
        return new Iterator<>() {
            private ThrownEnderpearl last;

            @Override
            public boolean hasNext() { return it.hasNext(); }

            @Override
            public ThrownEnderpearl next() { return last = it.next(); }

            @Override
            public void remove() {
                if (last == null) throw new IllegalStateException();
                NmsEnderPearlsView.this.remove(last);
                last = null;
            }
        };
    }
}
