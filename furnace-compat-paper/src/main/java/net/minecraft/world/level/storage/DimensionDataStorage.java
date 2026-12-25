package net.minecraft.world.level.storage;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PushbackInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;

/**
 * 바닐라 차원 저장 데이터(data/*.dat) 묶음(Mojang 이름, {@code ServerChunkCache#getDataStorage}). 플러그인이 만든 저장 데이터는 Paper 처럼 여기 캐시에 두고,
 * <b>서버가 그 차원의 저장 데이터를 쓸 때 같은 차례에서</b> {@code <차원 폴더>/data/<이름>.dat} 로 쓴다({@code ChunkInternals#onSavedDataSave} —
 * 자동 저장·/save-all·월드 저장·내리기·종료). 서버가 쓰는 이름(습격·지도·idcounts·점수판·명령 저장소·난수열·강제 청크·furnace_*)은 서버 객체가
 * 주인이라 여기서 읽거나 쓰지 않는다 — 같은 파일을 두 곳이 쓰지 않게 거절한다.
 * <p>
 * 읽기: 지금 판 이상으로 쓴 파일은 바닐라와 같은 값이다(자료 고침은 같은 판이면 아무 일도 안 한다). 옛 판 파일은 호환 계층에 고침 표가 없어
 * 읽지 않고 그 이름을 막는다(새로 만들어 덮어쓰지 않게 파일은 그대로 남는다).
 * <p>
 * 따로 떨어진 레벨(FAWE 임시 레벨)은 폴더가 없다 — 캐시만 있고 파일을 읽거나 쓰지 않는다.
 */
public class DimensionDataStorage implements AutoCloseable {

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(DimensionDataStorage.class);

    /** 서버가 쓰는 저장 데이터 이름(앞붙이는 {@link #serverOwned}). */
    private static final Set<String> SERVER_IDS = Set.of("raids", "raids_end", "idcounts", "scoreboard", "random_sequences", "chunks");

    /** 바닐라 이름 → 저장 데이터 캐시(읽어 봤는데 파일이 없으면 빈 Optional — 바닐라와 같다). */
    public final Map<String, Optional<SavedData>> cache = Collections.synchronizedMap(new HashMap<>());
    private final HolderLookup.Provider registries;
    private final Path dataFolder;
    private CompletableFuture<?> pendingWriteFuture = CompletableFuture.completedFuture(null);
    /** 옛 판으로 쓰여 읽지 못한 이름 — 새로 만들거나 덮어쓰지 않는다. */
    private final Set<String> unreadable = ConcurrentHashMap.newKeySet();

    /**
     * 바닐라 생성자. 서버 월드는 그 차원의 data 폴더, 따로 떨어진 레벨은 null(호환 모듈). 자료 고침기는 쓰지 않는다 — 호환 계층에 저장 데이터 고침 표가 없어
     * 옛 판 파일은 읽지 않는다(위 설명).
     */
    public DimensionDataStorage(Path dataFolder, com.mojang.datafixers.DataFixer fixerUpper, HolderLookup.Provider registries) {
        this.dataFolder = dataFolder;
        this.registries = registries;
    }

    /** 서버가 주인인 이름인가. */
    public static boolean serverOwned(String id) {
        return SERVER_IDS.contains(id) || id.startsWith("map_") || id.startsWith("command_storage_") || id.startsWith("furnace_");
    }

    private static void refuseServerOwned(String id) {
        if (serverOwned(id)) {
            throw new UnsupportedNmsCall("DimensionDataStorage " + id,
                    "this saved data is kept by the server (raids, maps, scoreboard, command storage, random sequences, forced chunks)");
        }
    }

    private Path getDataFile(String id) {
        if (dataFolder == null) throw new UnsupportedNmsCall("DimensionDataStorage " + id, "a standalone level keeps no saved data files");
        return dataFolder.resolve(id + ".dat");
    }

    /** 바닐라 computeIfAbsent: 있으면(캐시·파일) 그것, 없으면 새로 만들어 캐시에 둔다(다음 저장 때 쓴다). */
    public <T extends SavedData> T computeIfAbsent(SavedData.Factory<T> type, String id) {
        synchronized (cache) {
            T t = get(type, id);
            if (t != null) return t;
            if (unreadable.contains(id)) {
                throw new UnsupportedNmsCall("DimensionDataStorage " + id, "the saved data file was written by an older version and cannot be upgraded here");
            }
            T created = type.constructor().get();
            set(id, created);
            return created;
        }
    }

    /** 바닐라 get: 캐시, 없으면 파일에서 한 번 읽는다(파일이 없거나 못 읽으면 null). */
    @SuppressWarnings("unchecked")
    public <T extends SavedData> T get(SavedData.Factory<T> type, String id) {
        refuseServerOwned(id);
        synchronized (cache) {
            Optional<SavedData> data = cache.get(id);
            if (data == null) {
                data = Optional.ofNullable(readSavedData(type.deserializer(), type.type(), id));
                cache.put(id, data);
            }
            return (T) data.orElse(null);
        }
    }

    private <T extends SavedData> T readSavedData(java.util.function.BiFunction<CompoundTag, HolderLookup.Provider, T> reader, DataFixTypes fixTypes, String id) {
        if (dataFolder == null) return null;
        try {
            if (Files.exists(getDataFile(id))) {
                CompoundTag tag = readTagFromDisk(id, fixTypes, net.minecraft.SharedConstants.WORLD_VERSION);
                return reader.apply(tag.getCompound("data"), registries);
            }
        } catch (Exception e) {
            LOGGER.error("Error loading saved data: {}", id, e);
        }
        return null;
    }

    /** 바닐라 set: 캐시에 두고 바뀐 것으로 표시한다(다음 저장 때 쓴다). */
    public void set(String id, SavedData data) {
        refuseServerOwned(id);
        if (unreadable.contains(id)) {
            throw new UnsupportedNmsCall("DimensionDataStorage " + id, "the saved data file was written by an older version and cannot be upgraded here");
        }
        cache.put(id, Optional.of(data));
        data.setDirty();
    }

    /**
     * 바닐라 readTagFromDisk: gzip 이든 아니든 읽는다. 쓴 판이 목표 판보다 옛것이면 고침 표가 없어 읽지 않는다(그 이름을 막는다 — 위 설명).
     */
    public CompoundTag readTagFromDisk(String id, DataFixTypes dataFixTypes, int currentSaveVersion) throws IOException {
        refuseServerOwned(id);
        CompoundTag tag;
        try (InputStream in = Files.newInputStream(getDataFile(id)); PushbackInputStream push = new PushbackInputStream(new java.io.BufferedInputStream(in), 2)) {
            if (isGzip(push)) {
                tag = NbtIo.readCompressed(push, NbtAccounter.unlimitedHeap());
            } else {
                try (DataInputStream data = new DataInputStream(push)) {
                    tag = NbtIo.read(data);
                }
            }
        }
        int version = tag.contains("DataVersion", 99) ? tag.getInt("DataVersion") : 1343;
        if (version < currentSaveVersion) {
            unreadable.add(id);
            throw new IOException("saved data " + id + " was written by data version " + version + " (current " + currentSaveVersion
                    + ") and cannot be upgraded here; the file is left as it is");
        }
        return tag;
    }

    private static boolean isGzip(PushbackInputStream in) throws IOException {
        byte[] head = new byte[2];
        int n = in.read(head, 0, 2);
        boolean gzip = n == 2 && (head[1] & 0xFF) << 8 == 0x8B00 && (head[0] & 0xFF) == 0x1F;
        if (n > 0) in.unread(head, 0, n);
        return gzip;
    }

    /** 서버 저장 차례에 부른다(호환 모듈 전용) — 바뀐 플러그인 저장 데이터를 쓰고 끝날 때까지 기다린다. */
    public void furnaceSaveNow() { saveAndJoin(); }

    /** 바닐라 scheduleSave: 바뀐 저장 데이터를 지금 태그로 만들어 두고, 앞선 쓰기가 끝난 뒤 파일마다 따로 쓴다. */
    public CompletableFuture<?> scheduleSave() {
        Map<Path, CompoundTag> tags = new java.util.LinkedHashMap<>();
        synchronized (cache) {
            cache.forEach((id, data) -> {
                if (dataFolder != null && data.isPresent() && data.get().isDirty()) tags.put(getDataFile(id), save(data.get()));
            });
        }
        if (tags.isEmpty()) return CompletableFuture.completedFuture(null);
        synchronized (this) {
            pendingWriteFuture = pendingWriteFuture.thenCompose(v -> CompletableFuture.allOf(
                    tags.entrySet().stream().map(e -> CompletableFuture.runAsync(() -> write(e.getKey(), e.getValue()), IO)).toArray(CompletableFuture[]::new)));
            return pendingWriteFuture;
        }
    }

    private CompoundTag save(SavedData data) {
        try {
            return (CompoundTag) Lib.SAVE.invoke(data, registries);
        } catch (RuntimeException | Error t) {
            throw t;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    /** 바닐라 SavedData.save(Provider) — 몸통은 전체 껍데기가 Paper 것으로 합친다(손 shim 에는 없다). 껍데기 없는 축소 빌드면 처음 쓸 때 거절한다. */
    private static final class Lib {
        private Lib() {}

        static final java.lang.invoke.MethodHandle SAVE = find();

        private static java.lang.invoke.MethodHandle find() {
            try {
                return java.lang.invoke.MethodHandles.publicLookup().findVirtual(SavedData.class, "save",
                        java.lang.invoke.MethodType.methodType(CompoundTag.class, HolderLookup.Provider.class));
            } catch (ReflectiveOperationException e) {
                throw new UnsupportedNmsCall("SavedData#save", "saved data bodies come from the full shell jar");
            }
        }
    }

    private static void write(Path path, CompoundTag tag) {
        try {
            Files.createDirectories(path.getParent());
            NbtIo.writeCompressed(tag, path);
        } catch (IOException e) {
            LOGGER.error("Could not save data to {}", path.getFileName(), e);
        }
    }

    /** 바닐라 saveAndJoin: 다 쓸 때까지 기다린다. */
    public void saveAndJoin() { scheduleSave().join(); }

    @Override
    public void close() { saveAndJoin(); }

    /** 바닐라 Dimension-Data-IO-Worker 풀 자리 — 놀면 스레드가 사라진다. */
    private static final java.util.concurrent.Executor IO = pool();

    private static java.util.concurrent.Executor pool() {
        var n = new java.util.concurrent.atomic.AtomicInteger(1);
        return java.util.concurrent.Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "Dimension-Data-IO-Worker-" + n.getAndIncrement());
            t.setDaemon(true);
            return t;
        });
    }
}
