// 구조물 이벤트: 찾기 직전(StructuresLocateEvent — 취소·답 정하기·조건 바꾸기)과 시작점을 받아들이기 직전(StructureStartEvent — 한 번만 묻고, 거절이 남는다).
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.event.world.StructureStartEvent;
import org.domi.furnace.api.event.world.StructuresLocateEvent;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.StructureFound;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.domi.furnace.server.world.gen.structure.StructureLocator;
import org.domi.furnace.server.world.gen.structure.StructureReferences;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StructureEventsTest {

    private static final String TREASURE = "minecraft:buried_treasure";

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private PluginHost host;
    private NoiseWorldSource noise;
    private FurnacePlugin plugin;

    public static final class P extends FurnacePlugin {}

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @BeforeEach
    void boot() {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        ServerCore core = TestServers.core(tmp, sched, reg -> noise = source(reg));
        host = core.plugins();
        core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"),
                org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        core.registries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"));
        plugin = new P();
        org.domi.furnace.server.TestPluginContexts.init(plugin, host, "structures", tmp);
        plugin.setEnabled(true);
    }

    private static NoiseWorldSource source(org.domi.furnace.server.world.BlockRegistry reg) {
        return NoiseWorldSource.overworld(0L, reg, RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"));
    }

    @AfterEach
    void tearDown() throws Exception {
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    private java.util.Optional<org.domi.furnace.api.structure.StructureLocation> locate(String id) throws Exception {
        return host.structures().locate(host.world("minecraft:overworld"), id, new BlockPos(0, 64, 0)).get(60, TimeUnit.SECONDS);
    }

    @Test
    void locateEventCanCancelAnswerAndChangeTheSearch() throws Exception {
        var plain = locate(TREASURE).orElseThrow();
        List<StructuresLocateEvent> seen = new ArrayList<>();
        java.util.concurrent.atomic.AtomicReference<java.util.function.Consumer<StructuresLocateEvent>> act = new java.util.concurrent.atomic.AtomicReference<>(e -> {});
        host.eventsImpl().subscribe(plugin, StructuresLocateEvent.class, e -> {
            seen.add(e);
            act.get().accept(e);
        });
        assertEquals(plain, locate(TREASURE).orElseThrow(), "아무것도 안 바꾸면 그대로");
        assertEquals(List.of(TREASURE), seen.get(0).structures());
        assertEquals(new BlockPos(0, 64, 0), seen.get(0).origin());
        assertEquals("minecraft:overworld", seen.get(0).world());
        act.set(e -> e.setCancelled(true));
        assertTrue(locate(TREASURE).isEmpty(), "취소하면 못 찾은 것");
        act.set(e -> e.setResult(new StructureFound("minecraft:igloo", 7, 8, 9)));
        var answered = locate(TREASURE).orElseThrow();
        assertEquals("minecraft:igloo", answered.structureId());
        assertEquals(List.of(7, 8, 9), List.of(answered.x(), answered.y(), answered.z()));
        act.set(e -> e.setStructures(List.of("minecraft:village_plains")));
        assertEquals("minecraft:village_plains", locate(TREASURE).orElseThrow().structureId());
        act.set(e -> e.setRadius(0));
        assertNotEquals(java.util.Optional.of(plain), locate(TREASURE), "반경을 줄이면 먼 것은 못 찾는다");
        assertEquals(5, seen.size(), "찾기마다 한 번");
    }

    @Test
    void cancelledStartNeverExistsAndStaysRefused() throws Exception {
        // 듣는 이가 없던 생성기로 진짜 시작점을 먼저 찾아 둔다
        StructureLocator.Found first = source(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"))
                .structureLocator().findNearest(List.of(TREASURE), 0, 64, 0, 100);
        int cx = first.x() >> 4, cz = first.z() >> 4;
        Map<String, Integer> asked = new ConcurrentHashMap<>();
        host.eventsImpl().subscribe(plugin, StructureStartEvent.class, e -> {
            asked.merge(e.structure() + "@" + e.chunkX() + "," + e.chunkZ(), 1, Integer::sum);
            assertTrue(e.isAsync());
            assertTrue(e.box().maxY() >= e.box().minY());
            if (e.chunkX() == cx && e.chunkZ() == cz && e.structure().equals(TREASURE)) e.setCancelled(true);
        });
        assertTrue(noise.structureStartsFresh(cx, cz).stream().noneMatch(s -> s.structureId().equals(TREASURE)), "거절된 시작점은 생기지 않는다");
        noise.applyStructureStarts(cx, cz);
        assertEquals(1, asked.get(TREASURE + "@" + cx + "," + cz), "시작점마다 한 번만 묻는다: " + asked);
        var next = noise.structureLocator().findNearest(List.of(TREASURE), 0, 64, 0, 100);
        assertNotNull(next);
        assertNotEquals(first, next, "찾기도 거절된 것을 건너뛴다");
        assertTrue(asked.containsKey(TREASURE + "@" + (next.x() >> 4) + "," + (next.z() >> 4)), "찾다가 확인한 시작점도 묻는다");
        assertTrue(noise.structureStartsFresh(next.x() >> 4, next.z() >> 4).stream().anyMatch(s -> s.structureId().equals(TREASURE)));

        // 거절은 파일에 남아 다시 읽은 월드에서도 그대로다
        Path file = tmp.resolve("refs.dat");
        StructureReferences a = new StructureReferences();
        a.bind(file, null);
        a.refuse(TREASURE, cx, cz);
        a.saveIfDirty();
        StructureReferences b = new StructureReferences();
        b.bind(file, null);
        assertTrue(b.refused(TREASURE, cx, cz));
        assertFalse(b.refused(TREASURE, cx + 1, cz));
    }

    // ------------------------------------------------------------------ 놓을 때 바꾸기(StructureGenerateEvent)

    /** 받은 그대로 돌려주는 변형기 — 본 것만 적는다. */
    private static class Watch implements org.domi.furnace.api.structure.TemplateTransform {
        final List<org.domi.furnace.api.structure.TemplateBlock> blocks = new ArrayList<>();
        final List<org.domi.furnace.api.nbt.NbtCompound> entities = new ArrayList<>();
        int finished;

        @Override public boolean transformsBlocks() { return true; }

        @Override
        public org.domi.furnace.api.structure.TemplateBlock block(org.domi.furnace.api.worldgen.DecorationRegion region, org.domi.furnace.api.structure.TemplateBlock b) {
            blocks.add(b);
            return b;
        }

        @Override
        public org.domi.furnace.api.nbt.NbtCompound entity(org.domi.furnace.api.worldgen.DecorationRegion region, org.domi.furnace.api.nbt.NbtCompound e) {
            entities.add(e);
            return e;
        }

        @Override public void finish(org.domi.furnace.api.worldgen.DecorationRegion region) { finished++; }
    }

    private static List<org.domi.furnace.api.nbt.NbtCompound> entities(org.domi.furnace.server.world.ChunkColumn c) {
        List<org.domi.furnace.api.nbt.NbtCompound> out = new ArrayList<>();
        for (var e : c.generatedEntities()) {
            var tag = e.copy();
            tag.tags().remove("UUID");   // 몹 고유 번호는 뽑을 때마다 다르다
            out.add(ApiNbt.toApi(tag));
        }
        return out;
    }

    /** 새 생성기 하나로 그 구조물의 가장 가까운 시작점이 걸친 청크들. */
    private static List<org.domi.furnace.server.world.gen.structure.StructureStart> starts(NoiseWorldSource gen, String id) {
        var at = gen.structureLocator().findNearest(List.of(id), 0, 64, 0, 100);
        return gen.structureStartsFresh(at.x() >> 4, at.z() >> 4).stream().filter(s -> s.structureId().equals(id)).toList();
    }

    private static NoiseWorldSource plainSource() {
        return source(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"));
    }

    private static void assertSameChunk(org.domi.furnace.server.world.ChunkColumn a, org.domi.furnace.server.world.ChunkColumn b, String what) {
        for (int y = a.minY(); y <= a.maxY(); y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            if (a.getBlock(x, y, z) != b.getBlock(x, y, z)) fail(what + ": 칸 " + x + "," + y + "," + z + " " + a.getBlock(x, y, z) + " != " + b.getBlock(x, y, z));
            var na = a.generatedBlockEntity(x, y, z);
            var nb = b.generatedBlockEntity(x, y, z);
            assertEquals(na == null ? null : ApiNbt.toApi(na), nb == null ? null : ApiNbt.toApi(nb), what + ": 블록 엔티티 " + x + "," + y + "," + z);
        }
        assertEquals(entities(a), entities(b), what + ": 엔티티");
    }

    /** 변형기가 아무것도 안 바꾸면 듣는 이가 없을 때와 칸·블록 엔티티·엔티티가 모두 같다(코드 조각·틀 조각·지형지물 조각·몹). */
    @Test
    void untouchedTransformKeepsTheVanillaChunk() throws Exception {
        List<org.domi.furnace.api.event.world.StructureGenerateEvent> seen = java.util.Collections.synchronizedList(new ArrayList<>());
        List<Watch> watches = java.util.Collections.synchronizedList(new ArrayList<>());
        host.eventsImpl().subscribe(plugin, org.domi.furnace.api.event.world.StructureGenerateEvent.class, e -> {
            seen.add(e);
            Watch w = new Watch();
            watches.add(w);
            e.addTransform(w);
        });
        NoiseWorldSource plain = plainSource();
        for (String id : List.of("minecraft:village_plains", TREASURE, "minecraft:mineshaft")) {
            var start = starts(plain, id).get(0);
            var piece = start.pieces().get(start.pieces().size() / 2).boundingBox();
            int cx = (piece.minX() + piece.maxX()) / 2 >> 4, cz = (piece.minZ() + piece.maxZ()) / 2 >> 4;
            assertSameChunk(plain.generateWithFeatures(cx, cz), noise.generateWithFeatures(cx, cz), id);
            assertTrue(seen.stream().anyMatch(e -> e.structure().equals(id) && e.chunkX() == cx && e.chunkZ() == cz), id + " 이벤트가 온다");
        }
        assertTrue(watches.stream().anyMatch(w -> !w.blocks.isEmpty()));
        for (Watch w : watches) assertEquals(1, w.finished, "놓기가 끝나면 한 번 닫는다");
        for (var e : seen) {
            assertTrue(e.isAsync());
            assertEquals(org.domi.furnace.api.event.world.StructureGenerateEvent.Cause.WORLD_GENERATION, e.cause());
            assertEquals(e.chunkX() * 16, e.box().minX());
            assertEquals(e.chunkZ() * 16 + 15, e.box().maxZ());
        }
    }

    @Test
    void transformChangesTheChestAndSummonsAfterwards() throws Exception {
        var piece = starts(plainSource(), TREASURE).get(0).pieces().get(0).boundingBox();
        int cx = piece.minX() >> 4, cz = piece.minZ() >> 4;
        List<org.domi.furnace.api.structure.TemplateBlock> chests = java.util.Collections.synchronizedList(new ArrayList<>());
        host.eventsImpl().subscribe(plugin, org.domi.furnace.api.event.world.StructureGenerateEvent.class, e -> {
            if (!e.structure().equals(TREASURE)) return;
            e.addTransform(new Watch() {
                @Override
                public org.domi.furnace.api.structure.TemplateBlock block(org.domi.furnace.api.worldgen.DecorationRegion region, org.domi.furnace.api.structure.TemplateBlock b) {
                    if (!b.data().type().equals("minecraft:chest")) return b;
                    chests.add(b);
                    // 영역에 직접 쓰는 것은 변형기를 다시 거치지 않는다
                    assertTrue(region.setBlock(b.x(), b.y() + 20, b.z(), org.domi.furnace.api.world.BlockData.of("minecraft:chest")));
                    var nbt = b.nbt().copy();
                    nbt.putString("LootTable", "minecraft:chests/igloo_chest");
                    return new org.domi.furnace.api.structure.TemplateBlock(b.x(), b.y(), b.z(), b.data(), nbt);
                }

                @Override
                public void finish(org.domi.furnace.api.worldgen.DecorationRegion region) {
                    if (chests.isEmpty()) return;
                    var c = chests.get(0);
                    assertTrue(region.addEntity(region.createEntity("minecraft:pig", c.x() + 0.5, c.y() + 1, c.z() + 0.5, 0.0F, 0.0F, false)));
                }
            });
        });
        var chunk = noise.generateWithFeatures(cx, cz);
        assertEquals(1, chests.size());
        var c = chests.get(0);
        assertEquals("minecraft:chests/buried_treasure", c.nbt().getString("LootTable"));
        assertTrue(c.nbt().contains("LootTableSeed"), "뽑은 시드까지 보인다");
        var be = chunk.generatedBlockEntity(c.x() & 15, c.y(), c.z() & 15);
        assertEquals("minecraft:chests/igloo_chest", be.getString("LootTable"));
        assertEquals("minecraft:chest", noise.structureEngine().table().name(chunk.getBlock(c.x() & 15, c.y() + 20, c.z() & 15)));
        assertTrue(entities(chunk).stream().anyMatch(e -> e.getString("id").equals("minecraft:pig")));
    }

    /** 생성 중에 변형기가 던지면 그 변형기만 건너뛰고 청크는 바닐라대로 만들어진다. */
    @Test
    void brokenTransformDoesNotBreakTheChunk() throws Exception {
        NoiseWorldSource plain = plainSource();
        var piece = starts(plain, TREASURE).get(0).pieces().get(0).boundingBox();
        host.eventsImpl().subscribe(plugin, org.domi.furnace.api.event.world.StructureGenerateEvent.class, e -> e.addTransform(new Watch() {
            @Override
            public org.domi.furnace.api.structure.TemplateBlock block(org.domi.furnace.api.worldgen.DecorationRegion region, org.domi.furnace.api.structure.TemplateBlock b) {
                throw new IllegalStateException("broken");
            }
        }));
        assertSameChunk(plain.generateWithFeatures(piece.minX() >> 4, piece.minZ() >> 4), noise.generateWithFeatures(piece.minX() >> 4, piece.minZ() >> 4), "던진 변형기");
    }

    @Test
    void transformRefusesAndChangesStructureMobs() throws Exception {
        String hut = "minecraft:swamp_hut";
        var piece = starts(plainSource(), hut).get(0).pieces().get(0).boundingBox();
        host.eventsImpl().subscribe(plugin, org.domi.furnace.api.event.world.StructureGenerateEvent.class, e -> {
            if (!e.structure().equals(hut)) return;
            e.addTransform(new Watch() {
                @Override public boolean transformsBlocks() { return false; }

                @Override
                public org.domi.furnace.api.nbt.NbtCompound entity(org.domi.furnace.api.worldgen.DecorationRegion region, org.domi.furnace.api.nbt.NbtCompound e) {
                    if (e.getString("id").equals("minecraft:witch")) return null;
                    var out = e.copy();
                    out.putString("CustomName", "\"changed\"");
                    return out;
                }

                @Override public org.domi.furnace.api.structure.TemplateBlock block(org.domi.furnace.api.worldgen.DecorationRegion r, org.domi.furnace.api.structure.TemplateBlock b) {
                    throw new AssertionError("블록 변형기가 없으면 부르지 않는다");
                }
            });
        });
        List<org.domi.furnace.api.nbt.NbtCompound> mobs = new ArrayList<>(), vanilla = new ArrayList<>();
        NoiseWorldSource plain = plainSource();
        for (int cx = piece.minX() >> 4; cx <= piece.maxX() >> 4; cx++) for (int cz = piece.minZ() >> 4; cz <= piece.maxZ() >> 4; cz++) {
            mobs.addAll(entities(noise.generateWithFeatures(cx, cz)));
            vanilla.addAll(entities(plain.generateWithFeatures(cx, cz)));
        }
        assertTrue(vanilla.stream().anyMatch(e -> e.getString("id").equals("minecraft:witch")), "바닐라 오두막에는 마녀가 있다");
        assertTrue(mobs.stream().noneMatch(e -> e.getString("id").equals("minecraft:witch")), "거절한 마녀는 없다");
        var cat = mobs.stream().filter(e -> e.getString("id").equals("minecraft:cat")).findFirst().orElseThrow();
        assertEquals("{\"text\":\"changed\"}", cat.getString("CustomName"));
    }
}
