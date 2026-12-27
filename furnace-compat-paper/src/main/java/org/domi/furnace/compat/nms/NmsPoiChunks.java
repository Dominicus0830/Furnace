package org.domi.furnace.compat.nms;

import io.papermc.paper.util.WorldUtil;
import io.papermc.paper.chunk.system.poi.PoiChunk;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiSection;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.level.ChunkPos;

/**
 * 청크 하나의 관심 지점을 Paper {@link PoiChunk}·{@link PoiSection} 으로(2026-12-22). 관심 지점은 서버가 청크마다 들고 있어 구역은 만들 때의 사본이고, 구역에 한
 * 변경(더하기·빼기·자리 잡기·놓기)은 바뀔 때마다 그 차이만 서버에 옮긴다. 안 올라온 청크는 저장된 것을 읽고, 바꾸면 그 저장에 쓴다.
 */
public final class NmsPoiChunks {

    private NmsPoiChunks() {}

    private record Key(ServerLevel level, int x, int z) {}

    /** 지금 스레드의 포털 찾기 한 번 동안 읽은 청크({@link #during}). 그 밖은 null. */
    private static final ThreadLocal<Map<Key, PoiChunk>> READ = new ThreadLocal<>();

    /** task 동안 {@link #of} 가 같은 청크를 다시 읽지 않는다 — 포털 찾기는 구역마다 물어 한 청크를 수십 번 본다(Paper 는 읽은 PoiChunk 를 들고 있다). */
    static <T> T during(java.util.function.Supplier<T> task) {
        if (READ.get() != null) return task.get();
        READ.set(new HashMap<>());
        try {
            return task.get();
        } finally {
            READ.remove();
        }
    }

    /** 그 청크의 관심 지점: 올라와 있으면 지금 것, 아니면 저장된 것. */
    public static PoiChunk of(ServerLevel level, int x, int z) {
        var read = READ.get();
        if (read == null) return now(level, x, z);
        return read.computeIfAbsent(new Key(level, x, z), k -> now(level, x, z));
    }

    private static PoiChunk now(ServerLevel level, int x, int z) {
        PoiChunk c = loaded(level, x, z);
        return c != null ? c : stored(level, x, z);
    }

    /** 올라온 청크의 관심 지점, 안 올라와 있으면 null. 주인 스레드가 아니면 넘겨서 읽는다. */
    public static PoiChunk loaded(ServerLevel level, int x, int z) {
        if (!level.getChunkSource().hasChunk(x, z)) return null;
        PoiManager poi = level.getPoiManager();
        return build(level, x, z, poi.getInChunk(t -> true, new ChunkPos(x, z), PoiManager.Occupancy.ANY).toList(), (chunk, y, before) -> sync(poi, chunk.getSection(y), before));
    }

    /** 저장된 관심 지점(없으면 빈 것). 읽지 못하면 Paper 처럼 오류를 남기고 빈 것. */
    public static PoiChunk stored(ServerLevel level, int x, int z) {
        PoiManager poi = level.getPoiManager();
        List<PoiRecord> records = List.of();
        try {
            CompoundTag saved = poi.read(new ChunkPos(x, z));
            if (saved != null) records = records(PoiChunk.parse(level, x, z, saved));
        } catch (java.io.IOException | RuntimeException e) {
            NmsChunkLoads.failed(level, x, z, e);
        }
        return build(level, x, z, records, (chunk, y, before) -> {
            try {
                poi.write(new ChunkPos(x, z), chunk.save());
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
    }

    private interface Changed {
        void changed(PoiChunk chunk, int sectionY, Map<BlockPos, PoiRecord> before);
    }

    private static List<PoiRecord> records(PoiChunk c) {
        List<PoiRecord> out = new java.util.ArrayList<>();
        for (int y = c.minSection; y <= c.maxSection; y++) {
            PoiSection s = c.getSection(y);
            if (s != null) s.getRecords(t -> true, PoiManager.Occupancy.ANY).forEach(out::add);
        }
        return out;
    }

    private static PoiChunk build(ServerLevel level, int x, int z, List<PoiRecord> records, Changed to) {
        int min = WorldUtil.getMinSection(level), max = WorldUtil.getMaxSection(level);
        PoiSection[] sections = new PoiSection[max - min + 1];
        PoiChunk chunk = new PoiChunk(level, x, z, min, max, sections);
        boolean[] ready = {false};
        @SuppressWarnings({"unchecked", "rawtypes"})
        Map<BlockPos, PoiRecord>[] before = new Map[sections.length];
        for (int i = 0; i < sections.length; i++) {
            int at = i;
            sections[i] = new PoiSection(() -> {
                if (!ready[0]) return;
                to.changed(chunk, min + at, before[at]);
                before[at] = copy(sections[at]);
            });
        }
        for (PoiRecord r : records) {
            int i = SectionPos.blockToSectionCoord(r.getPos().getY()) - min;
            if (i < 0 || i >= sections.length) continue;
            sections[i].add(r.getPos(), r.getPoiType());
            int used = r.getPoiType().value().maxTickets() - r.getFreeTickets();
            if (used > 0) sections[i].getRecords(t -> true, PoiManager.Occupancy.ANY).filter(n -> n.getPos().equals(r.getPos())).findFirst()
                    .ifPresent(n -> PoiManager.furnaceUse(n, used));
        }
        for (int i = 0; i < sections.length; i++) before[i] = copy(sections[i]);
        ready[0] = true;
        return chunk;
    }

    /** 구역의 지금 값(남은 자리 포함) 사본. */
    private static Map<BlockPos, PoiRecord> copy(PoiSection s) {
        Map<BlockPos, PoiRecord> out = new HashMap<>();
        s.getRecords(t -> true, PoiManager.Occupancy.ANY).forEach(r -> {
            PoiRecord c = new PoiRecord(r.getPos(), r.getPoiType(), () -> {});
            PoiManager.furnaceUse(c, r.getPoiType().value().maxTickets() - r.getFreeTickets());
            out.put(r.getPos(), c);
        });
        return out;
    }

    /** before 에서 지금 구역까지의 차이를 서버에 옮긴다. */
    private static void sync(PoiManager poi, PoiSection section, Map<BlockPos, PoiRecord> before) {
        Map<BlockPos, PoiRecord> now = copy(section);
        for (var e : before.entrySet()) if (!now.containsKey(e.getKey())) poi.remove(e.getKey());
        for (var e : now.entrySet()) {
            BlockPos pos = e.getKey();
            Holder<PoiType> type = e.getValue().getPoiType();
            PoiRecord was = before.get(pos);
            int free = was == null ? type.value().maxTickets() : was.getFreeTickets();
            if (was == null || !was.getPoiType().equals(type)) {
                if (was != null) poi.remove(pos);
                poi.add(pos, type);
                free = type.value().maxTickets();
            }
            for (; free > e.getValue().getFreeTickets(); free--) poi.take(t -> true, (t, p) -> p.equals(pos), pos, 1);
            for (; free < e.getValue().getFreeTickets(); free++) poi.release(pos);
        }
    }
}
