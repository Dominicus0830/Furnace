package org.domi.furnace.compat.nms;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.GameEventListenerRegistry;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.level.gameevent.PositionSourceType;
import net.minecraft.world.phys.Vec3;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.internal.LevelInternals.GameEventTap;

/**
 * 로드된 청크 한 구역의 게임 이벤트 듣는 이 목록(바닐라 {@code EuclideanGameEventListenerRegistry}, 2026-12-23): 서버 목록의 보기다. 플러그인이 넣은 듣는 이는
 * 서버가 진동을 퍼뜨릴 때 바닐라 차례로 함께 부르고(그 청크를 가진 region 스레드), 청크가 내려가면 사라진다. 서버의 스컬크·알레이·워든도 목록에 보인다.
 */
public record NmsGameEventRegistry(ServerLevel level, int chunkX, int sectionY, int chunkZ) implements GameEventListenerRegistry {

    private <R> R owned(String what, Supplier<R> task) {
        return NmsOwner.call(NmsEffects.world(level, what), chunkX << 4, NmsOwner.CHUNK_LEVEL, chunkZ << 4, what, task);
    }

    private List<GameEventTap> taps() { return NmsLevels.bridge().gameEventTapsNow(level.getWorld().furnaceHandle(), chunkX, sectionY, chunkZ); }

    private void change(GameEventListener listener, boolean add, String what) {
        GameEventTap tap = listener instanceof ServerSide s ? s.tap : new PluginSide(level, listener);
        owned(what, () -> NmsLevels.bridge().gameEventTapNow(level.getWorld().furnaceHandle(), chunkX, sectionY, chunkZ, tap, add));
    }

    @Override
    public boolean isEmpty() { return owned("GameEventListenerRegistry#isEmpty", this::taps).isEmpty(); }

    @Override
    public void register(GameEventListener listener) { change(listener, true, "GameEventListenerRegistry#register"); }

    @Override
    public void unregister(GameEventListener listener) { change(listener, false, "GameEventListenerRegistry#unregister"); }

    @Override
    public boolean visitInRangeListeners(Holder<GameEvent> event, Vec3 pos, GameEvent.Context context, ListenerVisitor visitor) {
        return owned("GameEventListenerRegistry#visitInRangeListeners", () -> {
            boolean any = false;
            for (GameEventTap t : taps()) {
                GameEventListener l = t instanceof PluginSide p ? p.listener : new ServerSide(t);
                Vec3 at = l.getListenerSource().getPosition(level).orElse(null);
                if (at == null || BlockPos.containing(at).distSqr(BlockPos.containing(pos)) > (double) (l.getListenerRadius() * l.getListenerRadius())) continue;
                visitor.visit(l, at);
                any = true;
            }
            return any;
        });
    }

    /** 플러그인의 듣는 이를 서버에 넘기는 꼴. */
    private record PluginSide(ServerLevel level, GameEventListener listener) implements GameEventTap {

        @Override public boolean equals(Object o) { return o instanceof PluginSide p && p.listener.equals(listener); }

        @Override public int hashCode() { return listener.hashCode(); }

        @Override
        public double[] position() {
            Vec3 v = listener.getListenerSource().getPosition(level).orElse(null);
            return v == null ? null : new double[] {v.x, v.y, v.z};
        }

        @Override public int radius() { return listener.getListenerRadius(); }

        @Override public boolean byDistance() { return listener.getDeliveryMode() == GameEventListener.DeliveryMode.BY_DISTANCE; }

        @Override
        public boolean handle(String event, double x, double y, double z, Entity source, int state) {
            var from = source == null ? null : ((org.bukkit.craftbukkit.entity.CraftEntity) org.domi.furnace.compat.paper.Compat.entity(source)).getHandle();
            return listener.handleGameEvent(level, holder(event), new GameEvent.Context(from, state < 0 ? null : NmsChunks.state(state)), new Vec3(x, y, z));
        }

        @Override public String toString() { return listener.toString(); }
    }

    /** 서버의 듣는 이(스컬크·알레이·워든)를 플러그인에 보이는 꼴. */
    private record ServerSide(GameEventTap tap) implements GameEventListener, PositionSource {

        @Override public PositionSource getListenerSource() { return this; }

        @Override
        public Optional<Vec3> getPosition(Level level) {
            double[] p = tap.position();
            return p == null ? Optional.empty() : Optional.of(new Vec3(p[0], p[1], p[2]));
        }

        @Override
        public PositionSourceType<? extends PositionSource> getType() {
            throw new UnsupportedNmsCall("PositionSource#getType", "this listener belongs to the server; only its position is exposed");
        }

        @Override public int getListenerRadius() { return tap.radius(); }

        @Override
        public GameEventListener.DeliveryMode getDeliveryMode() {
            return tap.byDistance() ? GameEventListener.DeliveryMode.BY_DISTANCE : GameEventListener.DeliveryMode.UNSPECIFIED;
        }

        @Override
        public boolean handleGameEvent(ServerLevel level, Holder<GameEvent> event, GameEvent.Context context, Vec3 pos) {
            String name = event.unwrapKey().orElseThrow(() -> new UnsupportedNmsCall("GameEventListener#handleGameEvent", "the game event has no registry key")).location().toString();
            var source = context.sourceEntity();
            return tap.handle(name, pos.x, pos.y, pos.z, source == null ? null : source.furnaceHandleOrNull(),
                    context.affectedState() == null ? -1 : context.affectedState().furnaceStateId());
        }
    }

    private static final Map<String, Holder<GameEvent>> HOLDERS = new ConcurrentHashMap<>();

    /** 이벤트 이름 → 등록표 묶음(Paper 의 GameEvent 코덱이 서버 등록표에서 찾는다). */
    private static Holder<GameEvent> holder(String name) {
        return HOLDERS.computeIfAbsent(name, n -> {
            var ops = net.minecraft.server.MinecraftServer.getServer().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
            return GameEvent.CODEC.parse(ops, net.minecraft.nbt.StringTag.valueOf(n)).getOrThrow(m -> new IllegalStateException("unknown game event " + n + ": " + m));
        });
    }
}
