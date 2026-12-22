// 사용자 블록 복사: /clone 과 구조물 블록(저장 → 파일 → 불러오기)이 표시·데이터·아이템 칸을 새 놓임으로 옮기고, 사용자 블록이 없으면 바닐라 그대로다.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.menu.MenuType;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.custom.CustomBlock;
import org.domi.furnace.api.world.custom.CustomBlockBehavior;
import org.domi.furnace.api.world.custom.CustomBlockInventory;
import org.domi.furnace.api.world.custom.CustomBlockSpec;
import org.domi.furnace.api.world.custom.CustomBlockType;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestPluginContexts;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.StructureBlockEntity;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.ItemEntity;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.gen.structure.template.TemplateManager;
import org.domi.furnace.server.world.Region;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CustomBlockCopyTest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);
    private static final BlockData CARRIER = BlockData.parse("minecraft:note_block[instrument=banjo,note=3,powered=false]");
    private static final BlockPos AT = new BlockPos(3, -58, 3);
    private static final Pos P = new Pos(3, -58, 3);

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private final TestPlugins.Gamma a = new TestPlugins.Gamma();

    @BeforeAll
    static void install() { ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"))); }

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        host = core.plugins();
        core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"),
                org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        TestPluginContexts.init(a, host, "blocks-a", tmp);
        core.world().submitAtChunk(C00, r -> r.chunkAtBlocking(C00)).get(30, TimeUnit.SECONDS);
    }

    @AfterEach
    void tearDown() throws Exception {
        host.customBlocks().removeAll(a);
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    private <T> T inRegion(Function<Region, T> f) throws Exception { return core.world().submitAtChunk(C00, f).get(30, TimeUnit.SECONDS); }

    private WorldHandle world() { return host.worldHandle("minecraft:overworld"); }

    private CustomBlock block(BlockPos at) { return host.customBlocks().atNow(world(), at).orElseThrow(() -> new AssertionError("사용자 블록이 없다: " + at)); }

    /** region 안에서 body 를 돌리며 떨어진 아이템을 "이름 개수" 로 모은다. */
    private List<String> drops(java.util.function.Consumer<ChunkLevel> body) throws Exception {
        List<ItemEntity> got = new ArrayList<>();
        inRegion(r -> {
            var prev = r.level().setCaptureDrops(got);
            try {
                body.accept(r.level());
            } finally {
                r.level().setCaptureDrops(prev);
            }
            return null;
        });
        var sum = new java.util.TreeMap<String, Integer>();
        for (var e : got) sum.merge(ItemTools.itemName(e.getItem()), e.getItem().count(), Integer::sum);
        List<String> out = new ArrayList<>();
        sum.forEach((k, v) -> out.add(k + " " + v));
        return out;
    }

    private static final BlockPos TO = new BlockPos(9, -58, 3);

    /** copied 를 적는 상자. */
    private static class Box implements CustomBlockBehavior {
        final List<String> calls = new ArrayList<>();
        @Override public void placed(CustomBlock b, org.domi.furnace.api.entity.Player p) { calls.add("placed"); }
        @Override public void copied(CustomBlock b) { calls.add("copied " + b.pos().x() + " " + b.data().getInt("n") + " " + b.item(2).amount()); }
    }

    private static CustomBlockSpec spec() { return CustomBlockSpec.of(CARRIER).inventory(CustomBlockInventory.of(MenuType.HOPPER, Text.text("상자"))); }

    /** AT 에 데이터 n=7, 2번 칸에 다이아몬드 5개를 든 상자. 아래는 돌(바닐라 음표 블록이면 악기가 바뀐다). */
    private Box putBox() throws Exception {
        var box = new Box();
        CustomBlockType t = host.customBlocks().register(a, "box", spec(), box);
        NbtCompound data = new NbtCompound();
        data.putInt("n", 7);
        assertTrue(host.customBlocks().place(world(), AT, t, data, null).get(30, TimeUnit.SECONDS));
        inRegion(r -> {
            r.level().setBlock(P.below(), B.defaultState("minecraft:stone"), 3);
            block(AT).setItem(2, ItemStack.of("minecraft:diamond").withAmount(5));
            return null;
        });
        box.calls.clear();
        return box;
    }

    private void run(String command) throws Exception {
        assertTrue(core.commands().performPrefixedCommandAsync(CommandSource.console(core), command).get(30, TimeUnit.SECONDS).success(), command);
    }

    private int carrier() { return ApiConvert.stateId(CARRIER, core.world().blockRegistry()); }

    /** at 의 상자: "n 다이아몬드 수". */
    private String read(BlockPos at) throws Exception { return inRegion(r -> block(at).data().getInt("n") + " " + block(at).item(2).amount()); }

    @Test
    void cloneCopiesDataAndContentsAsAnIndependentBlock() throws Exception {
        var box = putBox();
        run("clone 3 -59 3 3 -58 3 9 -59 3");
        assertEquals("7 5", read(TO));
        assertEquals(List.of("copied 9 7 5"), box.calls, "placed 대신 copied");
        inRegion(r -> {
            block(TO).setItem(2, ItemStack.EMPTY);
            NbtCompound d = block(TO).data();
            d.putInt("n", 1);
            block(TO).setData(d);
            return null;
        });
        assertEquals("7 5", read(AT), "원본과 따로다");
        assertEquals(carrier(), (int) inRegion(r -> r.level().getBlockState(new Pos(9, -58, 3))), "아래가 돌이어도 바탕 상태 그대로");
        // 담긴 사용자 블록 위로 덮어 복사하면 바닐라 상자처럼 쏟지 않는다
        List<ItemEntity> spilled = new ArrayList<>();
        inRegion(r -> r.level().setCaptureDrops(spilled));
        run("clone 3 -58 3 3 -58 3 9 -58 3");
        run("clone 0 -50 0 0 -50 0 9 -58 3");
        run("clone 3 -58 3 3 -58 3 9 -58 3 replace move");
        run("setblock 9 -58 3 minecraft:gold_block");
        inRegion(r -> r.level().setCaptureDrops(null));
        assertEquals(0, spilled.size());
        assertTrue(inRegion(r -> host.customBlocks().keyAtNow(world(), AT)).isEmpty(), "move 는 원본을 비운다");
    }

    @Test
    void cloneMovesDormantMarksOnlyWhileTheVanillaBlockKeepsItsState() throws Exception {
        putBox();
        host.customBlocks().removeAll(a);
        inRegion(r -> null);
        run("clone 3 -58 3 3 -58 3 9 -58 3");   // 아래가 공기라 음표 블록 상태가 그대로 남는지는 바닐라 규칙대로
        int now = inRegion(r -> r.level().getBlockState(new Pos(9, -58, 3)));
        assertEquals(now == carrier(), inRegion(r -> host.customBlocks().keyAtNow(world(), TO).isPresent()));
        assertEquals(carrier(), now);
        host.customBlocks().register(a, "box", spec(), new Box());
        assertEquals("7 5", read(TO), "다시 등록하면 복사본도 살아난다");
    }

    private boolean structure(String name, int dx, int rotation, float integrity, boolean save) throws Exception {
        return inRegion(r -> {
            var be = new StructureBlockEntity(new Pos(dx, -58, 3), B.defaultState("minecraft:structure_block"));
            be.setStructureName(name);
            be.setStructurePos(0, -1, 0);
            be.setStructureSize(1, 2, 1);
            be.setRotation(rotation);
            be.setIntegrity(integrity);
            be.setSeed(1L);
            be.setMode(save ? StructureBlockEntity.Mode.SAVE : StructureBlockEntity.Mode.LOAD, null);
            return save ? be.saveStructure(r.level()) : be.placeStructureIfSameSize(r.level());
        });
    }

    @Test
    void structureFilesCarryCustomBlocksInTheTemplatesPersistentData() throws Exception {
        var box = putBox();
        assertTrue(structure("test:box", 3, 0, 1.0F, true));
        // 파일에서 다시 읽는다
        TemplateManager mgr = TemplateManager.forWorld(core.world().worldDir(), core.world().blockRegistry());
        mgr.remove(ResourceId.tryParse("test:box"));
        var t = mgr.get(ResourceId.tryParse("test:box")).orElseThrow();
        assertEquals(1, t.customBlocks().size());
        assertTrue(t.bukkitValues().tags().isEmpty(), "플러그인 영속 데이터에는 섞이지 않는다");
        for (var b : t.palettes().get(0)) assertNull(b.nbt(), "바닐라로는 블록 엔티티가 없는 칸");

        assertTrue(structure("test:box", 9, 1, 1.0F, false));
        assertEquals("7 5", read(TO));
        assertEquals(carrier(), (int) inRegion(r -> r.level().getBlockState(new Pos(9, -58, 3))), "아래가 돌이어도 바탕 상태 그대로");
        assertEquals(List.of("copied 9 7 5"), box.calls);
        assertEquals(List.of(), drops(level -> {
            try {
                block(TO).setItem(0, ItemStack.of("minecraft:dirt"));
            } catch (RuntimeException e) {
                throw new AssertionError(e);
            }
            var be = new StructureBlockEntity(new Pos(9, -58, 3), B.defaultState("minecraft:structure_block"));
            be.setStructureName("test:box");
            be.setStructurePos(0, -1, 0);
            be.setStructureSize(1, 2, 1);
            assertTrue(be.placeStructureIfSameSize(level));
        }), "같은 자리에 다시 불러와도 쏟지 않는다");
        assertEquals(0, (int) inRegion(r -> block(TO).item(0).amount()), "템플릿 내용으로 바뀐다");

        assertTrue(structure("test:box", 12, 0, 0.0F, false));   // 완전성 0: 아무 칸도 놓지 않는다
        assertTrue(inRegion(r -> host.customBlocks().keyAtNow(world(), new BlockPos(12, -58, 3))).isEmpty());
    }

    @Test
    void templatesWithoutCustomBlocksAreWrittenExactlyAsBefore() throws Exception {
        inRegion(r -> r.level().setBlock(P, carrier(), 2));
        assertTrue(structure("test:plain", 3, 0, 1.0F, true));
        TemplateManager mgr = TemplateManager.forWorld(core.world().worldDir(), core.world().blockRegistry());
        var root = mgr.get(ResourceId.tryParse("test:plain")).orElseThrow().toNbt(mgr.table());
        assertFalse(root.contains("BukkitValues"));
    }

    @Test
    void writingToAScratchCopyDoesNotDetachTheLiveBlockEntity() throws Exception {
        putBox();
        Object[] out = inRegion(r -> {
            var col = r.chunkAtBlocking(C00);
            col.copy().setBlock(3, -58, 3, B.defaultState("minecraft:stone"));
            col.cowCopy().setBlock(3, -58, 3, B.defaultState("minecraft:stone"));
            var be = (org.domi.furnace.server.block.entity.BlockEntity) r.level().getBlockEntity(P);
            return new Object[] {be != null && !be.isRemoved(), block(AT).item(2).amount()};
        });
        assertEquals(true, out[0]);
        assertEquals(5, out[1]);
    }

    // ------------------------------------------------------------------ 청크 생성 중 배치(플러그인 장식이 템플릿을 놓는 자리)

    /** 시험 서버의 평지 월드에 장식을 단다(운영 서버는 FurnaceMain 이 묶는다). */
    private void decorateWorld(org.domi.furnace.api.worldgen.ChunkDecorator d) {
        org.domi.furnace.server.world.gen.ChunkDecorators.bind(core.world().worldSource(), "minecraft:overworld", 1234L, core.world().blockRegistry(),
                RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"));
        world().addChunkDecorator(d);
    }

    /** AT 의 상자와 그 아래 돌을 담은 템플릿. */
    private org.domi.furnace.api.structure.Template boxTemplate() throws Exception {
        assertTrue(structure("test:gen", 3, 0, 1.0F, true));
        return host.structures().loadTemplate(world(), "test:gen", true).orElseThrow();
    }

    /** 원점 청크가 (cx, cz) 이면 그 청크 (9, y, 3) 에 상자가 오게 놓는 장식. */
    private org.domi.furnace.api.worldgen.ChunkDecorator placing(org.domi.furnace.api.structure.Template t, int cx, int cz, int lx, int y, int rotation) {
        return region -> {
            if (region.originChunkX() != cx || region.originChunkZ() != cz) return;
            var o = org.domi.furnace.api.structure.PlaceOptions.DEFAULT;
            if (rotation != 0) o = o.withRotation(org.domi.furnace.api.structure.StructureRotation.values()[rotation]);
            host.structures().placeTemplateInto(t, region, new BlockPos(cx * 16 + lx, y - 1, cz * 16 + 3), o, new java.util.Random(1), null);
        };
    }

    @Test
    void templatesPlacedWhileAChunkIsGeneratedCarryCustomBlocks() throws Exception {
        var box = putBox();
        var t = boxTemplate();
        ChunkPos there = new ChunkPos(2, 0);
        BlockPos at = new BlockPos(41, -58, 3);
        decorateWorld(placing(t, 2, 0, 9, -58, 1));
        inRegion(r -> r.chunkAtBlocking(there));
        assertEquals("7 5", read(at));
        assertEquals(carrier(), (int) inRegion(r -> r.level().getBlockState(new Pos(41, -58, 3))));
        assertEquals(List.of("copied 41 7 5"), box.calls, "청크가 붙은 뒤 한 번");
        assertEquals("7 5", read(AT));
        inRegion(r -> {   // 저장 꼴에는 더 남지 않는다
            r.level().notifyGeneratedCustomBlocks(r.chunkAtBlocking(there), 2, 0);
            var row = (org.domi.furnace.server.net.io.nbt.NbtCompound) r.chunkAtBlocking(there).customBlocksNbt(2, 0).get(0);
            assertFalse(row.contains("generated"));
            return null;
        });
        assertEquals(1, box.calls.size());
    }

    @Test
    void blocksGeneratedBeforeTheirTypeIsRegisteredGetCopiedLater() throws Exception {
        putBox();
        var t = boxTemplate();
        host.customBlocks().removeAll(a);
        inRegion(r -> null);
        ChunkPos there = new ChunkPos(2, 0);
        decorateWorld(placing(t, 2, 0, 9, -58, 0));
        inRegion(r -> {
            var col = r.chunkAtBlocking(there);
            var saved = col.customBlocksNbt(2, 0);
            assertTrue(((org.domi.furnace.server.net.io.nbt.NbtCompound) saved.get(0)).contains("generated"), "아직 부르지 않았다는 표시를 저장한다");
            col.putCustomBlock(9, -58, 3, null);
            col.loadCustomBlocks(saved);   // 저장 → 불러오기를 거쳐도
            return null;
        });
        var box = new Box();
        host.customBlocks().register(a, "box", spec(), box);
        assertEquals("7 5", read(new BlockPos(41, -58, 3)));
        assertEquals(List.of("copied 41 7 5"), box.calls);
    }

    /** 노이즈 월드(5x5 격자·단일 장식 레인): 이웃 원점이 옆에 놓은 블록의 모양 갱신에도 표시를 잃지 않고, 그 칸 말고는 생성 결과가 그대로다. */
    @Test
    void noiseWorldsKeepMarksAcrossOriginsAndOtherwiseGenerateTheSameBlocks() throws Exception {
        var post = BlockData.parse("minecraft:oak_fence[east=false,north=false,south=false,waterlogged=false,west=false]");
        int state = ApiConvert.stateId(post, core.world().blockRegistry());
        CustomBlockType type = host.customBlocks().register(a, "post", CustomBlockSpec.of(post), new Box());
        NbtCompound data = new NbtCompound();
        data.putInt("n", 9);
        assertTrue(host.customBlocks().place(world(), AT, type, data, null).get(30, TimeUnit.SECONDS));
        assertTrue(structure("test:post", 3, 0, 1.0F, true));
        inRegion(r -> r.level().setBlock(P, B.defaultState("minecraft:stone"), 3));
        inRegion(r -> r.level().setBlock(P, state, 2));
        assertTrue(structure("test:bare", 3, 0, 1.0F, true));
        var plain = generate("test:bare");
        var marked = generate("test:post");
        int differ = 0;
        for (int y = plain.minY(); y <= plain.maxY(); y++)
            for (int z = 0; z < 16; z++)
                for (int x = 0; x < 16; x++) if (plain.getBlock(x, y, z) != marked.getBlock(x, y, z)) differ++;
        assertNotEquals(state, plain.getBlock(15, 200, 3), "그냥 울타리는 옆 청크의 울타리와 이어진다");
        assertEquals(1, differ, "사용자 블록 칸만 다르다");
        assertFalse(plain.hasCustomBlocks());
        assertEquals(state, marked.getBlock(15, 200, 3));
        assertEquals(9, marked.customBlockAt(15, 200, 3).data().getInt("n"));
    }

    /** 원점 (0,0) 이 경계 칸 (15,200,3) 에, 뒤이어 이웃 원점 (1,0) 이 바로 옆 (16,200,3) 에 템플릿을 놓은 (0,0) 청크. */
    private org.domi.furnace.server.world.ChunkColumn generate(String id) {
        var t = host.structures().loadTemplate(world(), id, true).orElseThrow();
        var blocks = core.world().blockRegistry();
        var regs = RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt");
        var n = org.domi.furnace.server.world.gen.NoiseWorldSource.overworld(12345L, blocks, regs);
        org.domi.furnace.server.world.gen.ChunkDecorators.bind(n, "minecraft:overworld", 12345L, blocks, regs);
        n.chunkDecorators().add(placing(t, 0, 0, 15, 200, 0));
        n.chunkDecorators().add(placing(t, 1, 0, 0, 200, 0));
        return n.generateWithFeatures(0, 0);
    }
}
