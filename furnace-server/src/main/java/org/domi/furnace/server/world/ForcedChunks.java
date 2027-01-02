// 바닐라 TicketStorage 의 저장분("chunks" → <차원 폴더>/data/chunks.dat, gzip {data:{tickets:[{type, chunk_pos:[x,z], level, ticks_left}…]}, DataVersion}):
// 저장되는 티켓은 /forceload(forced)와 포털(portal) 둘뿐이다. 1.21.4 의 {Forced:[long…]} 는 DataUpgrade 가 이 꼴로 올린다.
// 안의 키는 바닐라 ChunkPos.asLong(x 가 아래 32비트, z 가 위 32비트)이라 목록 정렬 순서가 바닐라와 같다.
package org.domi.furnace.server.world;

import org.domi.furnace.api.GameVersion;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.TicketStorage")
public final class ForcedChunks {
    private static final Logger LOG = LoggerFactory.getLogger(ForcedChunks.class);
    private static final int DATA_VERSION = GameVersion.DATA_VERSION;
    private static final String FORCED = "minecraft:forced", PORTAL = "minecraft:portal";
    /** FULL 의 티켓 레벨 — 저장된 level 은 이 값에서 반경을 뺀 것. */
    private static final int FULL_LEVEL = 33;
    /** 바닐라 ChunkMap.FORCED_TICKET_LEVEL. */
    private static final int FORCED_LEVEL = 31;
    /** 바닐라 TicketType.PORTAL 을 거는 반경. */
    static final int PORTAL_RADIUS = 3;

    /** 파일에서 읽어 아직 다시 걸지 않은 포털 티켓. */
    record SavedPortal(long key, int radius, long ticksLeft) {}

    private final Path file;
    private final LongTable<Boolean> chunks = new LongTable<>();
    private volatile boolean dirty;
    private final java.util.concurrent.atomic.AtomicLong version = new java.util.concurrent.atomic.AtomicLong();
    private final Object writeLock = new Object();

    // 살아 있는 포털 티켓: 가운데 청크 → 끝나는 게임 틱. 저장 때 남은 틱(ticks_left)으로 바꿔 적는다
    private final java.util.concurrent.ConcurrentHashMap<Long, Long> portals = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.List<SavedPortal> pending = new java.util.ArrayList<>();
    private volatile java.util.function.LongSupplier clock = () -> 0L;

    private ForcedChunks(Path file) { this.file = file; }

    void clock(java.util.function.LongSupplier gameTime) { clock = gameTime; }

    /** 포털 티켓을 걸었다(바닐라처럼 같은 청크에 다시 걸면 남은 틱이 되돌아간다). */
    void portal(int x, int z, long until) {
        portals.merge(asLong(x, z), until, Math::max);
        dirty = true;
    }

    /** 읽어 둔 포털 티켓을 한 번만 돌려준다(다시 거는 쪽: World.startTicking). */
    java.util.List<SavedPortal> takeSavedPortals() {
        synchronized (pending) {
            var out = java.util.List.copyOf(pending);
            pending.clear();
            return out;
        }
    }

    /** 파일 없이 메모리에서만. */
    public static ForcedChunks detached() { return new ForcedChunks(null); }

    /** <차원 폴더>/data/chunks.dat 을 읽는다(없거나 깨졌으면 빈 집합). */
    public static ForcedChunks open(Path dimensionDir) {
        ForcedChunks f = new ForcedChunks(dimensionDir.resolve("data").resolve("chunks.dat"));
        f.load();
        return f;
    }

    /** 바닐라 ChunkPos.asLong. */
    public static long asLong(int x, int z) { return (long) x & 0xFFFFFFFFL | ((long) z & 0xFFFFFFFFL) << 32; }

    public static int xOf(long key) { return (int) key; }

    public static int zOf(long key) { return (int) (key >> 32); }

    private void load() {
        if (file == null || !Files.isRegularFile(file)) return;
        try (InputStream in = Files.newInputStream(file)) {
            NbtCompound root = org.domi.furnace.server.datafix.DataUpgrade.upgrade(org.domi.furnace.server.datafix.DataUpgrade.Kind.FORCED_CHUNKS, NbtIo.readGzip(in), "chunks.dat");
            NbtCompound data = root.contains("data") ? root.getCompound("data") : root;
            if (!data.contains("tickets")) return;
            for (Object o : data.getList("tickets").items()) {
                // 바닐라 코덱처럼 읽을 수 없는 항목만 버린다
                if (!(o instanceof NbtCompound t) || !(t.tags().get("chunk_pos") instanceof int[] pos) || pos.length != 2) continue;
                long key = asLong(pos[0], pos[1]);
                if (FORCED.equals(t.getString("type"))) chunks.put(key, true);
                else if (PORTAL.equals(t.getString("type"))) {
                    long left = t.tags().get("ticks_left") instanceof Number n ? n.longValue() : 0L;
                    pending.add(new SavedPortal(key, Math.max(0, FULL_LEVEL - t.getInt("level")), left));
                }
            }
        } catch (org.domi.furnace.server.world.anvil.UnsupportedDataVersionException e) {
            throw e;   // 옛 판 올림 실패 — 빈 값으로 시작해 덮지 않는다
        } catch (IOException | RuntimeException e) {
            LOG.warn(Lang.t("forced.read-failed"), e);
        }
    }

    public boolean contains(int x, int z) { return chunks.containsKey(asLong(x, z)); }

    public int size() { return chunks.size(); }

    /** 집합이 바뀔 때마다 는다(바뀐 뒤에). */
    long version() { return version.get(); }

    /** 정렬한 키 목록(바닐라 목록 출력 순서: 부호 있는 long 오름차순). */
    public long[] sortedKeys() {
        long[] a = chunks.keys();
        java.util.Arrays.sort(a);
        return a;
    }

    /** 바닐라 ServerLevel.setChunkForced 의 집합 부분: 바뀌었으면 참. */
    public boolean set(int x, int z, boolean forced) {
        boolean changed = forced ? chunks.put(asLong(x, z), true) == null : chunks.remove(asLong(x, z)) != null;
        if (changed) {
            version.incrementAndGet();
            dirty = true;
        }
        return changed;
    }

    /** 바뀐 것이 있으면 chunks.dat 을 쓴다. 포털 티켓이 남아 있는 동안은 남은 틱이 바뀌므로 늘 바뀐 것이다. */
    public void saveIfDirty() {
        if (file == null || !dirty) return;
        synchronized (writeLock) {
            dirty = false;
            org.domi.furnace.server.net.io.nbt.NbtList tickets = new org.domi.furnace.server.net.io.nbt.NbtList(NbtIo.TAG_COMPOUND);
            for (long k : sortedKeys()) tickets.add(ticket(FORCED, k, FORCED_LEVEL, 0L));
            long now = clock.getAsLong();
            portals.values().removeIf(until -> until < now);
            portals.forEach((k, until) -> tickets.add(ticket(PORTAL, k, FULL_LEVEL - PORTAL_RADIUS, until - now)));
            synchronized (pending) {
                for (SavedPortal p : pending) tickets.add(ticket(PORTAL, p.key(), FULL_LEVEL - p.radius(), p.ticksLeft()));
            }
            if (!portals.isEmpty()) dirty = true;
            NbtCompound data = new NbtCompound();
            if (!tickets.items().isEmpty()) data.putList("tickets", tickets);   // 빈 목록은 바닐라처럼 적지 않는다
            NbtCompound root = new NbtCompound();
            root.putCompound("data", data);
            root.putInt("DataVersion", DATA_VERSION);
            try {
                Files.createDirectories(file.getParent());
                Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
                try (OutputStream os = Files.newOutputStream(tmp)) {
                    NbtIo.writeGzip(os, root, "");
                }
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                dirty = true;
                LOG.error(Lang.t("forced.save-failed"), e);
            }
        }
    }

    private static NbtCompound ticket(String type, long key, int level, long ticksLeft) {
        NbtCompound t = new NbtCompound();
        t.putString("type", type);
        t.putIntArray("chunk_pos", new int[] {xOf(key), zOf(key)});
        t.putInt("level", level);
        if (ticksLeft != 0L) t.putLong("ticks_left", ticksLeft);   // 바닐라 코덱은 기본값 0 을 적지 않는다
        return t;
    }
}
