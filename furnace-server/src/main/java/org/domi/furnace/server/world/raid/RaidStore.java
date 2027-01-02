// 바닐라 Raids 의 저장(SavedData "raids" → world/data/raids.dat, gzip {data:{raids:[...], next_id, tick}, DataVersion}).
// Furnace 는 습격을 region 레벨마다 들고 있으므로 월드 하나에 이 저장소 하나를 두고:
//   - 읽기: 파일의 습격을 중심 청크별로 보류해 두었다가, 그 청크가 어느 region 에 올라올 때 그 레벨로 넘긴다(claim).
//   - 저장: 각 region 이 제 스레드에서 습격 스냅샷을 올리고(publish), 모은 것을 한 파일로 쓴다. 끝난 습격은 지운다(forget).
//   - 중심 청크가 내려가면 습격을 다시 보류로 돌린다(park) — 바닐라는 메모리에 남겨 비활성으로 두는 것과 같은 효과.
// 차이: Tick 은 region 들의 Raids 틱 중 최댓값(바닐라는 차원 하나의 틱 수). 바닐라는 이 값을 setDirty 주기에만 쓴다.
// 번호: 바닐라처럼 next_id 는 마지막으로 준 번호이고 새 번호는 ++(첫 습격 2).
package org.domi.furnace.server.world.raid;

import org.domi.furnace.api.GameVersion;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RaidStore {
    private static final Logger LOG = LoggerFactory.getLogger(RaidStore.class);
    private static final int DATA_VERSION = GameVersion.DATA_VERSION;

    private final Path file;
    private final AtomicInteger nextId = new AtomicInteger(1);
    private final AtomicInteger tick = new AtomicInteger();
    /** 번호 → 마지막 스냅샷(보류 중인 것 포함). 저장은 이 값들을 번호 순으로 쓴다. */
    private final Map<Integer, NbtCompound> snapshots = new ConcurrentHashMap<>();
    /** 중심 청크 키 → 아직 어느 레벨에도 올라가지 않은 습격. */
    private final Map<Long, List<NbtCompound>> pending = new ConcurrentHashMap<>();
    private volatile boolean dirty;
    private final Object writeLock = new Object();

    private RaidStore(Path file) { this.file = file; }

    /** 파일 없이 메모리에서만(테스트·단독 레벨). */
    public static RaidStore detached() { return new RaidStore(null); }

    /** world/data/raids.dat 을 읽는다(없거나 깨졌으면 빈 저장소). */
    public static RaidStore open(Path worldDir) { return open(worldDir, "raids"); }

    /** 차원 폴더의 data/<fileId>.dat(바닐라 Raids.getFileId: 엔드는 raids_end, 그 밖은 raids). */
    public static RaidStore open(Path dimensionDir, String fileId) {
        RaidStore s = new RaidStore(dimensionDir.resolve("data").resolve(fileId + ".dat"));
        s.load();
        return s;
    }

    private static long key(int cx, int cz) { return (long) cx << 32 | cz & 0xFFFFFFFFL; }

    private void load() {
        if (file == null) return;
        if (!Files.isRegularFile(file)) { dirty = true; return; }   // 바닐라 Raids() 는 setDirty — 새 월드도 빈 raids.dat 을 쓴다
        try (InputStream in = Files.newInputStream(file)) {
            NbtCompound root = org.domi.furnace.server.datafix.DataUpgrade.upgrade(org.domi.furnace.server.datafix.DataUpgrade.Kind.RAIDS, NbtIo.readGzip(in), file.getFileName().toString());
            NbtCompound data = root.contains("data") ? root.getCompound("data") : root;
            loadData(data);
        } catch (org.domi.furnace.server.world.anvil.UnsupportedDataVersionException e) {
            throw e;   // 옛 판 올림 실패 — 빈 값으로 시작해 덮지 않는다
        } catch (IOException | RuntimeException e) {
            LOG.warn(Lang.t("raids.read-failed"), e);
        }
    }

    /** Raids.CODEC 읽기: raids·next_id·tick. */
    void loadData(NbtCompound data) {
        nextId.set(data.contains("next_id") ? data.getIntOr0("next_id") : 1);
        tick.set(data.getIntOr0("tick"));
        if (data.tags().get("raids") instanceof NbtList list) {
            for (Object o : list.items()) {
                if (!(o instanceof NbtCompound r)) continue;
                snapshots.put(r.getIntOr0("id"), r);
                var center = Raid.centerOf(r);
                pending.computeIfAbsent(key(center.x() >> 4, center.z() >> 4), k -> new ArrayList<>()).add(r);
            }
        }
    }

    /** Raids.save. */
    public NbtCompound saveData() {
        NbtCompound data = new NbtCompound();
        NbtList list = new NbtList(NbtIo.TAG_COMPOUND);
        for (NbtCompound r : new TreeMap<>(snapshots).values()) list.add(r);
        if (list.size() > 0) data.putList("raids", list);   // optionalFieldOf: 빈 목록은 쓰지 않는다
        data.putInt("next_id", nextId.get());
        data.putInt("tick", tick.get());
        return data;
    }

    /** Raids.getUniqueId: ++next_id. */
    public int nextId() {
        dirty = true;
        return nextId.incrementAndGet();
    }

    int tick() { return tick.get(); }

    void reportTick(int t) { tick.accumulateAndGet(t, Math::max); }

    /** 그 청크가 중심인 보류 습격을 꺼낸다(없으면 빈 목록). */
    List<NbtCompound> claim(int cx, int cz) {
        List<NbtCompound> l = pending.remove(key(cx, cz));
        return l == null ? List.of() : l;
    }

    /** 습격을 보류로 돌린다(중심 청크가 내려갈 때). */
    void park(Raid r) {
        NbtCompound tag = r.save();
        snapshots.put(r.id(), tag);
        pending.computeIfAbsent(key(r.center().x() >> 4, r.center().z() >> 4), k -> new ArrayList<>()).add(tag);
        dirty = true;
    }

    /** 레벨에 있는 습격의 최신 스냅샷을 올린다(그 region 스레드에서 뜬 것). */
    void publish(Raid r) {
        snapshots.put(r.id(), r.save());
        dirty = true;
    }

    /** 끝난(멈춘) 습격을 지운다. */
    void forget(int id) {
        if (snapshots.remove(id) != null) dirty = true;
    }

    /** 이 번호의 습격을 저장소가 아는가(레벨에 있거나 보류 중). */
    public boolean knows(int id) { return snapshots.containsKey(id); }

    /** 보류 중인 습격 수(테스트용). */
    public int pendingCount() {
        int n = 0;
        for (List<NbtCompound> l : pending.values()) n += l.size();
        return n;
    }

    /** 바뀐 것이 있으면 raids.dat 을 쓴다. 어느 스레드에서든(스냅샷은 region 스레드에서 이미 올라와 있어야 한다). */
    public void saveIfDirty() {
        if (file == null || !dirty) return;
        synchronized (writeLock) {
            dirty = false;
            NbtCompound root = new NbtCompound();
            root.putCompound("data", saveData());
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
                LOG.error(Lang.t("raids.save-failed"), e);
            }
        }
    }
}
