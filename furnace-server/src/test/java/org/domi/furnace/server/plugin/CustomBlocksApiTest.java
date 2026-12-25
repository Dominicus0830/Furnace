// 공개 API 사용자 블록: 바탕 상태 + 칸 표시로 놓이고, 표시가 있는 칸은 바탕 블록의 바닐라 반응 대신 플러그인 동작이 받으며,
// 칸 상태가 바뀌면 표시가 빠지고, 등록이 빠지면 바닐라로 돌아가며, 표시는 청크 영속 데이터로 저장된다.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemUseContext;
import org.domi.furnace.api.item.ItemUseResult;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.custom.CustomBlock;
import org.domi.furnace.api.world.custom.CustomBlockBehavior;
import org.domi.furnace.api.world.custom.CustomBlockSpec;
import org.domi.furnace.api.world.custom.CustomBlockType;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestPluginContexts;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.BlockPlacement;
import org.domi.furnace.server.block.BreakerActor;
import org.domi.furnace.server.block.CustomBlockEntry;
import org.domi.furnace.server.block.CustomBlockHooks;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Hit;
import org.domi.furnace.server.block.InteractionResult;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.item.ItemContext;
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

class CustomBlocksApiTest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);
    private static final BlockData CARRIER = BlockData.parse("minecraft:note_block[instrument=banjo,note=3,powered=false]");
    /** 땅(-61) 바로 위 빈 칸. */
    private static final BlockPos AT = new BlockPos(3, -60, 3);

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private final TestPlugins.Gamma a = new TestPlugins.Gamma();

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

    private <T> T inRegion(Function<Region, T> f) throws Exception {
        return core.world().submitAtChunk(C00, f).get(30, TimeUnit.SECONDS);
    }

    private int carrierState() { return ApiConvert.stateId(CARRIER, core.world().blockRegistry()); }

    private static Pos pos(BlockPos p) { return new Pos(p.x(), p.y(), p.z()); }

    private org.domi.furnace.server.entity.Player player(PlayerInventory inv) {
        var p = new org.domi.furnace.server.entity.Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
        p.inventory(inv);
        p.inventoryHost(new org.domi.furnace.server.entity.Player.InventoryHost() {
            public ItemStack slot(int w) { return inv.get(w); }
            public int selected() { return 0; }
            public void replace(int w, ItemStack expect, ItemStack now) { inv.replace(w, expect, now); }
            public int permissionLevel() { return 0; }
        });
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        return p;
    }

    /** 부른 걸개 이름을 적는 동작. */
    private static class Recording implements CustomBlockBehavior {
        final List<String> calls = new ArrayList<>();
        @Override public void placed(CustomBlock block, Player placer) { calls.add("placed"); }
        @Override public void neighborChanged(CustomBlock block, BlockPos from) { calls.add("neighbor " + from.y()); }
        @Override public void tick(CustomBlock block) { calls.add("tick"); }
        @Override public void randomTick(CustomBlock block) { calls.add("random"); }
        @Override public void removed(CustomBlock block) { calls.add("removed " + block.data().getInt("n")); }
        @Override public List<org.domi.furnace.api.item.ItemStack> drops(CustomBlock block, Player player, org.domi.furnace.api.item.ItemStack tool, Float r) {
            calls.add("drops present=" + block.isPresent());
            return List.of(org.domi.furnace.api.item.ItemStack.of("minecraft:diamond"));
        }
    }

    @Test
    void registrationRejectsUnusableCarriersAndInstallsTheServerEntry() {
        var api = host.customBlocks();
        CustomBlockBehavior none = new CustomBlockBehavior() {};
        assertThrows(IllegalArgumentException.class, () -> api.register(a, "chest", CustomBlockSpec.of(BlockData.of("chest")), none), "블록 엔티티");
        assertThrows(IllegalArgumentException.class, () -> api.register(a, "water", CustomBlockSpec.of(BlockData.of("water")), none), "유체");
        assertThrows(IllegalArgumentException.class, () -> api.register(a, "grass", CustomBlockSpec.of(BlockData.of("short_grass")), none), "덮어 놓을 수 있음");
        assertThrows(IllegalArgumentException.class, () -> api.register(a, "nope", CustomBlockSpec.of(BlockData.of("no_such_block")), none));
        assertThrows(IllegalArgumentException.class, () -> api.register(a, "Bad Name", CustomBlockSpec.of(CARRIER), none));
        assertNull(CustomBlockHooks.get(), "등록이 없으면 서버 입구가 비어 바닐라만");
        CustomBlockType t = api.register(a, "ruby_ore", CustomBlockSpec.of(CARRIER), none);
        assertEquals(a.description().namespace() + ":ruby_ore", t.key());
        assertThrows(IllegalArgumentException.class, () -> api.register(a, "ruby_ore", CustomBlockSpec.of(CARRIER), none), "같은 키");
        assertSame(api, CustomBlockHooks.get());
        assertTrue(api.carrier(carrierState()));
        assertEquals(t, api.type(t.key()).orElseThrow());
        assertTrue(api.unregister(a, "ruby_ore"));
        assertNull(CustomBlockHooks.get());
        assertFalse(api.carrier(carrierState()));
    }

    @Test
    void placedBlockKeepsItsCarrierAgainstNeighbourUpdatesAndDropsItsOwnLoot() throws Exception {
        var rec = new Recording();
        var api = host.customBlocks();
        CustomBlockType t = api.register(a, "ruby_ore", CustomBlockSpec.of(CARRIER), rec);
        var world = host.worldHandle("minecraft:overworld");
        NbtCompound data = new NbtCompound();
        data.putInt("n", 7);
        assertTrue(api.place(world, AT, t, data, null).get(30, TimeUnit.SECONDS));
        int carrier = carrierState();
        Object[] out = inRegion(r -> {
            var level = r.level();
            int placed = level.getBlockState(pos(AT));
            var block = api.atNow(world, AT).orElseThrow();
            int n = block.data().getInt("n");
            // 아래 칸을 바꾸면 바닐라 음표 블록은 악기를 바꾼다 — 사용자 블록은 그대로, 동작의 neighborChanged 만
            level.setBlock(pos(AT).below(), B.defaultState("minecraft:stone"), 3);
            int after = level.getBlockState(pos(AT));
            return new Object[] {placed, n, after, api.keyAtNow(world, AT).orElse(null)};
        });
        assertEquals(carrier, out[0], "바탕 상태로 놓인다");
        assertEquals(7, out[1], "처음 데이터");
        assertEquals(carrier, out[2], "이웃이 바뀌어도 바탕 상태 그대로");
        assertEquals(t.key(), out[3]);
        assertEquals(List.of("placed", "neighbor -61"), rec.calls);

        List<org.domi.furnace.server.entity.ItemEntity> captured = new ArrayList<>();
        Object[] broken = inRegion(r -> {
            var level = r.level();
            var prev = level.setCaptureDrops(captured);
            boolean ok;
            try {
                ok = level.destroyBlock(pos(AT), true);
            } finally {
                level.setCaptureDrops(prev);
            }
            return new Object[] {ok, level.customBlockAt(pos(AT)), B.isAir(level.getBlockState(pos(AT)))};
        });
        assertEquals(true, broken[0]);
        assertNull(broken[1], "부서지면 표시도 빠진다");
        assertEquals(true, broken[2]);
        assertEquals(List.of("placed", "neighbor -61", "drops present=true", "removed 7"), rec.calls, "드롭(칸이 있을 때) → 빠짐(데이터는 읽힌다)");
        assertEquals(1, captured.size());
        assertEquals("minecraft:diamond", org.domi.furnace.server.item.ItemTools.itemName(captured.get(0).getItem()));
    }

    @Test
    void unregisteredMarkFallsBackToVanillaAndIsClearedWhenTheStateChanges() throws Exception {
        var api = host.customBlocks();
        CustomBlockType t = api.register(a, "ruby_ore", CustomBlockSpec.of(CARRIER), new CustomBlockBehavior() {});
        var world = host.worldHandle("minecraft:overworld");
        assertTrue(api.place(world, AT, t, null, null).get(30, TimeUnit.SECONDS));
        api.removeAll(a);
        int carrier = carrierState();
        Object[] out = inRegion(r -> {
            var level = r.level();
            boolean orphanKept = level.customBlockAt(pos(AT)) != null;
            level.setBlock(pos(AT).below(), B.defaultState("minecraft:stone"), 3);   // 바닐라 음표 블록: 아래가 돌이면 basedrum
            int after = level.getBlockState(pos(AT));
            return new Object[] {orphanKept, after, level.customBlockAt(pos(AT))};
        });
        assertEquals(true, out[0], "등록이 빠져도 표시는 보관");
        assertNotEquals(carrier, out[1], "등록이 없으면 바닐라 음표 블록처럼 악기가 바뀐다");
        assertNull(out[2], "칸 상태가 바뀌면 표시가 지워진다");
    }

    @Test
    void itemPlacesTheBlockAndRightClickReachesTheBehaviour() throws Exception {
        var rec = new Recording();
        List<ItemUseContext> uses = new ArrayList<>();
        var api = host.customBlocks();
        CustomBlockType t = api.register(a, "lamp", CustomBlockSpec.of(CARRIER).item(org.domi.furnace.api.item.ItemStack.of("minecraft:paper")),
                new Recording() {
                    { calls.clear(); }
                    @Override public void placed(CustomBlock block, Player placer) { rec.calls.add("placed by " + (placer != null)); }
                    @Override public ItemUseResult use(CustomBlock block, ItemUseContext ctx) { uses.add(ctx); return ItemUseResult.SUCCESS; }
                });
        var items = core.world().itemRegistry();
        ItemStack paper = ApiConvert.item(t.item().withAmount(3), items);
        PlayerInventory inv = new PlayerInventory();
        inv.set(36, paper);
        var p = player(inv);
        Object[] out = inRegion(r -> {
            r.adopt(p);
            var level = r.level();
            var actor = new BreakerActor(p, paper, ItemStack.EMPTY, ItemStack.EMPTY, 0, false, 36);
            Pos ground = pos(AT).below();
            var placed = BlockPlacement.useItemOn(level, actor, 0, new Hit(ground, Dir.UP, 3.5, -60, 3.5, false));
            int state = level.getBlockState(pos(AT));
            var entry = level.customBlockAt(pos(AT));
            // 놓인 블록을 같은 아이템으로 다시 오른쪽 클릭: 블록 동작이 SUCCESS 라 그 위에 또 놓지 않는다
            var used = BlockPlacement.useItemOn(level, actor, 0, new Hit(pos(AT), Dir.UP, 3.5, -59, 3.5, false));
            return new Object[] {placed, state, entry == null ? null : entry.key(), actor.itemInHand(0).count(), used, B.isAir(level.getBlockState(pos(AT).above()))};
        });
        assertEquals(InteractionResult.SUCCESS, out[0]);
        assertEquals(carrierState(), out[1]);
        assertEquals(t.key(), out[2]);
        assertEquals(2, out[3], "놓으면 하나 준다");
        assertEquals(List.of("placed by true"), rec.calls);
        assertEquals(InteractionResult.SUCCESS_SERVER, out[4]);
        assertEquals(true, out[5]);
        assertEquals(1, uses.size());
        assertEquals(AT, uses.get(0).block());
    }

    @Test
    void breakAsDrivesDestroyProgressAndPistonsCannotMoveTheBlock() throws Exception {
        var api = host.customBlocks();
        CustomBlockType t = api.register(a, "ruby_ore", CustomBlockSpec.of(CARRIER).breakAs(BlockData.of("minecraft:iron_ore")), new CustomBlockBehavior() {});
        var world = host.worldHandle("minecraft:overworld");
        assertTrue(api.place(world, AT, t, null, null).get(30, TimeUnit.SECONDS));
        PlayerInventory inv = new PlayerInventory();
        var p = player(inv);
        int carrier = carrierState();
        float[] out = inRegion(r -> {
            r.adopt(p);
            var level = r.level();
            var actor = new BreakerActor(p, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, 0, false, 36);
            int iron = B.defaultState("minecraft:iron_ore");
            float custom = BlockBehaviors.at(level, pos(AT), carrier).getDestroyProgress(carrier, actor, level, pos(AT));
            float ironP = BlockBehaviors.of(iron).getDestroyProgress(iron, actor, level, pos(AT));
            float note = BlockBehaviors.of(carrier).getDestroyProgress(carrier, actor, level, pos(AT));
            boolean pushable = org.domi.furnace.server.block.types.PistonBaseBlock.isPushable(carrier, level, pos(AT), Dir.EAST, false, Dir.EAST);
            boolean correct = BlockBehaviors.at(level, pos(AT), carrier).correctToolForDrops(actor, carrier);
            return new float[] {custom, ironP, note, pushable ? 1 : 0, correct ? 1 : 0};
        });
        assertEquals(out[1], out[0], 0.0F, "캐기 속도는 철광석 그대로");
        assertNotEquals(out[2], out[0], "음표 블록 속도가 아니다");
        assertEquals(0, out[3], "피스톤이 밀지 못한다");
        assertEquals(0, out[4], "맨손은 철광석처럼 드롭 없음");
    }

    @Test
    void scheduledAndRandomTicksReachTheBehaviourWithoutTheLevelRandom() throws Exception {
        var rec = new Recording();
        var api = host.customBlocks();
        CustomBlockType t = api.register(a, "crop", CustomBlockSpec.of(CARRIER).randomlyTicking(true), rec);
        var world = host.worldHandle("minecraft:overworld");
        assertTrue(api.place(world, AT, t, null, null).get(30, TimeUnit.SECONDS));
        Object[] out = inRegion(r -> {
            var level = r.level();
            api.atNow(world, AT).orElseThrow().scheduleTick(1);
            level.runScheduledTicks();
            level.runScheduledTicks();
            long seedProbe = level.random().nextLong();
            return new Object[] {seedProbe, r.chunkAtBlocking(C00)};
        });
        assertTrue(rec.calls.contains("tick"), rec.calls.toString());
        ChunkColumn col = (ChunkColumn) out[1];
        int[] random = {0};
        inRegion(r -> {
            api.randomTicks(r.level(), col, 0, 0, 40_000);   // 시도마다 1/4096 → 평균 약 10번
            return null;
        });
        random[0] = (int) rec.calls.stream().filter("random"::equals).count();
        assertTrue(random[0] > 0, "무작위 틱이 온다: " + rec.calls);
    }

    @Test
    void marksAreSavedInChunkPersistentDataAndTakenBackOnLoad() {
        ChunkColumn col = new ChunkColumn(0);
        int y = col.minY() + 5;
        var data = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        data.putInt("n", 1);
        col.putCustomBlock(2, y, 9, new CustomBlockEntry("test:ruby", data));
        var snap = ChunkSnapshot.forSave(4, -3, col);
        var extra = snap.save().extraNbt();
        assertNotNull(extra);
        var list = extra.getCompound(ChunkSnapshot.CUSTOM_BLOCKS_PDC).getList(ChunkSnapshot.CUSTOM_BLOCKS_KEY);
        assertEquals(1, list.size());
        var row = (org.domi.furnace.server.net.io.nbt.NbtCompound) list.get(0);
        assertArrayEquals(new int[] {4 * 16 + 2, y, -3 * 16 + 9}, (int[]) row.tags().get("pos"), "절대 좌표");
        assertEquals("test:ruby", row.getString("id"));

        ChunkColumn back = new ChunkColumn(0);
        var copy = extra.copy();
        ChunkSnapshot.takeCustomBlocks(copy, back);
        var e = back.customBlockAt(2, y, 9);
        assertNotNull(e);
        assertEquals("test:ruby", e.key());
        assertEquals(1, e.data().getInt("n"));
        assertFalse(copy.contains(ChunkSnapshot.CUSTOM_BLOCKS_PDC), "영속 데이터에 다른 키가 없으면 통째로 빠진다");

        back.setBlock(2, y, 9, B.defaultState("minecraft:stone"));
        assertNull(back.customBlockAt(2, y, 9), "칸을 쓰면 표시가 빠진다");
        assertFalse(back.hasCustomBlocks());
    }

    @Test
    void appearanceMustKeepClientPredictionsOfTheCarrier() {
        var api = host.customBlocks();
        // 같은 충돌·빛·미끄러짐이면 다른 블록으로 보여도 된다
        api.register(a, "stone_look", CustomBlockSpec.of(CARRIER).appearance(BlockData.of("minecraft:stone")), new CustomBlockBehavior() {});
        api.register(a, "bell_look", CustomBlockSpec.of(CARRIER).appearance(BlockData.parse("minecraft:note_block[instrument=bell,note=7]")), new CustomBlockBehavior() {});
        String[][] bad = {
                {"minecraft:oak_slab", "collision shape"},
                {"minecraft:glass", "light"},
                {"minecraft:packed_ice", "movement factors"},
                {"minecraft:bedrock", "unbreakable"},
                {"minecraft:chest", "block entity"},
                {"minecraft:scaffolding", "collision"},
        };
        for (String[] b : bad) {
            var e = assertThrows(IllegalArgumentException.class,
                    () -> api.register(a, "bad", CustomBlockSpec.of(CARRIER).appearance(BlockData.of(b[0])), new CustomBlockBehavior() {}), b[0]);
            assertTrue(e.getMessage().contains(b[1]), b[0] + ": " + e.getMessage());
        }
        assertThrows(IllegalArgumentException.class, () -> CustomBlockSpec.of(CARRIER).appearance(BlockData.of("minecraft:air")));
    }

    @Test
    void clientsSeeTheAppearanceInChunkBodiesResyncAndBreakParticles() throws Exception {
        var api = host.customBlocks();
        CustomBlockType t = api.register(a, "ruby_ore", CustomBlockSpec.of(CARRIER).appearance(BlockData.of("minecraft:stone")), new CustomBlockBehavior() {});
        var world = host.worldHandle("minecraft:overworld");
        assertTrue(api.place(world, AT, t, null, null).get(30, TimeUnit.SECONDS));
        int carrier = carrierState(), stone = B.defaultState("minecraft:stone");
        int idx = ((AT.y() + 64) & 15) << 8 | (AT.z() & 15) << 4 | (AT.x() & 15), sec = (AT.y() + 64) >> 4;
        int[] out = inRegion(r -> {
            ChunkColumn col = r.chunkAtBlocking(C00);
            var level = r.level();
            return new int[] {
                    ChunkSnapshot.of(0, 0, col).sections()[sec].blockAt(idx),
                    ChunkSnapshot.forClient(0, 0, col).sections()[sec].blockAt(idx),
                    level.getBlockState(pos(AT)),
                    level.clientBlockState(pos(AT)),
                    r.clientBlock(AT.x(), AT.y(), AT.z()),
                    CustomBlockHooks.clientState(level, pos(AT), carrier),
                    ChunkSnapshot.forClient(0, 0, col).sections()[sec].packetNonEmpty() == ChunkSnapshot.of(0, 0, col).sections()[sec].packetNonEmpty() ? 1 : 0,
            };
        });
        assertEquals(carrier, out[0], "저장·서버 스냅샷은 바탕 상태");
        assertEquals(stone, out[1], "클라이언트 본문은 모양");
        assertEquals(carrier, out[2]);
        assertEquals(stone, out[3], "되돌려 보내기도 모양");
        assertEquals(stone, out[4]);
        assertEquals(stone, out[5], "부수기 입자 상태도 모양");
        assertEquals(1, out[6], "섹션 개수는 그대로");

        // 등록이 빠지면 모양 세대가 올라 본문이 바탕 상태로 돌아간다
        int before = CustomBlockHooks.epoch();
        assertTrue(api.unregister(a, "ruby_ore"));
        assertTrue(CustomBlockHooks.epoch() > before);
        int back = inRegion(r -> ChunkSnapshot.forClient(0, 0, r.chunkAtBlocking(C00)).sections()[sec].blockAt(idx));
        assertEquals(carrier, back);
    }

    @Test
    void breakSpeedIsScaledOnlyForTheBreakingClientWhileDigging() throws Exception {
        var api = host.customBlocks();
        CustomBlockType t = api.register(a, "ruby_ore", CustomBlockSpec.of(CARRIER).appearance(BlockData.of("minecraft:stone"))
                .breakAs(BlockData.of("minecraft:iron_ore")), new CustomBlockBehavior() {});
        var world = host.worldHandle("minecraft:overworld");
        assertTrue(api.place(world, AT, t, null, null).get(30, TimeUnit.SECONDS));
        PlayerInventory inv = new PlayerInventory();
        var p = player(inv);
        p.applyMove(AT.x() + 0.5, AT.y(), AT.z() + 2.5, 0, 0, true);
        int carrier = carrierState(), stone = B.defaultState("minecraft:stone");
        double[] out = inRegion(r -> {
            r.adopt(p);
            var level = r.level();
            var actor = new BreakerActor(p, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, 0, false, 36);
            float server = BlockBehaviors.at(level, pos(AT), carrier).getDestroyProgress(carrier, actor, level, pos(AT));
            float client = BlockBehaviors.of(stone).getDestroyProgress(stone, actor, level, pos(AT));
            double[] seen = new double[3];
            var bb = new org.domi.furnace.server.block.BlockBreaking();
            var hostStub = new org.domi.furnace.server.block.BlockBreaking.Host() {
                public void sendBlockUpdate(org.domi.furnace.server.block.BlockLevel l, Pos at) {}
                public void clientBreakSpeed(double f) { p.clientBreakSpeed(f); }
            };
            bb.handleAction(level, actor, hostStub, pos(AT), org.domi.furnace.server.block.BlockBreaking.START_DESTROY_BLOCK, 320, true);
            seen[0] = p.clientBreakSpeed();
            bb.handleAction(level, actor, hostStub, pos(AT), org.domi.furnace.server.block.BlockBreaking.ABORT_DESTROY_BLOCK, 320, true);
            seen[1] = p.clientBreakSpeed();
            seen[2] = p.attributes().value(org.domi.furnace.server.attribute.Attribute.BLOCK_BREAK_SPEED);
            return new double[] {server, client, seen[0], seen[1], seen[2]};
        });
        assertNotEquals(out[0], out[1], 0.0, "철광석과 돌은 캐는 속도가 다르다");
        assertEquals(out[0] / out[1], out[2], 1e-6, "클라이언트 예측 = 서버 진행");
        assertEquals(1.0, out[3], "그만두면 진짜 값으로");
        assertEquals(1.0, out[4], "서버 속성은 그대로");
    }

    @Test
    void plainVanillaBlocksCanBeShownDifferentlyWithoutTouchingCustomCells() throws Exception {
        var api = host.customBlocks();
        CustomBlockType t = api.register(a, "ruby_ore", CustomBlockSpec.of(CARRIER), new CustomBlockBehavior() {});   // 모양 = 바탕 상태
        var world = host.worldHandle("minecraft:overworld");
        assertTrue(api.place(world, AT, t, null, null).get(30, TimeUnit.SECONDS));
        BlockPos plain = new BlockPos(6, -60, 3);
        int carrier = carrierState(), harp = B.defaultState("minecraft:note_block");
        int sec = (AT.y() + 64) >> 4, custom = ((AT.y() + 64) & 15) << 8 | 3 << 4 | 3, natural = ((AT.y() + 64) & 15) << 8 | 3 << 4 | 6;
        inRegion(r -> r.level().setBlock(pos(plain), carrier, 2));

        int before = CustomBlockHooks.epoch();
        api.showVanillaAs(a, java.util.Map.of(CARRIER, BlockData.of("minecraft:note_block")));
        assertTrue(CustomBlockHooks.epoch() > before, "전에 만든 본문은 버린다");
        assertEquals(BlockData.of("minecraft:note_block").type(), api.vanillaLook(CARRIER).type());
        assertEquals("harp", api.vanillaLook(CARRIER).properties().get("instrument"));
        int[] out = inRegion(r -> {
            var level = r.level();
            var body = ChunkSnapshot.forClient(0, 0, r.chunkAtBlocking(C00)).sections()[sec];
            return new int[] {body.blockAt(natural), body.blockAt(custom), level.clientBlockState(pos(plain)), level.clientBlockState(pos(AT)),
                    r.clientBlock(plain.x(), plain.y(), plain.z()), level.getBlockState(pos(plain)),
                    ChunkSnapshot.forSave(0, 0, r.chunkAtBlocking(C00)).sections()[sec].blockAt(natural)};
        });
        assertEquals(harp, out[0], "진짜 음표 블록은 다른 상태로");
        assertEquals(carrier, out[1], "사용자 블록은 그대로");
        assertEquals(harp, out[2]);
        assertEquals(carrier, out[3]);
        assertEquals(harp, out[4]);
        assertEquals(carrier, out[5], "서버 안은 진짜 상태");
        assertEquals(carrier, out[6], "저장도 진짜 상태");
        assertEquals(harp, CustomBlockHooks.vanillaLook(carrier), "떨어지는 블록 등");

        // 등록이 빠진 사용자 블록은 그냥 놓인 블록처럼 보인다
        assertTrue(api.unregister(a, "ruby_ore"));
        assertEquals(harp, (int) inRegion(r -> ChunkSnapshot.forClient(0, 0, r.chunkAtBlocking(C00)).sections()[sec].blockAt(custom)));
        host.customBlocks().removeAll(a);   // 플러그인이 꺼지면 저절로
        assertNull(CustomBlockHooks.vanillaLooks());
        assertEquals(carrier, (int) inRegion(r -> ChunkSnapshot.forClient(0, 0, r.chunkAtBlocking(C00)).sections()[sec].blockAt(natural)));
    }

    @Test
    void vanillaLooksAreCheckedBeforeAnythingChanges() throws Exception {
        var api = host.customBlocks();
        BlockData note = BlockData.of("minecraft:note_block");
        var bad = new java.util.LinkedHashMap<BlockData, BlockData>();
        bad.put(CARRIER, note);
        bad.put(BlockData.of("minecraft:stone"), BlockData.of("minecraft:glass"));
        assertThrows(IllegalArgumentException.class, () -> api.showVanillaAs(a, bad));
        assertNull(CustomBlockHooks.vanillaLooks(), "하나라도 틀리면 아무것도 바꾸지 않는다");
        for (String from : new String[] {"minecraft:air", "minecraft:chest", "minecraft:water"}) {
            assertThrows(IllegalArgumentException.class, () -> api.showVanillaAs(a, java.util.Map.of(BlockData.of(from), note)), from);
        }
        var b = new TestPlugins.Gamma();
        TestPluginContexts.init(b, host, "blocks-b", tmp);
        api.showVanillaAs(a, java.util.Map.of(CARRIER, note));
        assertThrows(IllegalArgumentException.class, () -> api.showVanillaAs(b, java.util.Map.of(CARRIER, note)), "다른 플러그인이 정한 상태");
        api.showVanillaAs(b, java.util.Map.of(BlockData.of("minecraft:stone"), BlockData.of("minecraft:andesite")));
        api.clearVanillaLooks(a);
        assertEquals("banjo", api.vanillaLook(CARRIER).properties().get("instrument"));
        assertEquals("minecraft:andesite", api.vanillaLook(BlockData.of("minecraft:stone")).type(), "다른 플러그인 것은 남는다");
        api.showVanillaAs(b, java.util.Map.of(BlockData.of("minecraft:stone"), BlockData.of("minecraft:stone")));
        assertNull(CustomBlockHooks.vanillaLooks(), "자기 자신으로 정하면 지운다");
    }
}
