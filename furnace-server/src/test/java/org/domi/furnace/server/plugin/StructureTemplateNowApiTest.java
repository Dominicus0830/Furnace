// 떼어 낸 구조물 템플릿 API(Bukkit StructureManager·Structure 의 몸): 지금 스레드에서 채우기·놓기, 저장소 넣기·빼기(같은 객체), 영속 데이터, 소유 스레드 검사.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.api.persistence.PersistentDataType;
import org.domi.furnace.api.structure.PlaceOptions;
import org.domi.furnace.api.structure.Template;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StructureTemplateNowApiTest {

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        host = core.plugins();
        core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"),
                org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        ChunkPos c = new ChunkPos(0, 0);
        core.world().submitAtChunk(c, r -> r.chunkAtBlocking(c)).get(30, TimeUnit.SECONDS);
    }

    @AfterEach
    void tearDown() throws Exception {
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    private org.domi.furnace.api.world.World api() { return host.world("minecraft:overworld"); }

    /** 청크 (0,0) 의 region 스레드에서 돌린다. */
    private <T> T onRegion(Supplier<T> body) throws Exception {
        return core.world().submitAtChunk(new ChunkPos(0, 0), r -> body.get()).get(30, TimeUnit.SECONDS);
    }

    private void put(BlockPos p, String type) throws Exception { api().setBlock(p, BlockData.parse(type)).get(10, TimeUnit.SECONDS); }

    private String typeAt(BlockPos p) throws Exception {
        return api().blockAt(p).get(10, TimeUnit.SECONDS).map(b -> b.data().toString()).orElse("<unloaded>");
    }

    private static final BlockPos BASE = new BlockPos(2, 10, 2);

    @Test
    void fillRegisterSaveAndPlace() throws Exception {
        var st = host.structures();
        for (int x = 0; x < 3; x++) put(BASE.offset(x, 0, 0), "air");
        put(BASE, "stone");
        put(BASE.offset(2, 0, 0), "gold_block");
        Template t = st.newTemplate();
        assertEquals(0, t.paletteCount());
        onRegion(() -> { st.fillTemplateNow(t, api(), BASE, 3, 1, 1, false); return null; });
        assertEquals(3, t.sizeX());
        assertEquals(1, t.paletteCount());
        assertEquals(3, t.blockCount(0));
        assertTrue(t.blocks(0).stream().anyMatch(b -> b.x() == 2 && b.data().type().equals("minecraft:gold_block")), t.blocks(0).toString());

        // 저장소에는 같은 객체가 들어간다 — 뒤의 채우기가 저장소에서도 보인다(Paper 의 제자리 fill)
        assertTrue(st.registerTemplate(api(), "test:now", t).isEmpty());
        assertTrue(st.registeredTemplate(api(), "test:now").orElseThrow().sameTemplate(t));
        onRegion(() -> { st.fillTemplateNow(t, api(), BASE, 2, 1, 1, false); return null; });
        assertEquals(2, st.registeredTemplate(api(), "test:now").orElseThrow().sizeX());
        assertTrue(st.registeredTemplates(api()).containsKey("test:now"));

        assertTrue(st.saveTemplate(api(), "test:now"));
        Path file = st.templateFile(api(), "test:now");
        assertEquals(tmp.resolve("generated/test/structures/now.nbt").toAbsolutePath().normalize(), file);
        assertTrue(Files.isRegularFile(file));
        assertTrue(st.unregisterTemplate(api(), "test:now").orElseThrow().sameTemplate(t));
        assertTrue(st.registeredTemplate(api(), "test:now").isEmpty());
        // 파일에서 다시 읽고(register) 저장소에 든다
        Template loaded = st.loadTemplate(api(), "test:now", true).orElseThrow();
        assertFalse(loaded.sameTemplate(t));
        assertEquals(2, loaded.sizeX());
        assertTrue(st.registeredTemplate(api(), "test:now").orElseThrow().sameTemplate(loaded));
        // 없는 이름을 register 로 읽으면 "없음"을 기억한다 — 등록 목록에는 안 보인다
        assertTrue(st.loadTemplate(api(), "test:missing", true).isEmpty());
        assertFalse(st.registeredTemplates(api()).containsKey("test:missing"));

        BlockPos to = BASE.offset(0, 0, 4);
        put(to, "dirt");
        put(to.offset(1, 0, 0), "dirt");
        assertTrue(onRegion(() -> st.placeTemplateNow(loaded, api(), to, PlaceOptions.DEFAULT, new Random(1))));
        assertEquals("minecraft:stone", typeAt(to));
        assertEquals("minecraft:air", typeAt(to.offset(1, 0, 0)));

        // 완전성 0: 블록마다 난수를 뽑고 하나도 놓지 않는다(그래도 놓기는 성공)
        put(to, "dirt");
        assertTrue(onRegion(() -> st.placeTemplateNow(loaded, api(), to, PlaceOptions.DEFAULT.withIntegrity(0F), new Random(1))));
        assertEquals("minecraft:dirt", typeAt(to));

        // 팔레트 번호가 범위 밖이면 Paper 와 같은 IllegalArgumentException
        var e = assertThrows(ExecutionException.class,
                () -> onRegion(() -> st.placeTemplateNow(loaded, api(), to, PlaceOptions.DEFAULT.withPalette(3), new Random(1))));
        assertInstanceOf(IllegalArgumentException.class, e.getCause());
        assertEquals("Palette index out of bounds. Got 3 where there are only 1 palettes available.", e.getCause().getMessage());
        // 빈 템플릿은 놓지 않는다
        assertFalse(onRegion(() -> st.placeTemplateNow(st.newTemplate(), api(), to, PlaceOptions.DEFAULT, new Random(1))));
    }

    @Test
    void persistentDataRoundTripsThroughNbt() {
        var st = host.structures();
        Template t = st.newTemplate();
        t.persistentData(c -> { c.set("test:k", PersistentDataType.STRING, "v"); return null; });
        var nbt = t.toNbt();
        assertTrue(nbt.contains("BukkitValues"));
        Template back = st.readTemplate(nbt);
        assertEquals("v", back.persistentData(c -> c.get("test:k", PersistentDataType.STRING)));
        assertFalse(st.newTemplate().toNbt().contains("BukkitValues"), "비어 있으면 쓰지 않는다");
    }

    @Test
    void offThreadIsRejected() {
        var st = host.structures();
        Template t = st.newTemplate();
        assertThrows(ThreadOwnershipException.class, () -> st.fillTemplateNow(t, api(), BASE, 1, 1, 1, false));
        assertThrows(IllegalStateException.class, () -> st.fillTemplateNow(t, api(), new BlockPos(500, 10, 500), 1, 1, 1, false), "안 올라온 청크");
        assertThrows(IllegalArgumentException.class, () -> st.fillTemplateNow(t, api(), BASE, 0, 1, 1, false));
    }
}
