package org.domi.furnace.compat.shimgen.o3;

import ca.spottedleaf.concurrentutil.util.Priority;
import ca.spottedleaf.moonrise.patches.chunk_system.io.MoonriseRegionFileIO;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.storage.ChunkStorage;
import net.minecraft.world.level.chunk.storage.IOWorker;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import org.bukkit.Bukkit;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/** 디스크 저장소 — shim 쪽. {@link RegionStorageShellTest} 가 따로 된 로더에서 부른다. Paper 몸통에만 있는 멤버는 반사로 부른다. */
public final class ShimRegionStorageProbe {
    private ShimRegionStorageProbe() {}

    private static final List<String> OUT = new ArrayList<>();

    static void check(String what, Object expected, Object actual) {
        if (!Objects.deepEquals(expected, actual)) OUT.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    @SuppressWarnings("unchecked")
    static <T> T call(Object self, Class<?> owner, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = owner.getDeclaredMethod(name, types);
        m.setAccessible(true);
        try {
            return (T) m.invoke(self, args);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Exception x) throw x;
            throw e;
        }
    }

    static RegionFile open(Path file, RegionFileVersion v) throws Exception {
        return RegionFile.class.getConstructor(RegionStorageInfo.class, Path.class, Path.class, RegionFileVersion.class, boolean.class)
                .newInstance(new RegionStorageInfo("probe", Level.OVERWORLD, "chunk"), file, file.getParent(), v, false);
    }

    static byte[] bytes(int n, long seed) {
        byte[] b = new byte[n];
        new Random(seed).nextBytes(b);
        return b;
    }

    static void write(RegionFile f, ChunkPos pos, byte[] data) throws Exception {
        try (DataOutputStream out = f.getChunkDataOutputStream(pos)) {
            out.write(data);
        }
    }

    static byte[] read(RegionFile f, ChunkPos pos) throws Exception {
        try (var in = f.getChunkDataInputStream(pos)) {
            return in == null ? null : in.readAllBytes();
        }
    }

    static CompoundTag tag(ChunkPos pos, String mark) {
        CompoundTag t = new CompoundTag();
        t.putInt("DataVersion", org.domi.furnace.api.GameVersion.DATA_VERSION);
        t.putInt("xPos", pos.x);
        t.putInt("zPos", pos.z);
        t.putString("probe", mark);
        return t;
    }

    static String mark(CompoundTag t) { return t == null ? null : t.getStringOr("probe", ""); }

    public static List<String> run() {
        OUT.clear();
        FurnaceTestServer server = null;
        Path tmp = null;
        try {
            tmp = Files.createTempDirectory("region-storage-probe");
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).multiWorld(true).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            pluginFiles(tmp);
            pluginStorages(tmp);
            serverWorld();
            versions();
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            OUT.add("threw: " + sw);
        } finally {
            if (server != null) server.close();
            if (tmp != null) deleteAll(tmp);
        }
        return List.copyOf(OUT);
    }

    private static void deleteAll(Path dir) {
        try (var s = Files.walk(dir)) {
            for (Path p : s.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
        } catch (IOException ignored) {
            // 임시 폴더
        }
    }

    /** 플러그인이 연 지역 파일: 서버의 anvil 구현과 서로 읽고 쓴다(같은 바닐라 형식). */
    private static void pluginFiles(Path tmp) throws Exception {
        Path file = tmp.resolve("r.0.-1.mca");
        ChunkPos a = new ChunkPos(3, -2), b = new ChunkPos(4, -2), big = new ChunkPos(5, -2);
        byte[] small = bytes(5000, 1), text = "region ".repeat(900).getBytes(), huge = bytes(300 * 4096, 2);
        try (RegionFile f = open(file, RegionFileVersion.VERSION_NONE)) {
            check("path", file, f.getPath());
            check("no chunk yet", false, f.hasChunk(a));
            check("no stream yet", null, f.getChunkDataInputStream(a));
            write(f, a, small);
            write(f, big, huge);
            check("has chunk", true, f.hasChunk(a));
            check("exists", true, f.doesChunkExist(a));
            check("round trip", small, read(f, a));
            check("external round trip", huge, read(f, big));
            f.flush();
        }
        check("external file", true, Files.isRegularFile(tmp.resolve("c.5.-2.mcc")));
        check("sector aligned", 0L, Files.size(file) % 4096);
        try (var srv = new org.domi.furnace.server.world.anvil.RegionFile(file)) {
            check("server reads the plugin's chunk", small, srv.readChunk(3, -2));
            check("server reads the plugin's external chunk", huge, srv.readChunk(5, -2));
            srv.writeChunk(4, -2, text);
        }
        for (RegionFileVersion v : List.of(RegionFileVersion.VERSION_GZIP, RegionFileVersion.VERSION_LZ4)) {
            try (RegionFile f = open(file, v)) {
                check("plugin reads the server's chunk", text, read(f, b));
                write(f, a, text);
                check("compression " + v.getId(), text, read(f, a));
            }
            try (var srv = new org.domi.furnace.server.world.anvil.RegionFile(file)) {
                check("server reads compression " + v.getId(), text, srv.readChunk(3, -2));
            }
        }
        try (RegionFile f = open(file, RegionFileVersion.VERSION_DEFLATE)) {
            f.clear(big);
            f.clear(a);
            check("cleared", false, f.hasChunk(big));
            check("cleared stream", null, f.getChunkDataInputStream(a));
        }
        check("external file removed", false, Files.exists(tmp.resolve("c.5.-2.mcc")));
        try (var srv = new org.domi.furnace.server.world.anvil.RegionFile(file)) {
            check("server sees the clear", null, srv.readChunk(3, -2));
            check("server keeps the rest", text, srv.readChunk(4, -2));
        }
    }

    /** 플러그인이 자기 폴더로 만든 저장소들(ChunkStorage·SimpleRegionStorage·IOWorker). */
    private static void pluginStorages(Path tmp) throws Exception {
        var info = new RegionStorageInfo("probe", Level.OVERWORLD, "chunk");
        Path region = tmp.resolve("own").resolve("region");
        ChunkPos pos = new ChunkPos(40, -7), none = new ChunkPos(900, 900);
        ChunkStorage cs = new ChunkStorage(info, region, net.minecraft.util.datafix.DataFixers.getDataFixer(), false);
        CompletableFuture<Void> w = call(cs, ChunkStorage.class, "write", new Class<?>[] {ChunkPos.class, java.util.function.Supplier.class}, pos, (java.util.function.Supplier<CompoundTag>) () -> tag(pos, "own"));
        w.get(60, TimeUnit.SECONDS);
        CompletableFuture<Optional<CompoundTag>> r = call(cs, ChunkStorage.class, "read", new Class<?>[] {ChunkPos.class}, pos);
        check("own chunk storage", "own", mark(r.get(60, TimeUnit.SECONDS).orElse(null)));
        r = call(cs, ChunkStorage.class, "read", new Class<?>[] {ChunkPos.class}, none);
        check("own chunk storage, missing", true, r.get(60, TimeUnit.SECONDS).isEmpty());
        // Paper: 좌표가 다른 청크 NBT 는 거절 — 1.21.3 은 던지지 않고 실패한 future 를 준다
        CompletableFuture<Void> wrong = call(cs, ChunkStorage.class, "write", new Class<?>[] {ChunkPos.class, java.util.function.Supplier.class}, pos,
                (java.util.function.Supplier<CompoundTag>) () -> tag(none, "wrong"));
        check("mismatched coordinates", IllegalArgumentException.class, wrong.isCompletedExceptionally() ? wrong.exceptionNow().getClass() : null);
        check("storage info", info, call(cs, ChunkStorage.class, "storageInfo", new Class<?>[0]));
        call(cs, ChunkStorage.class, "flushWorker", new Class<?>[0]);
        check("own file", true, Files.isRegularFile(region.resolve("r.1.-1.mca")));
        cs.close();

        Path data = tmp.resolve("own").resolve("data");
        var simple = new SimpleRegionStorage(info, data, net.minecraft.util.datafix.DataFixers.getDataFixer(), false, net.minecraft.util.datafix.DataFixTypes.POI_CHUNK);
        w = call(simple, SimpleRegionStorage.class, "write", new Class<?>[] {ChunkPos.class, CompoundTag.class}, pos, tag(pos, "worker"));
        r = call(simple, SimpleRegionStorage.class, "read", new Class<?>[] {ChunkPos.class}, pos);
        check("pending write is visible", "worker", mark(r.get(60, TimeUnit.SECONDS).orElse(null)));
        w.get(60, TimeUnit.SECONDS);
        CompletableFuture<Void> sync = call(simple, SimpleRegionStorage.class, "synchronize", new Class<?>[] {boolean.class}, true);
        sync.get(60, TimeUnit.SECONDS);
        check("worker file", true, Files.isRegularFile(data.resolve("r.1.-1.mca")));
        check("no old chunk around", false, call(simple.worker, IOWorker.class, "isOldChunkAround", new Class<?>[] {ChunkPos.class, int.class}, pos, 1));
        simple.close();
        try (var srv = new org.domi.furnace.server.world.anvil.RegionFile(data.resolve("r.1.-1.mca"))) {
            check("server reads the worker's file", nbt(tag(pos, "worker")), srv.readChunk(40, -7));
        }
    }

    static byte[] nbt(CompoundTag t) throws IOException {
        var out = new ByteArrayOutputStream();
        NbtIo.write(t, new DataOutputStream(out));
        return out.toByteArray();
    }

    /** 서버 월드의 저장소는 서버가 쥔 같은 파일이다. */
    private static void serverWorld() throws Exception {
        CraftWorld world = (CraftWorld) new WorldCreator("store").type(WorldType.FLAT).createWorld();
        ServerLevel level = world.getHandle();
        var fw = world.furnaceHandle();
        ChunkPos pos = new ChunkPos(50, -40), far = new ChunkPos(4000, 4000), second = new ChunkPos(51, -40);
        for (ChunkPos p : List.of(pos, second)) check("generated", true, fw.loadChunkAsync(p.x, p.z, true).get(60, TimeUnit.SECONDS));
        var sw = ((org.domi.furnace.server.plugin.WorldHandle) fw).handle();
        for (CompletableFuture<Void> f : sw.flushAll()) f.get(60, TimeUnit.SECONDS);
        var map = level.getChunkSource().chunkMap;
        RegionFileStorage st = map.moonrise$getRegionStorage();
        Path folder = fw.folder().toAbsolutePath().normalize().resolve("region");

        CompoundTag stored = st.read(pos);
        check("stored status", "minecraft:full", stored.getString("Status"));
        check("same as the chunk map read", map.read(pos).get(60, TimeUnit.SECONDS).orElseThrow(), stored);
        check("never saved", null, st.read(far));
        check("no region file for a read", null, st.moonrise$getRegionFileIfExists(far.x, far.z));
        check("no file made", false, Files.exists(folder.resolve("r.125.125.mca")));
        RegionFile file = st.getRegionFile(pos);
        check("region file path", folder.resolve("r.1.-2.mca"), file.getPath().toAbsolutePath().normalize());
        check("one object per region", true, file == st.getRegionFile(second));
        check("has the chunk", true, file.hasChunk(pos));
        check("exists", true, file.doesChunkExist(pos));
        check("does not have", false, file.hasChunk(new ChunkPos(60, -40)));
        check("raw bytes are the same nbt", stored, NbtIo.read(file.getChunkDataInputStream(pos)));

        // 저장소로 쓴 값을 서버가 읽고, 다른 청크는 그대로다
        CompoundTag changed = stored.copy();
        changed.putString("probe", "by storage");
        st.write(pos, changed);
        check("server reads the write", "by storage", sw.readStoredAsync(0, pos.x, pos.z).get(60, TimeUnit.SECONDS).getString("probe"));
        write(file, second, nbt(tag(second, "by file")));
        check("read back through the storage", "by file", mark(st.read(second)));
        map.write(second, () -> tag(second, "by map"));
        map.flushWorker();
        check("chunk map write", "by map", mark(st.read(second)));
        st.write(second, null);
        check("removed", false, file.hasChunk(second));
        check("removed for the server", null, sw.readStoredAsync(0, second.x, second.z).get(60, TimeUnit.SECONDS));
        check("the other chunk stays", "by storage", mark(st.read(pos)));
        st.flush();
        file.flush();
        file.close();   // 서버의 파일은 닫히지 않는다
        check("still open", "by storage", mark(st.read(pos)));
        st.close();
        check("still open after closing the storage", "by storage", mark(st.read(pos)));
        check("chunk map owns the poi manager", level.getPoiManager(), call(map, map.getClass(), "getPoiManager", new Class<?>[0]));

        // 관심 지점 저장소
        var poi = level.getPoiManager();
        ChunkPos p = new ChunkPos(-9, 12);
        check("poi: nothing stored", null, MoonriseRegionFileIO.loadData(level, p.x, p.z, MoonriseRegionFileIO.RegionFileType.POI_DATA, Priority.NORMAL));
        MoonriseRegionFileIO.scheduleSave(level, p.x, p.z, tag(p, "poi"), MoonriseRegionFileIO.RegionFileType.POI_DATA);
        check("poi: read after write", "poi", mark(MoonriseRegionFileIO.loadData(level, p.x, p.z, MoonriseRegionFileIO.RegionFileType.POI_DATA, Priority.NORMAL)));
        check("poi storage", "poi", mark(poi.moonrise$getRegionStorage().read(p)));
        check("poi: on the server", "poi", sw.readStoredAsync(1, p.x, p.z).get(60, TimeUnit.SECONDS).getString("probe"));
        check("poi: no pending work", false, call(poi, net.minecraft.world.level.chunk.storage.SectionStorage.class, "hasWork", new Class<?>[0]));

        // moonrise 저장 길: 세 종류, 뒤에 부른 읽기가 앞선 저장을 본다
        for (var type : List.of(MoonriseRegionFileIO.RegionFileType.ENTITY_DATA, MoonriseRegionFileIO.RegionFileType.POI_DATA)) {
            MoonriseRegionFileIO.scheduleSave(level, 7, 7, tag(new ChunkPos(7, 7), type.name()), type);
            check("scheduled save", type.name(), mark(MoonriseRegionFileIO.loadData(level, 7, 7, type, Priority.BLOCKING)));
            MoonriseRegionFileIO.scheduleSave(level, 7, 7, null, type, Priority.HIGH);
            check("scheduled removal", null, MoonriseRegionFileIO.loadData(level, 7, 7, type, Priority.BLOCKING));
        }
        MoonriseRegionFileIO.flush(net.minecraft.server.MinecraftServer.getServer());
        MoonriseRegionFileIO.flushRegionStorages(level);

        // 월드를 내린 뒤 파일이 온전한가(서버와 같은 파일을 따로 연 곳이 없다)
        check("unloaded", true, Bukkit.unloadWorld(world, false));
        try (var srv = new org.domi.furnace.server.world.anvil.RegionFile(folder.resolve("r.1.-2.mca"))) {
            check("on disk", nbt(changed), srv.readChunk(pos.x, pos.z));
            check("removed on disk", null, srv.readChunk(second.x, second.z));
        }
        try {
            st.getRegionFile(new ChunkPos(-500, 0));
            OUT.add("a region file of an unloaded world was handed out");
        } catch (Exception expected) {
            // 저장소가 닫혔다
        }
    }

    private static void versions() throws Exception {
        check("server default", RegionFileVersion.VERSION_DEFLATE, RegionFileVersion.getSelected());
        var configure = MethodHandles.publicLookup().unreflect(RegionFileVersion.class.getMethod("configure", String.class));
        try {
            configure.invokeWithArguments("lz4");
            check("configured", RegionFileVersion.VERSION_LZ4, RegionFileVersion.getSelected());
            configure.invokeWithArguments("no such kind");
            check("unknown names change nothing", RegionFileVersion.VERSION_LZ4, RegionFileVersion.getSelected());
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
        check("Paper's own format setting", RegionFileVersion.VERSION_DEFLATE, RegionFileVersion.getCompressionFormat());
        check("all kinds", 5, RegionFileVersion.VERSIONS.size());
    }
}
