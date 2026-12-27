package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import org.domi.furnace.api.internal.LevelInternals;
import org.domi.furnace.api.world.World;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockTicks;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.Vec3;
import org.domi.furnace.server.function.ScheduledEvents;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.world.gameevent.GameEvent;
import org.domi.furnace.server.world.gameevent.GameEventContext;
import org.domi.furnace.server.world.gameevent.GameEventListener;
import org.domi.furnace.server.world.gameevent.PositionSource;

/** {@link LevelInternals} 의 서버 쪽(2026-12-23). */
final class LevelInternalsImpl implements LevelInternals {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(LevelInternalsImpl.class);

    private final PluginHost host;

    LevelInternalsImpl(PluginHost host) { this.host = host; }

    private static org.domi.furnace.server.world.World world(World w) {
        if (w instanceof WorldHandle h) return h.handle();
        throw new IllegalArgumentException("not a world handle created by the Furnace server: " + w);
    }

    // ------------------------------------------------------------------ 청크마다의 예약 틱

    private static BlockTicks ticks(ChunkLevel level, boolean fluid) { return fluid ? level.fluidTicks() : level.blockTicks(); }

    private static ChunkTick view(ChunkLevel level, BlockTicks.Scheduled s, boolean fluid) {
        Pos p = Pos.of(s.pos());
        return new ChunkTick(p.x(), p.y(), p.z(), fluid ? s.type() : B.defaultState(s.type()), s.triggerTick() - level.levelTime(), s.priority(), s.subTickOrder());
    }

    @Override
    public List<ChunkTick> chunkTicksNow(World world, int chunkX, int chunkZ, boolean fluid) {
        ChunkLevel level = ChunkInternalsImpl.ownedLevel(world, chunkX << 4, chunkZ << 4, "LevelChunkTicks");
        if (level == null) return List.of();
        List<ChunkTick> out = new ArrayList<>();
        for (var s : ticks(level, fluid).chunkTicks(chunkX, chunkZ)) out.add(view(level, s, fluid));
        return out;
    }

    @Override
    public int removeChunkTicksNow(World world, int chunkX, int chunkZ, boolean fluid, Predicate<ChunkTick> remove) {
        ChunkLevel level = ChunkInternalsImpl.ownedLevel(world, chunkX << 4, chunkZ << 4, "LevelChunkTicks#removeIf");
        if (level == null) return 0;
        // 술어는 플러그인 코드라 저장소를 도는 동안 부르지 않는다 — 먼저 고르고 나서 뺀다
        var doomed = new java.util.HashSet<BlockTicks.Scheduled>();
        for (var s : ticks(level, fluid).chunkTicks(chunkX, chunkZ)) if (remove.test(view(level, s, fluid))) doomed.add(s);
        if (doomed.isEmpty()) return 0;
        return level.removeChunkTicks(chunkX, chunkZ, fluid, doomed::contains);
    }

    // ------------------------------------------------------------------ 게임 이벤트 듣는 이

    /** 플러그인이 넣은 듣는 이. 예외를 던지면 한 번 알리고 그 뒤로는 부르지 않는다. */
    private static final class PluginListener implements GameEventListener, PositionSource {
        private final PluginHost host;
        final GameEventTap tap;
        private boolean broken;

        PluginListener(PluginHost host, GameEventTap tap) {
            this.host = host;
            this.tap = tap;
        }

        @Override public boolean equals(Object o) { return o instanceof PluginListener l && l.tap.equals(tap); }

        @Override public int hashCode() { return tap.hashCode(); }

        private void fail(Throwable t) {
            broken = true;
            LOG.warn(Lang.t("plugin.game-event-listener-threw", tap), t);
        }

        @Override public PositionSource getListenerSource() { return this; }

        @Override
        public Optional<Vec3> getPosition(ChunkLevel level) {
            if (broken) return Optional.empty();
            try {
                double[] p = tap.position();
                return p == null ? Optional.empty() : Optional.of(new Vec3(p[0], p[1], p[2]));
            } catch (RuntimeException | LinkageError t) {
                fail(t);
                return Optional.empty();
            }
        }

        @Override
        public int getListenerRadius() {
            try {
                return tap.radius();
            } catch (RuntimeException | LinkageError t) {
                fail(t);
                return 0;
            }
        }

        @Override
        public boolean handleGameEvent(ChunkLevel level, GameEvent event, GameEventContext context, Vec3 pos) {
            if (broken) return false;
            try {
                return tap.handle(event.name, pos.x(), pos.y(), pos.z(), context == null ? null : apiEntity(host, context.sourceEntity()),
                        context == null ? -1 : context.affectedState());
            } catch (RuntimeException | LinkageError t) {
                fail(t);
                return false;
            }
        }

        @Override
        public DeliveryMode getDeliveryMode() {
            try {
                return tap.byDistance() ? DeliveryMode.BY_DISTANCE : DeliveryMode.UNSPECIFIED;
            } catch (RuntimeException | LinkageError t) {
                fail(t);
                return DeliveryMode.UNSPECIFIED;
            }
        }
    }

    private static org.domi.furnace.api.entity.Entity apiEntity(PluginHost host, Object source) {
        return source instanceof Player p ? host.player(p) : source instanceof Entity e ? EntityHandle.of(host, e) : null;
    }

    /** 서버가 가진 듣는 이(스컬크·알레이·워든)를 플러그인 쪽에 보이는 꼴. */
    private record ServerListener(ChunkLevel level, GameEventListener listener) implements GameEventTap {

        @Override
        public double[] position() {
            Vec3 v = listener.getListenerSource().getPosition(level).orElse(null);
            return v == null ? null : new double[] {v.x(), v.y(), v.z()};
        }

        @Override public int radius() { return listener.getListenerRadius(); }

        @Override public boolean byDistance() { return listener.getDeliveryMode() == GameEventListener.DeliveryMode.BY_DISTANCE; }

        @Override
        public boolean handle(String event, double x, double y, double z, org.domi.furnace.api.entity.Entity source, int state) {
            GameEvent e = GameEvent.byName(event);
            if (e == null) throw new IllegalArgumentException("unknown game event " + event);
            return listener.handleGameEvent(level, e, GameEventContext.of(source == null ? null : ChunkInternalsImpl.serverEntity(source), state), new Vec3(x, y, z));
        }
    }

    @Override
    public boolean gameEventTapNow(World world, int chunkX, int sectionY, int chunkZ, GameEventTap tap, boolean add) {
        ChunkLevel level = ChunkInternalsImpl.ownedLevel(world, chunkX << 4, chunkZ << 4, "GameEventListenerRegistry");
        if (level == null) return false;
        GameEventListener l = tap instanceof ServerListener s ? s.listener : new PluginListener(host, tap);
        var registry = level.listenerChunk(chunkX, chunkZ).listenerRegistry(sectionY, add);
        if (registry == null) return true;
        if (add) registry.register(l);
        else registry.unregister(l);
        return true;
    }

    @Override
    public List<GameEventTap> gameEventTapsNow(World world, int chunkX, int sectionY, int chunkZ) {
        ChunkLevel level = ChunkInternalsImpl.ownedLevel(world, chunkX << 4, chunkZ << 4, "GameEventListenerRegistry");
        var registry = level == null ? null : level.listenerChunk(chunkX, chunkZ).listenerRegistry(sectionY, false);
        if (registry == null) return List.of();
        List<GameEventTap> out = new ArrayList<>();
        for (var l : registry.snapshot()) out.add(l instanceof PluginListener p ? p.tap : new ServerListener(level, l));
        return out;
    }

    // ------------------------------------------------------------------ 예약 함수·레벨 데이터

    @Override
    public List<ScheduledCall> scheduledCalls() {
        return host.core().scheduledEvents().entries().stream()
                .map(e -> new ScheduledCall(e.name(), e.time(), e.callback().tag(), e.callback().id().toString())).toList();
    }

    @Override
    public void scheduleCall(ScheduledCall call) {
        host.core().scheduledEvents().schedule(call.name(), call.time(), new ScheduledEvents.Callback(call.tag(), ResourceId.parse(call.id())));
    }

    @Override
    public int removeScheduledCalls(String name) { return host.core().scheduledEvents().remove(name); }

    @Override
    public TraderValues wanderingTrader(World world) {
        var s = world(world).wanderingTraderState();
        if (s == null) return null;
        synchronized (s.lock()) {
            return new TraderValues(s.spawnDelay(), s.spawnChance(), s.traderId());
        }
    }

    @Override
    public boolean setWanderingTrader(World world, TraderValues values) {
        var s = world(world).wanderingTraderState();
        if (s == null) return false;
        synchronized (s.lock()) {
            s.setSpawnDelay(values.spawnDelay());
            s.setSpawnChance(values.spawnChance());
            s.setTraderId(values.traderId());
        }
        return true;
    }

    @Override
    public boolean setDifficultyLocked(World world, boolean locked) { return host.core().setDifficultyLocked(world(world), locked); }

    @Override
    public void changeWeather(World world, Boolean raining, Boolean thundering, String cause) {
        var w = world(world);
        w.clock().changeWeather(w.dimension(), raining, thundering, org.domi.furnace.api.event.world.WeatherChangeEvent.Cause.valueOf(cause).ordinal());
    }

    @Override
    public void weatherStrength(World world, float rain, float thunder) { world(world).clock().setStrength(rain, thunder); }

    @Override
    public void resetEmptyTime(World world) { world(world).resetEmptyTime(); }

    @Override
    public void advanceWeather(World world) { host.core().advanceWeather(world(world)); }

    @Override
    public void advanceTime(World world) { host.core().advanceTime(world(world)); }

    @Override
    public void tickDimensionSpawners(World world, boolean spawnMonsters, boolean spawnAnimals) {
        var spawners = world(world).dimensionSpawners();
        if (spawners != null) spawners.tick(spawnMonsters, spawnAnimals);
    }

    @Override
    public void runBlockEvents(World world) { world(world).forEachRegionOwnedNow(org.domi.furnace.server.world.Region::runBlockEventsNow); }

    @Override
    public boolean tickingHere(World world) { return world(world).tickingHere(); }

    @Override
    public java.util.concurrent.CompletableFuture<int[]> chunkStages(World world) {
        List<int[]> parts = new ArrayList<>();
        var fs = world(world).forEachRegionOwnedNow(r -> {
            int[] mine = r.chunkStages();
            synchronized (parts) { parts.add(mine); }
        });
        return java.util.concurrent.CompletableFuture.allOf(fs.toArray(new java.util.concurrent.CompletableFuture[0])).thenApply(v -> {
            synchronized (parts) { return parts.stream().flatMapToInt(java.util.Arrays::stream).toArray(); }
        });
    }

    @Override
    public org.domi.furnace.api.nbt.NbtCompound savedDragonFight(World world) {
        var d = world(world).savedDragonFight();
        return d == null ? null : ApiNbt.toApi(d);
    }

    @Override
    public boolean claimWorld(World world) { return org.domi.furnace.server.world.RegionBorrow.claimAll(world(world)); }
}
