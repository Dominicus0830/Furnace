package org.domi.furnace.compat.shimgen.o3;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 차원 저장 데이터(2026-12-17) — shim 쪽. {@link LevelStorageShellTest} 가 따로 된 로더에서 부른다. 플러그인 저장 데이터를 만들고 서버를 닫아
 * (서버 저장 차례) {@code <차원 폴더>/data/<이름>.dat} 로 쓰이게 한다 — 파일은 바깥 시험이 읽는다. 서버가 주인인 이름 거절·따로 떨어진 저장소도 본다.
 */
public final class ShimDataStorageProbe {
    private ShimDataStorageProbe() {}

    /** 시험용 저장 데이터 — 정수 하나. {@code save(CompoundTag, Provider)} 는 Paper 추상 메서드를 껍데기에서 구현한다. */
    public static final class Counter extends SavedData {
        int value;

        public Counter() {}

        public static Counter load(CompoundTag tag, HolderLookup.Provider registries) {
            Counter c = new Counter();
            c.value = tag.getIntOr("value", 0);
            return c;
        }

        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putInt("value", value);
            return tag;
        }
    }

    /** 바깥 시험이 정한 서버 폴더(닫은 뒤 파일을 본다). */
    public static final String DIR = "furnace.test.dataStorageDir";

    static final SavedData.Factory<Counter> FACTORY = new SavedData.Factory<>(Counter::new, Counter::load, null);

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    static void setDirty(SavedData d) throws Throwable {
        java.lang.invoke.MethodHandles.publicLookup().findVirtual(d.getClass(), "setDirty", java.lang.invoke.MethodType.methodType(void.class)).invoke(d);
    }

    static String refusal(String what, Runnable r) {
        try {
            r.run();
            return what + ": not refused";
        } catch (RuntimeException t) {
            return t.getClass().getSimpleName().startsWith("Unsupported") ? null : what + ": threw " + t;
        }
    }

    public static List<String> run() {
        List<String> out = new ArrayList<>();
        FurnaceTestServer server = null;
        try {
            server = FurnaceTestServer.builder().directory(Path.of(System.getProperty(DIR))).failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            CraftWorld w = (CraftWorld) Compat.world(server.overworld());
            DimensionDataStorage storage = w.getHandle().getChunkSource().getDataStorage();
            check(out, "same storage", true, storage == w.getHandle().getChunkSource().getDataStorage());
            Path data = server.overworld().folder().resolve("data");
            System.setProperty(DIR + ".data", data.toString());

            Counter c = storage.computeIfAbsent(FACTORY, "probe_counter");
            check(out, "computeIfAbsent keeps one object", true, c == storage.computeIfAbsent(FACTORY, "probe_counter"));
            c.value = 42;
            setDirty(c);
            // 서버가 주인인 이름
            String r;
            if ((r = refusal("get raids", () -> storage.get(FACTORY, "raids"))) != null) out.add(r);
            if ((r = refusal("set map_0", () -> storage.set("map_0", new Counter()))) != null) out.add(r);
            if ((r = refusal("computeIfAbsent scoreboard", () -> storage.computeIfAbsent(FACTORY, "scoreboard"))) != null) out.add(r);
            if ((r = refusal("command storage", () -> storage.get(FACTORY, "command_storage_minecraft"))) != null) out.add(r);

            // 따로 떨어진 저장소(폴더 없음): 캐시만
            var scratch = new DimensionDataStorage(null, null, w.getHandle().registryAccess());
            Counter s = scratch.computeIfAbsent(FACTORY, "probe_scratch");
            check(out, "scratch cache", true, s == scratch.get(FACTORY, "probe_scratch"));
            scratch.furnaceSaveNow();

            // 서버 저장 차례(시험 서버는 닫을 때 flushAll 로 저장한다) — 파일 내용은 바깥 시험이 읽어 본다(Paper 의 NBT 읽기 몸통은 아직 막혀 있다)
            server.close();
            server = null;
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            out.add("threw: " + sw);
        } finally {
            if (server != null) server.close();
        }
        return out;
    }
}
