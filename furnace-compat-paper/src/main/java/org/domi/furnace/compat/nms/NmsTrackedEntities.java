package org.domi.furnace.compat.nms;

import it.unimi.dsi.fastutil.ints.AbstractInt2ObjectMap;
import it.unimi.dsi.fastutil.objects.AbstractObjectSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.entity.Entity;

/**
 * 바닐라 {@code ChunkMap.entityMap}(엔티티 번호 → 추적 보기, 2026-12-18)의 서버 보기. 바닐라처럼 이 레벨에 들어와 있는 엔티티 가운데 추적되는 것
 * (추적 거리 0 인 것과 플러그인이 {@code ChunkMap#removeEntity} 로 뺀 것은 없다)만 담는다. 값은 {@link ChunkMap.TrackedEntity}(번호로 같음을 본다).
 * 넣기·빼기는 서버가 엔티티를 레벨에 넣고 뺄 때 스스로 한다. 플러그인은 자기가 만든 추적기({@code new TrackedEntity(…)} 나 그 하위 클래스)를 {@link #put} 으로
 * 바꿔 끼울 수 있다(2026-12-27): 서버 추적기는 그 엔티티에서 손을 떼고, 바닐라처럼 틱마다 그 추적기의 {@code updatePlayer} 와 {@code ServerEntity.sendChanges} 를
 * 엔티티를 가진 스레드에서 부른다. 플레이어의 추적기는 보는 쪽 region 이 나눠 맡아 바꿔 끼울 수 없다(UnsupportedOperationException).
 * 찾기({@code get})는 {@code ServerLevel#getEntity(int)} 의 스레드 규칙, 크기·훑기는 Bukkit 월드 엔티티 목록 사본.
 */
public final class NmsTrackedEntities extends AbstractInt2ObjectMap<ChunkMap.TrackedEntity> {

    private final ChunkMap map;

    /** 플러그인이 끼운 추적기 하나. */
    private static final class Own {
        final ChunkMap.TrackedEntity tracker;
        volatile org.domi.furnace.api.sched.ScheduledTask task;

        Own(ChunkMap.TrackedEntity tracker) { this.tracker = tracker; }
    }

    private final java.util.concurrent.ConcurrentHashMap<Integer, Own> own = new java.util.concurrent.ConcurrentHashMap<>();

    public NmsTrackedEntities(ChunkMap map) { this.map = map; }

    /** 플러그인 추적기를 끼운다. 이 지도에서 얻은 서버 추적기를 도로 넣으면 원래대로 돌아간다. 전에 있던 추적기를 돌려준다. */
    @Override
    public ChunkMap.TrackedEntity put(int id, ChunkMap.TrackedEntity tracker) {
        Entity e = tracker.furnaceEntity();
        if (e.getId() != id || map.level.getEntity(id) != e) throw new UnsupportedOperationException("ChunkMap.entityMap: a tracker can only be put under the id of its own entity, and that entity has to be in this level");
        if (e instanceof net.minecraft.server.level.ServerPlayer) throw new UnsupportedOperationException("ChunkMap.entityMap: the tracker of a player cannot be replaced, the regions of the viewers share that work");
        ChunkMap.TrackedEntity before = get(id);
        if (tracker == before) return before;
        if (!tracker.furnaceOwn()) {
            dropOwn(id);
            map.furnaceTracking(e, org.domi.furnace.api.internal.Internals.TRACKER_ATTACH, "ChunkMap.entityMap#put");
            return before;
        }
        Own now = new Own(tracker), old = own.put(id, now);
        if (old != null) stop(old);
        else map.furnaceTracking(e, org.domi.furnace.api.internal.Internals.TRACKER_DETACH, "ChunkMap.entityMap#put");
        now.task = e.furnaceHandleOrNull().entityScheduler().runAtFixedRate(() -> tick(id, now), () -> retire(id, now), 1, 1);
        if (now.task == null) retire(id, now);   // 그 사이 사라졌다
        return before;
    }

    /** 플러그인이 끼운 추적기를 빼고 보던 사람에게 지운다. 끼운 것이 없으면 거짓(호환 모듈 전용). */
    public boolean dropOwn(int id) {
        Own o = own.remove(id);
        if (o == null) return false;
        stop(o);
        return true;
    }

    private static void stop(Own o) {
        if (o.task != null) o.task.cancel();
        o.tracker.broadcastRemoved();
        o.tracker.seenBy.clear();
    }

    private void retire(int id, Own o) {
        if (own.remove(id, o)) stop(o);
    }

    /** 바닐라 ChunkMap 틱의 한 엔티티 몫: 둘레 플레이어를 다시 정하고 바뀐 것을 보낸다. 엔티티를 가진 스레드. */
    private void tick(int id, Own o) {
        if (own.get(id) != o) return;
        ChunkMap.TrackedEntity t = o.tracker;
        if (t.furnaceEntity().isRemoved() || t.furnaceEntity().level() != map.level) {
            retire(id, o);
            return;
        }
        for (var c : t.seenBy) {   // 바닐라: 접속을 끊거나 다른 월드로 간 플레이어는 ChunkMap#removeEntity 가 모든 추적기에서 뺀다
            var p = c.getPlayer();
            if (p.level() != map.level || p.connection != c || p.hasDisconnected()) t.removePlayer(p);
        }
        t.updatePlayers(map.level.players());
        int[] changed = org.domi.furnace.compat.CompatInternals.get().takeDirtyData(t.furnaceEntity().furnaceHandleOrNull());
        if (changed.length > 0 && t.furnaceEntity().getEntityData() instanceof NmsWorldEntityData data) data.serverWrote(changed);
        t.serverEntity.sendChanges();
    }

    private static boolean tracked(Entity e) { return ChunkMap.furnaceIsTracked(e); }

    @Override
    public ChunkMap.TrackedEntity get(int id) {
        Own o = own.get(id);
        if (o != null) return o.tracker;
        Entity e = map.level.getEntity(id);
        if (e == null || !tracked(e)) return defRetValue;
        return map.furnaceTracked(e);
    }

    /** 추적 보기를 만들지 않고 본다(보기의 serverEntity 는 처음 만들 때 엔티티를 읽는다 — 키만 볼 때는 엔티티 읽기 규칙을 타지 않게). */
    @Override
    public boolean containsKey(int id) {
        if (own.containsKey(id)) return true;
        Entity e = map.level.getEntity(id);
        return e != null && tracked(e);
    }

    private List<Entity> all() {
        List<Entity> out = new ArrayList<>();
        for (org.bukkit.entity.Entity e : map.level.getWorld().getEntities()) {
            Entity handle = ((org.bukkit.craftbukkit.entity.CraftEntity) e).getHandle();
            if (own.containsKey(handle.getId()) || tracked(handle)) out.add(handle);
        }
        return out;
    }

    @Override
    public int size() { return all().size(); }

    @Override
    public ObjectSet<Entry<ChunkMap.TrackedEntity>> int2ObjectEntrySet() {
        return new AbstractObjectSet<>() {
            @Override
            public ObjectIterator<Entry<ChunkMap.TrackedEntity>> iterator() {
                var it = all().iterator();
                return new ObjectIterator<>() {
                    @Override public boolean hasNext() { return it.hasNext(); }

                    @Override public Entry<ChunkMap.TrackedEntity> next() {
                        Entity e = it.next();
                        return new BasicEntry<>(e.getId(), null) {   // 값(추적 보기)은 물을 때 만든다 — 키만 훑으면 엔티티를 읽지 않는다
                            @Override
                            public ChunkMap.TrackedEntity getValue() {
                                if (value == null) {
                                    Own o = own.get(e.getId());
                                    value = o != null ? o.tracker : map.furnaceTracked(e);
                                }
                                return value;
                            }
                        };
                    }
                };
            }

            @Override public int size() { return NmsTrackedEntities.this.size(); }
        };
    }
}
