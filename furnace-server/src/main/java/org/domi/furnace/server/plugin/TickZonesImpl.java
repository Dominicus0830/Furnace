// 틱 구역 API 구현: 장부는 여기(이 객체 잠금 안), 효과는 차원마다 불변 사본(TickZoneSet)을 World 에 걸어 region 틱이 읽는다.
// 바꿀 때마다 그 차원의 사본을 통째로 다시 만든다(구역은 적고 바꾸는 일은 드물다 — region 틱은 잠금 없이 volatile 하나만 읽는다).
// 플러그인이 꺼지면 PluginManagerImpl.disable 이 removeAll 을 부른다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.WeakHashMap;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.TickZone;
import org.domi.furnace.api.world.TickZones;
import org.domi.furnace.server.world.TickZoneSet;
import org.domi.furnace.server.world.World;

public final class TickZonesImpl implements TickZones {

    /** 살아 있는 구역(만든 차례). 접근은 this 잠금 안. */
    private final List<ZoneImpl> active = new ArrayList<>();
    /** 꺼지며 정리한 주인 — 꺼진 뒤 늦게 온 create 는 받지 않는다(다시 켜지면 풀린다). */
    private final java.util.Set<Object> cleared = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private static World server(org.domi.furnace.api.world.World w) {
        if (w instanceof WorldHandle h) return h.handle();
        throw new IllegalArgumentException("not a world of this server: " + w);
    }

    @Override
    public TickZone create(FurnacePlugin owner, org.domi.furnace.api.world.World world, int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(world, "world");
        if (minChunkX > maxChunkX || minChunkZ > maxChunkZ) {
            throw new IllegalArgumentException("min must not exceed max: [" + minChunkX + ", " + minChunkZ + "]..[" + maxChunkX + ", " + maxChunkZ + "]");
        }
        World w = server(world);
        if (w.isUnloaded()) throw new IllegalStateException("unloaded world: " + world.name());
        if (owner.isEnabled()) cleared.remove(owner);
        else if (cleared.contains(owner)) throw new IllegalStateException("a disabled plugin cannot create tick zones: " + owner.name());
        ZoneImpl z = new ZoneImpl(this, owner, w, minChunkX, minChunkZ, maxChunkX, maxChunkZ);
        synchronized (this) {
            purgeUnloaded();
            active.add(z);   // 처음에는 효과가 없어 사본은 그대로다
        }
        return z;
    }

    @Override
    public synchronized List<TickZone> zones(org.domi.furnace.api.world.World world) {
        World w = server(world);
        purgeUnloaded();
        List<TickZone> out = new ArrayList<>();
        for (ZoneImpl z : active) if (z.server == w) out.add(z);
        return out;
    }

    @Override
    public synchronized List<TickZone> zones(FurnacePlugin owner) {
        purgeUnloaded();
        List<TickZone> out = new ArrayList<>();
        for (ZoneImpl z : active) if (z.owner == owner) out.add(z);
        return out;
    }

    @Override
    public synchronized List<TickZone> zonesAt(org.domi.furnace.api.world.World world, int chunkX, int chunkZ) {
        World w = server(world);
        purgeUnloaded();
        List<TickZone> out = new ArrayList<>();
        for (ZoneImpl z : active) if (z.server == w && z.contains(chunkX, chunkZ)) out.add(z);
        return out;
    }

    @Override
    public int removeAll(FurnacePlugin owner) {
        cleared.add(owner);
        int n = 0;
        synchronized (this) {
            java.util.Set<World> touched = new java.util.HashSet<>();
            for (var it = active.iterator(); it.hasNext(); ) {
                ZoneImpl z = it.next();
                if (z.owner != owner) continue;
                it.remove();
                z.removed = true;
                touched.add(z.server);
                n++;
            }
            for (World w : touched) publish(w);
        }
        return n;
    }

    /** 내린 월드의 구역은 지운다(옛 World 객체를 놓아 준다 — 새로 올린 같은 이름 월드에는 걸리지 않는다). 잠금 안. */
    private void purgeUnloaded() {
        active.removeIf(z -> {
            if (!z.server.isUnloaded()) return false;
            z.removed = true;
            return true;
        });
    }

    /** 그 차원의 사본을 다시 만들어 건다. 잠금 안. */
    private void publish(World w) {
        List<TickZoneSet.Zone> zs = new ArrayList<>();
        for (ZoneImpl z : active) {
            if (z.server == w) zs.add(new TickZoneSet.Zone(z.minX, z.minZ, z.maxX, z.maxZ, z.frozen, z.speed, z.activation, z.step));
        }
        w.tickZones(TickZoneSet.of(zs));
    }

    private static final class ZoneImpl implements TickZone {
        private final TickZonesImpl owner0;
        private final FurnacePlugin owner;
        private final World server;
        private final int minX, minZ, maxX, maxZ;
        // 아래 셋은 owner0 잠금 안에서만 쓰고 읽는다
        private boolean frozen, removed;
        private int speed = FOLLOW_GAME_RULE;
        private int activation = FOLLOW_CONFIG;
        private TickZoneSet.Step step;

        ZoneImpl(TickZonesImpl owner0, FurnacePlugin owner, World server, int minX, int minZ, int maxX, int maxZ) {
            this.owner0 = owner0;
            this.owner = owner;
            this.server = server;
            this.minX = minX;
            this.minZ = minZ;
            this.maxX = maxX;
            this.maxZ = maxZ;
        }

        @Override public FurnacePlugin owner() { return owner; }

        @Override public String world() { return server.dimension(); }

        @Override public int minChunkX() { return minX; }

        @Override public int minChunkZ() { return minZ; }

        @Override public int maxChunkX() { return maxX; }

        @Override public int maxChunkZ() { return maxZ; }

        @Override
        public boolean frozen() {
            synchronized (owner0) { return frozen; }
        }

        @Override
        public void setFrozen(boolean value) {
            synchronized (owner0) {
                live();
                if (frozen == value && step == null) return;
                frozen = value;
                step = null;
                owner0.publish(server);
            }
        }

        @Override
        public boolean step(int ticks) {
            if (ticks < 1) throw new IllegalArgumentException("ticks must be at least 1: " + ticks);
            synchronized (owner0) {
                live();
                if (!frozen) return false;
                step = new TickZoneSet.Step(ticks, server.gameTime());
                owner0.publish(server);
                return true;
            }
        }

        @Override
        public void stopStepping() {
            synchronized (owner0) {
                live();
                if (step == null) return;
                step = null;
                owner0.publish(server);
            }
        }

        @Override
        public int entityActivationRange() {
            synchronized (owner0) { return activation; }
        }

        @Override
        public void setEntityActivationRange(int blocks) {
            if (blocks < FOLLOW_CONFIG) throw new IllegalArgumentException("activation range must be 0 or more, or FOLLOW_CONFIG: " + blocks);
            synchronized (owner0) {
                live();
                if (activation == blocks) return;
                activation = blocks;
                owner0.publish(server);
            }
        }

        @Override
        public int randomTickSpeed() {
            synchronized (owner0) { return speed; }
        }

        @Override
        public void setRandomTickSpeed(int value) {
            if (value != FOLLOW_GAME_RULE && (value < 0 || value > TickZones.MAX_RANDOM_TICK_SPEED)) {
                throw new IllegalArgumentException("random tick speed must be 0.." + TickZones.MAX_RANDOM_TICK_SPEED + " or FOLLOW_GAME_RULE: " + value);
            }
            synchronized (owner0) {
                live();
                if (speed == value) return;
                speed = value;
                owner0.publish(server);
            }
        }

        @Override
        public boolean removed() {
            synchronized (owner0) {
                owner0.purgeUnloaded();
                return removed;
            }
        }

        @Override
        public void remove() {
            synchronized (owner0) {
                if (removed) return;
                removed = true;
                owner0.active.remove(this);
                owner0.publish(server);
            }
        }

        /** 잠금 안. */
        private void live() {
            owner0.purgeUnloaded();
            if (removed) throw new IllegalStateException("tick zone was removed");
        }

        @Override
        public String toString() {
            return "TickZone[" + server.dimension() + " " + minX + "," + minZ + ".." + maxX + "," + maxZ + " owner=" + owner.name() + "]";
        }
    }
}
