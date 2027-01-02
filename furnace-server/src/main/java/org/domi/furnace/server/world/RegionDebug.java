// 바닐라 LevelDebugSynchronizers + TrackingDebugSynchronizer: 디버그 구독자에게 보낼 값. region 스레드가 틱 끝에 부른다.
// 바닐라는 레벨마다 출처 표를 두지만 여기서는 마지막으로 보낸 값을 출처 객체(DebugCache)에, 받은 범위를 플레이어(DebugView)에 둔다 —
// region 이 나뉘고 합쳐져도 옮길 것이 없다. 켜진 종류가 없으면 volatile 하나만 읽고 끝난다.
package org.domi.furnace.server.world;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.BeehiveBlockEntity;
import org.domi.furnace.server.block.entity.BlockEntity;
import org.domi.furnace.server.debug.DebugCache;
import org.domi.furnace.server.debug.DebugKind;
import org.domi.furnace.server.debug.DebugSources;
import org.domi.furnace.server.debug.DebugSubscribers;
import org.domi.furnace.server.debug.DebugValues;
import org.domi.furnace.server.debug.DebugView;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.play.DebugBlockValue;
import org.domi.furnace.server.net.protocol.play.DebugChunkValue;
import org.domi.furnace.server.net.protocol.play.DebugEntityValue;
import org.domi.furnace.server.net.protocol.play.DebugEventPacket;
import org.domi.furnace.server.world.poi.PoiManager;
import org.domi.furnace.server.world.poi.PoiRecord;

@VanillaPort({"net.minecraft.util.debug.LevelDebugSynchronizers", "net.minecraft.util.debug.TrackingDebugSynchronizer"})
final class RegionDebug {
    private static final int BLOCK_KINDS = DebugKind.BEE_HIVES.bit() | DebugKind.RAIDS.bit() | DebugKind.STRUCTURES.bit();

    private final World world;
    private final RegionLevel level;
    private final DebugSubscribers subs;
    /** 캐시를 가진 적 있는 세대. */
    private int polledEpoch = -1;

    RegionDebug(World world, RegionLevel level, DebugSubscribers subs) {
        this.world = world;
        this.level = level;
        this.subs = subs;
    }

    DebugSubscribers subscribers() { return subs; }

    void tick(java.util.Collection<Player> players) {
        if (subs.enabled() == 0) return;
        int union = 0;
        Set<ChunkPos> chunks = new HashSet<>();
        for (Player p : players) {
            int mask = subs.maskFor(p) & ~DebugKind.DEDICATED_SERVER_TICK_TIME.bit();
            if (mask == 0) {
                p.debugView = null;
                continue;
            }
            union |= mask;
            DebugView view = p.debugView;
            if (view == null || view.level != level.world() || polledEpoch != subs.epoch()) {
                view = p.debugView = new DebugView();
                view.level = level.world();
            }
            int added = mask & ~view.mask;
            view.mask = mask;
            Set<Object> seen = new HashSet<>();
            for (ChunkPos cp : p.loadedChunks()) {
                ChunkColumn col = level.listenerChunk(cp.x(), cp.z());
                if (col == null || !world.chunkReceived(cp, p)) continue;
                chunks.add(cp);
                seen.add(cp);
                int m = view.chunks.add(cp) ? mask : added;
                if (m != 0) initialChunk(p, cp, col, m);
            }
            view.chunks.retainAll(seen);
            Set<Integer> ids = new HashSet<>();
            for (Entity e : level.entities().all()) {
                if (e.tracker == null || !e.tracker.isSeenBy(p)) continue;
                ids.add(e.id());
                int m = view.entities.add(e.id()) ? mask : added;
                if (m != 0) initialEntity(p, e, m);
            }
            view.entities.retainAll(ids);
        }
        polledEpoch = subs.epoch();
        if ((union & DebugSources.ENTITY_KINDS) != 0) pollEntities(union & DebugSources.ENTITY_KINDS);
        if ((union & BLOCK_KINDS) != 0) {
            for (ChunkPos cp : chunks) pollChunk(cp, level.listenerChunk(cp.x(), cp.z()), union);
        }
    }

    private void initialChunk(Player p, ChunkPos cp, ChunkColumn col, int mask) {
        DebugCache c = col.debugCache;
        if (c != null && c.epoch == subs.epoch()) {
            for (DebugKind k : new DebugKind[] {DebugKind.RAIDS, DebugKind.STRUCTURES}) {
                if ((mask & k.bit()) != 0 && c.last[k.ordinal()] != null) p.send(new DebugChunkValue(cp.x(), cp.z(), k, c.last[k.ordinal()]));
            }
        }
        if ((mask & DebugKind.BEE_HIVES.bit()) != 0) {
            for (BlockEntity be : col.blockEntities().values()) {
                DebugCache b = be.debugCache;
                if (b != null && b.epoch == subs.epoch() && b.last[DebugKind.BEE_HIVES.ordinal()] != null) {
                    p.send(new DebugBlockValue(be.pos(), DebugKind.BEE_HIVES, b.last[DebugKind.BEE_HIVES.ordinal()]));
                }
            }
        }
        boolean pois = (mask & DebugKind.POIS.bit()) != 0, village = (mask & DebugKind.VILLAGE_SECTIONS.bit()) != 0;
        if (!pois && !village) return;
        List<PoiRecord> records = new ArrayList<>();
        level.poiManager().getInChunk(t -> true, cp.x(), cp.z(), PoiManager.Occupancy.ANY, records::add);
        for (PoiRecord r : records) {
            if (pois) p.send(new DebugBlockValue(r.pos(), DebugKind.POIS, poi(r)));
            if (village) forEachSectionAround(r.pos(), (center, isVillage) ->
                    p.send(new DebugBlockValue(center, DebugKind.VILLAGE_SECTIONS, isVillage ? DebugValues.Unit.INSTANCE : null)));
        }
    }

    private void initialEntity(Player p, Entity e, int mask) {
        DebugCache c = e.debugCache;
        if (c == null || c.epoch != subs.epoch()) return;
        for (DebugKind k : DebugKind.values()) {
            if ((mask & DebugSources.ENTITY_KINDS & k.bit()) != 0 && c.last[k.ordinal()] != null) {
                p.send(new DebugEntityValue(e.id(), k, c.last[k.ordinal()]));
            }
        }
    }

    private void pollEntities(int kinds) {
        for (Entity e : level.entities().all()) {
            if (e.tracker == null) continue;
            if (e.tracker.seenByCount() == 0) {   // dropEntity: 아무도 안 보면 기억을 버린다
                e.debugCache = null;
                continue;
            }
            for (DebugKind k : DebugKind.values()) {
                if ((kinds & k.bit()) == 0) continue;
                DebugValues.Value v = DebugSources.of(level, e, k);
                if (v == null && (e.debugCache == null || e.debugCache.last[k.ordinal()] == null)) continue;
                DebugCache c = e.debugCache = DebugCache.of(e.debugCache, subs.epoch());
                if (java.util.Objects.equals(v, c.last[k.ordinal()])) continue;
                c.last[k.ordinal()] = v;
                sendToViewers(e, k, new DebugEntityValue(e.id(), k, v));
            }
        }
    }

    private void pollChunk(ChunkPos cp, ChunkColumn col, int kinds) {
        if ((kinds & DebugKind.STRUCTURES.bit()) != 0 && col.structures().ownStarts().length != 0) {
            List<DebugValues.Structure> list = new ArrayList<>();
            for (var ref : col.structures().ownStarts()) {
                list.add(new DebugValues.Structure(ints(ref.box()), ints(ref.pieces())));
            }
            chunkValue(cp, col, DebugKind.STRUCTURES, new DebugValues.Structures(list));
        }
        if ((kinds & DebugKind.RAIDS.bit()) != 0) {
            chunkValue(cp, col, DebugKind.RAIDS, new DebugValues.Raids(level.raids().centersIn(cp.x(), cp.z())));
        }
        if ((kinds & DebugKind.BEE_HIVES.bit()) == 0) return;
        for (BlockEntity be : col.blockEntities().values()) {
            if (!(be instanceof BeehiveBlockEntity hive)) continue;
            DebugValues.Value v = hive(hive);
            DebugCache c = be.debugCache = DebugCache.of(be.debugCache, subs.epoch());
            int i = DebugKind.BEE_HIVES.ordinal();
            if (v.equals(c.last[i])) continue;
            c.last[i] = v;
            sendToChunk(cp, DebugKind.BEE_HIVES, new DebugBlockValue(be.pos(), DebugKind.BEE_HIVES, v));
        }
    }

    private void chunkValue(ChunkPos cp, ChunkColumn col, DebugKind k, DebugValues.Value v) {
        DebugCache c = col.debugCache = DebugCache.of(col.debugCache, subs.epoch());
        if (v.equals(c.last[k.ordinal()])) return;
        c.last[k.ordinal()] = v;
        sendToChunk(cp, k, new DebugChunkValue(cp.x(), cp.z(), k, v));
    }

    private static List<Integer> ints(int[] a) { return java.util.Arrays.stream(a).boxed().toList(); }

    private DebugValues.Hive hive(BeehiveBlockEntity be) {
        int state = be.blockState();
        String name = org.domi.furnace.server.block.Blocks.get().nameOfState(state);
        return new DebugValues.Hive(org.domi.furnace.server.item.ItemContext.id("minecraft:block", name), be.getOccupantCount(),
                BeehiveBlockEntity.getHoneyLevel(state), be.isSedated(level));
    }

    private static DebugValues.Poi poi(PoiRecord r) {
        return new DebugValues.Poi(r.pos(), org.domi.furnace.server.item.ItemContext.id("minecraft:point_of_interest_type", r.type().name()),
                r.freeTickets());
    }

    private void forEachSectionAround(Pos pos, java.util.function.BiConsumer<Pos, Boolean> out) {
        int sx = pos.x() >> 4, sy = pos.y() >> 4, sz = pos.z() >> 4;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                for (int k = -1; k <= 1; k++) {
                    Pos center = new Pos((sx + j) * 16 + 8, (sy + k) * 16 + 8, (sz + i) * 16 + 8);
                    out.accept(center, level.poiManager().isVillage(center));
                }
            }
        }
    }

    // ------------------------------------------------------------------ 보내기

    private void sendToChunk(int cx, int cz, DebugKind k, Packet packet) { sendToChunk(new ChunkPos(cx, cz), k, packet); }

    private void sendToChunk(ChunkPos cp, DebugKind k, Packet packet) {
        for (Player p : world.subscribers(cp)) {
            if ((subs.maskFor(p) & k.bit()) != 0 && world.chunkReceived(cp, p)) p.send(packet);
        }
    }

    private void sendToViewers(Entity e, DebugKind k, Packet packet) {
        if (e.tracker == null) return;
        e.tracker.forEachViewer(p -> {
            if ((subs.maskFor(p) & k.bit()) != 0) p.send(packet);
        });
    }

    void blockValue(Pos pos, DebugKind k, DebugValues.Value v) {
        if (subs.wants(k)) sendToChunk(pos.x() >> 4, pos.z() >> 4, k, new DebugBlockValue(pos, k, v));
    }

    void entityValue(Entity e, DebugKind k, DebugValues.Value v) {
        if (subs.wants(k)) sendToViewers(e, k, new DebugEntityValue(e.id(), k, v));
    }

    void event(Pos pos, DebugKind k, DebugValues.Value v) {
        if (subs.wants(k)) sendToChunk(pos.x() >> 4, pos.z() >> 4, k, new DebugEventPacket(k, v));
    }

    /** dropPoi·registerPoi·updatePoi: POI 와 둘레 마을 구역. record 가 null 이면 지워진 것. */
    void poiChanged(Pos pos, PoiRecord record, boolean village) {
        if (subs.wants(DebugKind.POIS)) blockValue(pos, DebugKind.POIS, record == null ? null : poi(record));
        if (village && subs.wants(DebugKind.VILLAGE_SECTIONS)) {
            forEachSectionAround(pos, (center, isVillage) ->
                    blockValue(center, DebugKind.VILLAGE_SECTIONS, isVillage ? DebugValues.Unit.INSTANCE : null));
        }
    }
}
