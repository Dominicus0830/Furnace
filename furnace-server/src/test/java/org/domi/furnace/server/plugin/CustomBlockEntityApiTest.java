// 공개 API 사용자 블록의 아이템 칸·매 틱: 바닐라 용기와 같은 길(깔때기·비교기·저장·쏟기)을 타고, 칸 규칙은 플러그인 동작이 정하며,
// 클라이언트로는 블록 엔티티로 나가지 않고, 등록이 빠진 동안 내용물은 표시에 잠들어 있다.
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
import org.domi.furnace.api.world.BlockFace;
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
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.HopperBlockEntity;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.ItemEntity;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.ChunkSnapshot;
import org.domi.furnace.server.world.Region;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CustomBlockEntityApiTest {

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

    private CustomBlock block() { return host.customBlocks().atNow(world(), AT).orElseThrow(); }

    /** 0번 칸은 넣기만, 1번 칸은 빼기만 되는 기계. */
    private static class Machine implements CustomBlockBehavior {
        final List<String> calls = new ArrayList<>();
        @Override public void blockTick(CustomBlock b) {
            NbtCompound d = b.data();
            d.putInt("t", d.getInt("t") + 1);
            b.setData(d);
        }
        @Override public boolean canInsert(CustomBlock b, int slot, ItemStack s, BlockFace side) { calls.add("in " + slot + " " + side); return slot == 0; }
        @Override public boolean canExtract(CustomBlock b, int slot, ItemStack s, BlockFace side) { calls.add("out " + slot + " " + side); return slot == 1; }
        @Override public void inventoryChanged(CustomBlock b) { calls.add("changed"); }
        @Override public void removed(CustomBlock b) { calls.add("removed " + b.item(0).amount()); }
    }

    private static CustomBlockSpec spec() { return CustomBlockSpec.of(CARRIER).inventory(CustomBlockInventory.of(MenuType.HOPPER, Text.text("분쇄기"))); }

    private CustomBlockType put(CustomBlockSpec spec, CustomBlockBehavior b) throws Exception {
        CustomBlockType t = host.customBlocks().register(a, "mill", spec, b);
        assertTrue(host.customBlocks().place(world(), AT, t, null, null).get(30, TimeUnit.SECONDS));
        return t;
    }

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

    @Test
    void blockTickRunsWithTheBlockEntitiesAndDataIsSharedBetweenHandles() throws Exception {
        var m = new Machine();
        put(CustomBlockSpec.of(CARRIER).ticking(true), m);
        Object[] out = inRegion(r -> {
            var first = block();
            for (int i = 0; i < 3; i++) r.level().tickBlockEntities(c -> true);
            int t = first.data().getInt("t");
            for (int i = 0; i < 3; i++) r.level().tickBlockEntities(c -> false);
            int still = block().data().getInt("t");
            r.level().destroyBlock(P, false);
            r.level().tickBlockEntities(c -> true);
            return new Object[] {t, still, first.isPresent()};
        });
        assertEquals(3, out[0], "틱마다 한 번, 다른 손잡이가 바꾼 데이터도 보인다");
        assertEquals(3, out[1], "블록 틱을 받지 않는 청크에서는 돌지 않는다");
        assertEquals(false, out[2]);
    }

    @Test
    void hoppersFollowTheSlotRulesAndComparatorsReadTheContents() throws Exception {
        var m = new Machine();
        put(spec(), m);
        Object[] out = inRegion(r -> {
            var level = r.level();
            int state = level.getBlockState(P);
            int empty = BlockBehaviors.at(level, P, state).getAnalogOutputSignal(state, level, P);
            int hopper = B.prop("facing").with(B.defaultState("hopper"), "down");
            level.setBlock(P.above(), hopper, 2);
            level.setBlock(P.below(), hopper, 2);
            var top = (HopperBlockEntity) level.getBlockEntity(P.above());
            var bottom = (HopperBlockEntity) level.getBlockEntity(P.below());
            top.items[0] = ApiConvert.item(ItemStack.of("minecraft:dirt").withAmount(2), core.world().itemRegistry());
            top.tick(level);
            int inserted = block().item(0).amount();
            block().setItem(1, ItemStack.of("minecraft:diamond").withAmount(3));
            bottom.tick(level);
            return new Object[] {empty, inserted, ItemTools.itemName(bottom.items[0]), block().item(0).amount(), block().item(1).amount(),
                    BlockBehaviors.at(level, P, state).getAnalogOutputSignal(state, level, P), BlockBehaviors.at(level, P, state).hasAnalogOutputSignal(state)};
        });
        assertEquals(0, out[0]);
        assertEquals(1, out[1], "위 깔때기가 0번 칸에 넣는다");
        assertEquals("minecraft:diamond", out[2], "0번 칸은 빼기 금지 — 1번 칸에서만");
        assertEquals(1, out[3]);
        assertEquals(2, out[4]);
        assertEquals(1, out[5], "조금이라도 들었으면 1");
        assertEquals(true, out[6]);
        assertTrue(m.calls.contains("in 0 UP"), m.calls.toString());
        assertTrue(m.calls.contains("out 0 DOWN") && m.calls.contains("out 1 DOWN"), m.calls.toString());
        assertTrue(m.calls.contains("changed"));
    }

    @Test
    void contentsSpillAfterTheRemovedHookUnlessToldOtherwise() throws Exception {
        var m = new Machine();
        CustomBlockType t = put(spec(), m);
        List<String> got = drops(level -> {
            block().setItem(0, ItemStack.of("minecraft:dirt").withAmount(40));
            level.setBlock(P, B.defaultState("minecraft:stone"), 3);
        });
        assertEquals(List.of("minecraft:dirt 40"), got, "다른 블록으로 덮여도 쏟는다");
        assertTrue(m.calls.contains("removed 40"), "걸개에서는 아직 읽힌다: " + m.calls);

        assertTrue(host.customBlocks().unregister(a, "mill"));
        t = put(spec().inventory(CustomBlockInventory.of(MenuType.HOPPER, Text.text("상자")).dropOnRemove(false)), new CustomBlockBehavior() {});
        assertEquals(List.of(), drops(level -> {
            block().setItem(0, ItemStack.of("minecraft:dirt").withAmount(40));
            level.destroyBlock(P, false);
        }), "dropOnRemove(false)");
        assertNotNull(t);
    }

    @Test
    void contentsSleepWhileUnregisteredAndSpillIfTheMarkIsCleared() throws Exception {
        put(spec(), new Machine());
        inRegion(r -> { block().setItem(4, ItemStack.of("minecraft:diamond").withAmount(5)); return null; });
        host.customBlocks().removeAll(a);
        Object[] asleep = inRegion(r -> new Object[] {r.level().getBlockEntity(P), r.level().customBlockAt(P).cell().stored() != null});
        assertNull(asleep[0], "등록이 빠지면 블록 엔티티도 내린다");
        assertEquals(true, asleep[1]);

        CustomBlockType t = host.customBlocks().register(a, "mill", spec(), new Machine());
        assertEquals(5, (int) inRegion(r -> block().item(4).amount()), "다시 등록하면 되살아난다");
        // 새 판에서 칸을 줄여도(5 → 없음) 잃지 않는다
        assertTrue(host.customBlocks().unregister(a, "mill"));
        host.customBlocks().register(a, "mill", CustomBlockSpec.of(CARRIER), new CustomBlockBehavior() {});
        assertThrows(java.util.concurrent.ExecutionException.class, () -> inRegion(r -> block().item(0)), "아이템 칸이 없는 종류");
        assertTrue(host.customBlocks().unregister(a, "mill"));
        inRegion(r -> null);
        assertEquals(List.of("minecraft:diamond 5"), drops(level -> level.setBlock(P, B.defaultState("minecraft:stone"), 3)), "등록이 없는 채로 표시가 지워지면 쏟는다");
        assertNotNull(t);
    }

    @Test
    void contentsAreSavedWithTheMarkAndNeverSentAsABlockEntity() throws Exception {
        put(spec(), new Machine());
        ChunkColumn back = new ChunkColumn(0);
        Object[] out = inRegion(r -> {
            block().setItem(2, ItemStack.of("minecraft:diamond").withAmount(5));
            ChunkColumn col = r.chunkAtBlocking(C00);
            var save = ChunkSnapshot.forSave(0, 0, col);
            var extra = save.save().extraNbt().copy();
            var row = (org.domi.furnace.server.net.io.nbt.NbtCompound) extra.getCompound(ChunkSnapshot.CUSTOM_BLOCKS_PDC).getList(ChunkSnapshot.CUSTOM_BLOCKS_KEY).get(0);
            back.setBlock(3, -58, 3, r.level().getBlockState(P));
            ChunkSnapshot.takeCustomBlocks(extra, back);
            return new Object[] {row.contains("block_entity"), ChunkSnapshot.forClient(0, 0, col).blockEntities().size(), save.blockEntities().size(),
                    col.blockEntityPositions(0, 0).length};
        });
        assertEquals(true, out[0]);
        assertEquals(0, out[1], "클라이언트 본문에 블록 엔티티 없음");
        assertEquals(0, out[2], "바닐라 block_entities 에도 쓰지 않는다");
        assertEquals(0, out[3]);
        var e = back.customBlockAt(3, -58, 3);
        assertNull(e.cell().entity(), "읽기만 한 청크는 아직 잠든 꼴");
        assertEquals(1, e.cell().stored().getList("Items").size());
        // 불러온 청크에 올리기: 내용이 살아난다
        inRegion(r -> { r.level().syncCustomBlockEntities(back, 0, 0, host.customBlocks()); return null; });
        var c = (org.domi.furnace.server.block.entity.ContainerBlockEntity) back.customBlockAt(3, -58, 3).cell().entity();
        assertEquals(5, c.items[2].count());
        assertSame(c, back.blockEntityAt(3, -58, 3));
    }

    @Test
    void worldInventoryAndClickingReachTheSameSlots() throws Exception {
        put(spec(), new Machine());
        Object[] out = inRegion(r -> {
            block().setItem(3, ItemStack.of("minecraft:dirt"));
            var inv = block().inventory().orElseThrow();
            return new Object[] {inv.size(), inv.get(3).join().type(), world().inventoryAtNow(AT).isPresent()};
        });
        assertEquals(5, out[0]);
        assertEquals("minecraft:dirt", out[1]);
        assertEquals(true, out[2]);
    }
}
