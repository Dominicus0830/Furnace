package org.domi.furnace.compat.nms;

import org.domi.furnace.api.GameVersion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.material.Fluids;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * N2b-6: FAWE 2.16.2 의 1.21.1 어댑터가 켜질 때·편집할 때 닿는 NMS 표면. 정답은 Paper 1.21.1 jar 를 부트스트랩해 잰 값이다
 * (시험 자원 {@code n2b/1.21.10/*.tsv} — 만드는 법은 보고서 docs/feature-parity/compat-nms-n2b6-2026-11-16.md 4장).
 */
class NmsFaweSurfaceTest {

    private static FurnaceTestServer server;
    private static ServerLevel level;
    private static org.domi.furnace.api.world.BlockPos at;

    @BeforeAll
    static void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        var tp = server.join("Fawe");
        server.tick(3);
        var loc = tp.player().location();
        at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
        level = ((CraftWorld) org.domi.furnace.compat.paper.Compat.player(tp.player()).getWorld()).getHandle();
    }

    @AfterAll
    static void stop() { server.close(); }

    @Test
    void versionConstants() {
        assertEquals(org.domi.furnace.api.GameVersion.DATA_VERSION, SharedConstants.getCurrentVersion().dataVersion().version(), "FAWE 는 3953·" + org.domi.furnace.api.GameVersion.DATA_VERSION + " 만 받는다");
        assertEquals("main", SharedConstants.getCurrentVersion().dataVersion().series());
        assertEquals(org.domi.furnace.api.GameVersion.MINECRAFT, SharedConstants.getCurrentVersion().id());
        assertEquals(org.domi.furnace.api.GameVersion.PROTOCOL, SharedConstants.getProtocolVersion());
        assertTrue(SharedConstants.getCurrentVersion().stable());
    }

    /** Paper 1.21.1 에서 잰 표(ChunkStep#getAccumulatedRadiusOf, 단계마다 empty … 그 단계). */
    private static final String GENERATION = "minecraft:empty:0, minecraft:structure_starts:0,0, minecraft:structure_references:8,8,0, minecraft:biomes:8,8,0,0, "
            + "minecraft:noise:9,9,1,1,0, minecraft:surface:9,9,1,1,0,0, minecraft:carvers:9,9,1,1,0,0,0, minecraft:features:10,10,2,2,1,1,1,0, "
            + "minecraft:initialize_light:10,10,2,2,1,1,1,0,0, minecraft:light:11,11,3,3,2,2,2,1,1,0, minecraft:spawn:11,11,3,3,2,2,2,1,1,0,0, "
            + "minecraft:full:11,11,3,3,2,2,2,1,1,0,0,0, ";
    private static final String LOADING = "minecraft:empty:0, minecraft:structure_starts:0,0, minecraft:structure_references:0,0,0, minecraft:biomes:0,0,0,0, "
            + "minecraft:noise:0,0,0,0,0, minecraft:surface:0,0,0,0,0,0, minecraft:carvers:0,0,0,0,0,0,0, minecraft:features:0,0,0,0,0,0,0,0, "
            + "minecraft:initialize_light:0,0,0,0,0,0,0,0,0, minecraft:light:0,0,0,0,0,0,0,0,0,0, minecraft:spawn:0,0,0,0,0,0,0,0,0,0,0, "
            + "minecraft:full:0,0,0,0,0,0,0,0,0,0,0,0, ";

    private static String table(ChunkPyramid p) {
        StringBuilder sb = new StringBuilder();
        for (ChunkStatus to : ChunkStatus.getStatusList()) {
            ChunkStep st = p.getStepTo(to);
            sb.append(to.getName()).append(':');
            for (ChunkStatus s : ChunkStatus.getStatusList()) {
                if (s.getIndex() > to.getIndex()) break;
                sb.append(st.getAccumulatedRadiusOf(s)).append(',');
            }
            sb.append(' ');
        }
        return sb.toString();
    }

    @Test
    void chunkPyramidsMatchPaper() {
        assertEquals(GENERATION, table(ChunkPyramid.GENERATION_PYRAMID));
        assertEquals(LOADING, table(ChunkPyramid.LOADING_PYRAMID));
        // FAWE 빛 티켓 수준 = MAX_VIEW_DISTANCE + 이 값
        assertEquals(0, ChunkPyramid.LOADING_PYRAMID.getStepTo(ChunkStatus.FULL).getAccumulatedRadiusOf(ChunkStatus.LIGHT));
    }

    @Test
    void randomSourceMatchesPaperSequence() {
        RandomSource r = RandomSource.create(12345L);
        assertEquals(1553932502, r.nextInt());
        assertEquals(80, r.nextInt(100));
        assertEquals(-1236052134575208584L, r.nextLong());
        assertEquals(0.8330913f, r.nextFloat());
        assertEquals(0.03767297158354166, r.nextDouble());
        assertEquals(-0.4407738936154255, r.nextGaussian());
        assertTrue(r.nextBoolean());
        assertEquals(51, r.nextInt(64));
    }

    @Test
    void blockStatePropertiesMatchPaperAndAreTheBlocksOwnObjects() throws Exception {
        List<String> rows = lines("/n2b/" + GameVersion.RESOURCE_TAG + "/block-state-properties.tsv", false);
        assertEquals(117, rows.size());
        List<String> seen = new ArrayList<>();
        for (Field f : BlockStateProperties.class.getDeclaredFields()) {
            if (!Modifier.isStatic(f.getModifiers()) || !(f.get(null) instanceof Property<?> p)) continue;
            seen.add(f.getName() + "\t" + p.getClass().getSimpleName() + "\t" + p.getName() + "\t" + String.join(",", names(p)));
        }
        assertEquals(rows, seen, "필드 순서·종류·이름·값 순서까지 Paper 와 같다");
        // 블록이 쓰는 속성과 같은 객체(바닐라에서도 블록들이 이 상수를 나눠 쓴다)
        Block furnace = BuiltInRegistries.BLOCK.getValue(ResourceLocation.withDefaultNamespace("furnace"));
        assertSame(BlockStateProperties.HORIZONTAL_FACING, furnace.getStateDefinition().getProperty("facing"));
        Block piston = BuiltInRegistries.BLOCK.getValue(ResourceLocation.withDefaultNamespace("piston"));
        assertSame(BlockStateProperties.FACING, piston.getStateDefinition().getProperty("facing"));
        Block hopper = BuiltInRegistries.BLOCK.getValue(ResourceLocation.withDefaultNamespace("hopper"));
        assertSame(BlockStateProperties.FACING_HOPPER, hopper.getStateDefinition().getProperty("facing"));
        Block water = BuiltInRegistries.BLOCK.getValue(ResourceLocation.withDefaultNamespace("water"));
        assertSame(BlockStateProperties.LEVEL, water.getStateDefinition().getProperty("level"));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static List<String> names(Property p) {
        List<String> out = new ArrayList<>();
        for (Object v : p.getPossibleValues()) out.add(p.getName((Comparable) v));
        return out;
    }

    /**
     * FAWE PaperweightBlockMaterial 이 읽는 술어를 상태 27,318 개 모두 Paper 와 견준다. 피스톤 반응은 Paper 값이다 — Paper 는 부술 수 없는 블록 10종
     * (기반암·차단벽·엔드 차원문 틀 등)을 늘 BLOCK 으로 준다(바닐라 블록 속성은 NORMAL).
     */
    @Test
    void blockMaterialPredicatesMatchPaperForEveryState() throws Exception {
        var g = EmptyBlockGetter.INSTANCE;
        var z = BlockPos.ZERO;
        List<String> diffs = new ArrayList<>();
        java.util.Map<String, Integer> cols = new java.util.TreeMap<>();
        int n = 0;
        for (String row : lines("/n2b/" + GameVersion.RESOURCE_TAG + "/material-oracle.tsv.gz", true)) {
            if (row.startsWith("#")) continue;
            String[] c = row.split("\t");
            int id = Integer.parseInt(c[0]);
            BlockState s = Block.stateById(id);
            Block b = s.getBlock();
            String mine = id + "\t" + s.getLightBlock() + "\t" + bit(s.isSolidRender()) + "\t" + bit(s.canOcclude()) + "\t"
                    + bit(Block.isShapeFullBlock(s.getShape(g, z))) + "\t" + bit(s.isSignalSource()) + "\t" + s.getLightEmission() + "\t"
                    + s.getPistonPushReaction().name() + "\t" + bit(s.blocksMotion()) + "\t" + bit(s.canBeReplaced()) + "\t" + bit(s.getFluidState().is(Fluids.EMPTY)) + "\t"
                    + s.destroySpeed + "\t" + b.getExplosionResistance() + "\t" + b.getFriction() + "\t" + b.defaultMapColor().col + "\t"
                    + bit(s.isRandomlyTicking()) + "\t" + bit(s.isAir()) + "\t" + bit(b instanceof EntityBlock);
            if (!mine.equals(row)) {
                String[] m = mine.split("\t");
                for (int k = 1; k < c.length; k++) if (!c[k].equals(m[k])) cols.merge(HEAD[k], 1, Integer::sum);
                if (diffs.size() < 20) diffs.add("Paper " + row + "\nFurnace " + mine + "  (" + s + ")");
            }
            n++;
        }
        assertEquals(27866, n);
        assertEquals(java.util.Map.of(), cols, () -> String.join("\n", diffs));
    }

    private static final String[] HEAD = {"id", "lightBlock", "solidRender", "canOcclude", "fullShape", "signal", "emission", "push", "blocksMotion",
            "replaceable", "fluidEmpty", "destroySpeed", "resistance", "friction", "mapCol", "randomTick", "air", "entityBlock"};

    private static String bit(boolean b) { return b ? "1" : "0"; }

    private static List<String> lines(String resource, boolean gz) throws Exception {
        var in = NmsFaweSurfaceTest.class.getResourceAsStream(resource);
        assertNotNull(in, resource);
        try (var r = new BufferedReader(new InputStreamReader(gz ? new GZIPInputStream(in) : in, StandardCharsets.UTF_8))) {
            return r.lines().filter(l -> !l.isEmpty()).toList();
        }
    }

    @Test
    void dataLayerIsVanillaNibbleArray() {
        DataLayer d = new DataLayer();
        assertTrue(d.isEmpty());
        assertEquals(0, d.get(3, 4, 5));
        d.set(3, 4, 5, 9);
        assertEquals(9, d.get(3, 4, 5));
        assertEquals(2048, d.getData().length);
        // 칸 순서 YZX, 짝수 칸이 아래 니블: (1,0,0) 은 0 번 바이트의 위 니블
        d.set(1, 0, 0, 0xA);
        assertEquals((byte) 0xA0, (byte) (d.getData()[0] & 0xF0));
        DataLayer f = new DataLayer(15);
        assertTrue(f.isDefinitelyFilledWith(15));
        assertEquals(15, f.get(7, 7, 7));
        assertEquals((byte) 0xFF, f.getData()[100]);
        DataLayer c = d.copy();
        c.set(3, 4, 5, 1);
        assertEquals(9, d.get(3, 4, 5), "사본은 따로");
    }

    /** FAWE 어댑터·플랫폼 어댑터의 정적 초기화와 생성자가 하는 리플렉션 찾기(이름·인자 그대로). 하나라도 없으면 FAWE 어댑터가 올라오지 않는다. */
    @Test
    void faweReflectiveLookupsResolve() throws Exception {
        Class<?> scc = net.minecraft.server.level.ServerChunkCache.class;
        scc.getDeclaredMethod("getChunkFutureMainThread", int.class, int.class, ChunkStatus.class, boolean.class);
        scc.getDeclaredField("mainThreadProcessor");
        org.bukkit.craftbukkit.CraftServer.class.getDeclaredField("worlds");
        Class<?> pc = net.minecraft.world.level.chunk.PalettedContainer.class;
        Field data = pc.getDeclaredField("data");
        Class<?> dataClazz = data.getType();
        assertTrue(dataClazz.getDeclaredConstructors().length > 0);
        dataClazz.getDeclaredField("storage");
        dataClazz.getDeclaredField("palette");
        Class<?> lcs = net.minecraft.world.level.chunk.LevelChunkSection.class;
        lcs.getDeclaredField("tickingFluidCount");
        lcs.getDeclaredField("tickingBlockCount");
        lcs.getDeclaredField("biomes");
        net.minecraft.world.level.block.state.StateHolder.class.getDeclaredField("propertiesCodec");
        net.minecraft.server.level.ChunkMap.class.getDeclaredMethod("getVisibleChunkIfPresent", long.class);
        LevelChunk.class.getDeclaredMethod("removeGameEventListener", net.minecraft.world.level.block.entity.BlockEntity.class, ServerLevel.class);
        LevelChunk.class.getDeclaredMethod("removeBlockEntityTicker", BlockPos.class);
        net.minecraft.world.level.block.entity.BlockEntity.class.getDeclaredField("remove");
        net.minecraft.world.level.Level.class.getDeclaredMethod("moonrise$getEntityLookup");
        ca.spottedleaf.moonrise.patches.chunk_system.level.entity.ChunkEntitySlices.class.getDeclaredMethod("getAllEntities");
        Method get = pc.getDeclaredMethod("get", int.class);
        assertTrue(Modifier.isPublic(get.getModifiers()), "Paper 는 공개");
        assertTrue(Modifier.isPublic(pc.getDeclaredField("registry").getModifiers()), "Paper 는 공개 필드");
        net.minecraft.world.level.block.state.properties.BlockStateProperties.class.getDeclaredFields();
        // PaperweightMapChunkUtil
        Class<?> pd = net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData.class;
        pd.getDeclaredField("TWO_MEGABYTES");
        pd.getDeclaredField("heightmaps");
        pd.getDeclaredField("buffer");
        pd.getDeclaredField("blockEntitiesData");
        Class<?> lp = net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket.class;
        lp.getDeclaredField("x");
        lp.getDeclaredField("z");
        lp.getDeclaredField("chunkData");
        // Paper 서술자 생성자 (PalettedContainer, PalettedContainer)
        lcs.getConstructor(net.minecraft.world.level.chunk.PalettedContainer.class, net.minecraft.world.level.chunk.PalettedContainer.class);
    }

    @Test
    void chunkHolderSeesLoadedChunksOnly() throws Exception {
        var map = level.getChunkSource().chunkMap;
        int cx = Math.floorDiv(at.x(), 16), cz = Math.floorDiv(at.z(), 16);
        ChunkHolder h = server.onRegion(at, () -> map.getVisibleChunkIfPresent(ChunkPos.asLong(cx, cz)));
        assertNotNull(h, () -> "플레이어 청크는 올라와 있다: " + cx + "," + cz + " hasChunk=" + level.getChunkSource().hasChunk(cx, cz) + " world=" + level.getWorld().getName());
        // 주인 region 에서 묻는다(다른 스레드는 공개 스냅샷 — 첫 틱 전에는 아직 없을 수 있다, N2b-3)
        LevelChunk c = server.onRegion(at, () -> h.getTickingChunkFuture().getNow(ChunkHolder.UNLOADED_LEVEL_CHUNK).orElse(null));
        assertNotNull(c);
        assertEquals(cx, c.locX);
        assertEquals(cz, c.locZ);
        assertSame(level, c.level);
        assertNull(map.getVisibleChunkIfPresent(ChunkPos.asLong(100_000, 100_000)), "안 올라온 청크는 없다");
        assertFalse(ChunkHolder.UNLOADED_LEVEL_CHUNK.isSuccess());
    }

    @Test
    void chunkViewPacketRefreshesOncePerPacketObject() {
        int cx = Math.floorDiv(at.x(), 16), cz = Math.floorDiv(at.z(), 16);
        var packet = server.onRegion(at, () -> new net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket(
                level.getChunkSource().getChunkNow(cx, cz), level.getChunkSource().getLightEngine(), null, null, false));
        assertEquals(cx, packet.getX());
        assertEquals(cz, packet.getZ());
        assertNull(packet.getChunkData(), "청크 본문은 shim 에서 만들지 않는다 — 보낼 때 서버가 다시 보낸다");
        assertTrue(ChunkRefreshPackets.isRefresh(packet));
        LevelChunk c = ChunkRefreshPackets.claim(packet);
        assertNotNull(c);
        assertEquals(cx, c.locX);
        assertNull(ChunkRefreshPackets.claim(packet), "같은 패킷 객체는 한 번만 다시 보낸다");
        assertTrue(ChunkRefreshPackets.isRefresh(packet), "보낸 뒤에도 보기 패킷으로 안다(바이트로 바꾸지 않는다)");
    }

    /**
     * T-197: Paper 처럼 로드된 청크만 받아(같은 청크는 한 번) 서버가 빛을 다시 계산하고, 청크마다 콜백(받은 순서와 무관한 집합) 뒤 onComplete(받은 수).
     * 돌려주는 값 = 받은 수. 콜백은 한 줄 콜백 스레드에서(region 스레드 아님).
     */
    @Test
    void relightRequestRecomputesAndRunsCallbacks() throws Exception {
        int cx = Math.floorDiv(at.x(), 16), cz = Math.floorDiv(at.z(), 16);
        ChunkPos here = new ChunkPos(cx, cz), far = new ChunkPos(cx + 100_000, cz);
        List<ChunkPos> got = java.util.Collections.synchronizedList(new ArrayList<>());
        List<String> threads = java.util.Collections.synchronizedList(new ArrayList<>());
        var done = new java.util.concurrent.CompletableFuture<Integer>();
        int n = level.getChunkSource().getLightEngine().starlight$serverRelightChunks(List.of(here, here, far), p -> {
            got.add(p);
            threads.add(Thread.currentThread().getName());
        }, done::complete);
        assertEquals(1, n, "로드된 청크만, 한 번");
        assertEquals(1, done.get(30, java.util.concurrent.TimeUnit.SECONDS));
        assertEquals(List.of(here), got);
        assertTrue(threads.stream().allMatch(t -> t.startsWith("furnace-relight-callback-")), threads.toString());
        var none = new java.util.concurrent.CompletableFuture<Integer>();
        assertEquals(0, level.getChunkSource().getLightEngine().starlight$serverRelightChunks(List.of(far), p -> { throw new AssertionError(); },
                none::complete));
        assertEquals(0, none.get(10, java.util.concurrent.TimeUnit.SECONDS), "받은 것이 없어도 onComplete(0)");
    }

    @Test
    void dataComponentPatchCodecIsARealCodec() {
        assertTrue(net.minecraft.core.component.DataComponentPatch.EMPTY.isEmpty());
        assertNotNull(net.minecraft.core.component.DataComponentPatch.CODEC);
        // 쓰고 읽는 것은 NmsComponentCodecTest(T-200)
        var enc = net.minecraft.core.component.DataComponentPatch.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, net.minecraft.core.component.DataComponentPatch.EMPTY);
        assertEquals(new net.minecraft.nbt.CompoundTag(), enc.getOrThrow(IllegalStateException::new));
    }

    @Test
    @SuppressWarnings("unchecked")
    void craftServerWorldsIsALiveReadOnlyViewOfTheServerWorlds() throws Exception {
        Field f = org.bukkit.craftbukkit.CraftServer.class.getDeclaredField("worlds");
        f.setAccessible(true);
        java.util.Map<String, org.bukkit.World> worlds = (java.util.Map<String, org.bukkit.World>) f.get(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        var expected = Bukkit.getWorlds();
        assertFalse(expected.isEmpty());
        assertEquals(expected.size(), worlds.size());
        for (org.bukkit.World w : expected) {
            String key = w.getName().toLowerCase(java.util.Locale.ROOT);
            assertSame(w, worlds.get(key), key);
            assertTrue(worlds.containsKey(key));
            assertSame(w, worlds.get(key), "같은 월드 객체");
        }
        assertNull(worlds.get("no_such_world"));
        assertNull(worlds.remove("no_such_world"), "이미 없는 이름을 지우는 것은 아무 일도 없다(월드를 내린 뒤 표를 정리하는 코드)");
        var first = expected.get(0);
        assertTrue(org.junit.jupiter.api.Assertions.assertThrows(UnsupportedNmsCall.class, () -> worlds.put("x", first)).getMessage().contains("Server#createWorld"));
        var rm = org.junit.jupiter.api.Assertions.assertThrows(UnsupportedNmsCall.class, () -> worlds.remove(first.getName().toLowerCase(java.util.Locale.ROOT)));
        assertTrue(rm.getMessage().contains("Furnace#unloadWorld"), rm.getMessage());
        org.junit.jupiter.api.Assertions.assertThrows(UnsupportedNmsCall.class, worlds::clear);
        assertEquals(expected.size(), worlds.size(), "고치려던 시도가 월드를 바꾸지 않는다");
    }

    @Test
    void privateBlockEntityHelpersExistWithPaperSignatures() throws Exception {
        LevelChunk chunk = level.getChunkAt(new BlockPos(at.x(), at.y(), at.z()));
        Method listener = LevelChunk.class.getDeclaredMethod("removeGameEventListener", net.minecraft.world.level.block.entity.BlockEntity.class, ServerLevel.class);
        Method ticker = LevelChunk.class.getDeclaredMethod("removeBlockEntityTicker", BlockPos.class);
        listener.setAccessible(true);
        ticker.setAccessible(true);
        // 바닐라: null 블록 엔티티는 NPE, 블록 엔티티가 없는 칸(이 청크 밖 포함)의 틱터 떼기·지우기는 할 일이 없다(T-198 — 쓰기 길은 NmsBlockEntityWriteTest)
        var e1 = org.junit.jupiter.api.Assertions.assertThrows(java.lang.reflect.InvocationTargetException.class, () -> listener.invoke(chunk, null, level));
        assertTrue(e1.getCause() instanceof NullPointerException, String.valueOf(e1.getCause()));
        server.onRegion(at, () -> {
            try {
                ticker.invoke(chunk, BlockPos.ZERO);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
            chunk.removeBlockEntity(BlockPos.ZERO);
            return null;
        });
    }

    @Test
    void statesCarryARealPropertiesCodecWhenDataFixerUpperIsVisible() throws Exception {
        Field f = net.minecraft.world.level.block.state.StateHolder.class.getDeclaredField("propertiesCodec");
        f.setAccessible(true);
        // 시험 클래스패스에는 DFU 대역이 있어 보인다 — 코덱 객체가 상태마다 있다(null 이 아니다). 안 보이는 서버에서는 null 이다.
        assertTrue(NmsDfu.visible());
        for (Block b : new Block[] {net.minecraft.world.level.block.Blocks.OAK_STAIRS, net.minecraft.world.level.block.Blocks.STONE, net.minecraft.world.level.block.Blocks.WATER}) {
            assertNotNull(f.get(b.defaultBlockState()), b.toString());
            assertNotNull(f.get(b.defaultBlockState().getFluidState()), b.toString());
        }
        assertNotNull(f.get(Fluids.WATER.defaultFluidState()));
        assertEquals("PropertiesCodec[BlockState]", f.get(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()).toString());
    }

    @Test
    void referencesHaveVanillaTypeNames() {
        assertEquals("block_entity", net.minecraft.util.datafix.fixes.References.BLOCK_ENTITY.typeName());
        assertEquals("@item_stack", net.minecraft.util.datafix.fixes.References.ITEM_STACK.toString());
        assertEquals("saved_data/chunks", net.minecraft.util.datafix.fixes.References.SAVED_DATA_FORCED_CHUNKS.typeName());
    }

    /** T-199: FAWE LegacyMapper 가 1631 → 지금 판 로 올리는 길(DataFixers.update). 서버 데이터 픽서로 이름·상태·아이템이 바닐라 결과로 올라간다. */
    @Test
    void dataFixerUpgradesLegacyNames() {
        var fixer = net.minecraft.util.datafix.DataFixers.getDataFixer();
        // FAWE 는 NbtOps 상수를 Dynamic 에 넣고, 고치기는 ops 를 건드리지 않고 입력의 ops 를 새 Dynamic 에 넘긴다.
        com.mojang.serialization.DynamicOps<net.minecraft.nbt.Tag> ops = net.minecraft.nbt.NbtOps.INSTANCE;
        var grass = fixer.update(net.minecraft.util.datafix.fixes.References.BLOCK_NAME,
                new com.mojang.serialization.Dynamic<net.minecraft.nbt.Tag>(ops, net.minecraft.nbt.StringTag.valueOf("minecraft:grass")), 1631, org.domi.furnace.api.GameVersion.DATA_VERSION);
        assertEquals("minecraft:short_grass", ((net.minecraft.nbt.StringTag) grass.getValue()).value());
        var dye = fixer.update(net.minecraft.util.datafix.fixes.References.ITEM_NAME,
                new com.mojang.serialization.Dynamic<net.minecraft.nbt.Tag>(ops, net.minecraft.nbt.StringTag.valueOf("minecraft:rose_red")), 1631, org.domi.furnace.api.GameVersion.DATA_VERSION);
        assertEquals("minecraft:red_dye", ((net.minecraft.nbt.StringTag) dye.getValue()).value());
        var state = new net.minecraft.nbt.CompoundTag();
        state.putString("Name", "minecraft:sign");
        var props = new net.minecraft.nbt.CompoundTag();
        props.putString("rotation", "7");
        state.put("Properties", props);
        var fixed = fixer.update(net.minecraft.util.datafix.fixes.References.BLOCK_STATE,
                new com.mojang.serialization.Dynamic<net.minecraft.nbt.Tag>(ops, state), 1631, org.domi.furnace.api.GameVersion.DATA_VERSION);
        var out = (net.minecraft.nbt.CompoundTag) fixed.getValue();
        assertEquals("minecraft:oak_sign", out.getStringOr("Name", ""));
        assertEquals("7", out.getCompoundOrEmpty("Properties").getStringOr("rotation", ""));
        // 같은 판이거나 새 판은 그대로, 못 다루는 종류는 그대로(경고만)
        var same = new com.mojang.serialization.Dynamic<net.minecraft.nbt.Tag>(ops, net.minecraft.nbt.StringTag.valueOf("minecraft:grass"));
        assertSame(same, fixer.update(net.minecraft.util.datafix.fixes.References.BLOCK_NAME, same, org.domi.furnace.api.GameVersion.DATA_VERSION, org.domi.furnace.api.GameVersion.DATA_VERSION));
        assertSame(same, fixer.update(net.minecraft.util.datafix.fixes.References.CHUNK, same, 1631, org.domi.furnace.api.GameVersion.DATA_VERSION));
    }

    /** 배선 시험(#436 검토): 종류마다 올바른 서버 픽서 조각에 이어졌는지 — 아이템 칸·블록 엔티티·엔티티가 서로 바뀌어 이어지면 결과가 달라진다. */
    @Test
    void dataFixerWiresEachTypeToItsOwnFixer() {
        var fixer = net.minecraft.util.datafix.DataFixers.getDataFixer();
        com.mojang.serialization.DynamicOps<net.minecraft.nbt.Tag> ops = null;
        // 아이템 칸(1631): id 가 바뀌고 Count 가 count 로
        var item = new net.minecraft.nbt.CompoundTag();
        item.putString("id", "minecraft:rose_red");
        item.putByte("Count", (byte) 3);
        var itemOut = (net.minecraft.nbt.CompoundTag) fixer.update(net.minecraft.util.datafix.fixes.References.ITEM_STACK,
                new com.mojang.serialization.Dynamic<net.minecraft.nbt.Tag>(ops, item), 1631, org.domi.furnace.api.GameVersion.DATA_VERSION).getValue();
        assertEquals("minecraft:red_dye", itemOut.getStringOr("id", ""));
        assertEquals(3, itemOut.getIntOr("count", 0));
        // 블록 엔티티(1631): 표지판 글이 앞뒤 글(front_text)로
        var sign = new net.minecraft.nbt.CompoundTag();
        sign.putString("id", "minecraft:sign");
        sign.putString("Text1", "{\"text\":\"a\"}");
        sign.putString("Text2", "");
        sign.putString("Text3", "");
        sign.putString("Text4", "");
        sign.putInt("x", 1);
        sign.putInt("y", 2);
        sign.putInt("z", 3);
        var signOut = (net.minecraft.nbt.CompoundTag) fixer.update(net.minecraft.util.datafix.fixes.References.BLOCK_ENTITY,
                new com.mojang.serialization.Dynamic<net.minecraft.nbt.Tag>(ops, sign), 1631, org.domi.furnace.api.GameVersion.DATA_VERSION).getValue();
        assertTrue(signOut.contains("front_text"), "block_entity 는 블록 엔티티 픽서로: " + signOut);
        assertFalse(signOut.contains("Text1"));
        // 엔티티(2230): id 가 바뀐다
        var pig = new net.minecraft.nbt.CompoundTag();
        pig.putString("id", "minecraft:zombie_pigman");
        var pigOut = (net.minecraft.nbt.CompoundTag) fixer.update(net.minecraft.util.datafix.fixes.References.ENTITY,
                new com.mojang.serialization.Dynamic<net.minecraft.nbt.Tag>(ops, pig), 2230, org.domi.furnace.api.GameVersion.DATA_VERSION).getValue();
        assertEquals("minecraft:zombified_piglin", pigOut.getStringOr("id", ""));
        // 종류가 바뀌어 이어졌다면 같은 입력의 결과가 달라진다 — 아이템 모양을 블록 엔티티로 올려도 id 는 그대로(블록 엔티티 표에 rose_red 가 없다)
        var itemAsBe = (net.minecraft.nbt.CompoundTag) fixer.update(net.minecraft.util.datafix.fixes.References.BLOCK_ENTITY,
                new com.mojang.serialization.Dynamic<net.minecraft.nbt.Tag>(ops, item), 1631, org.domi.furnace.api.GameVersion.DATA_VERSION).getValue();
        assertEquals("minecraft:rose_red", itemAsBe.getStringOr("id", ""));
    }

    /** 서버는 자기 판(지금 판)까지만 올린다 — 다른 목표 판으로 부르면 지금 판 로 올린 값을 주지 않고 그대로. */
    @Test
    void dataFixerOnlyUpgradesToTheServerVersion() {
        var fixer = net.minecraft.util.datafix.DataFixers.getDataFixer();
        com.mojang.serialization.DynamicOps<net.minecraft.nbt.Tag> ops = null;
        var in = new com.mojang.serialization.Dynamic<net.minecraft.nbt.Tag>(ops, net.minecraft.nbt.StringTag.valueOf("minecraft:grass"));
        assertSame(in, fixer.update(net.minecraft.util.datafix.fixes.References.BLOCK_NAME, in, 1631, 2000));
        assertSame(in, fixer.update(net.minecraft.util.datafix.fixes.References.BLOCK_NAME, in, 1631, 4000));
        assertEquals("minecraft:short_grass", ((net.minecraft.nbt.StringTag) fixer.update(net.minecraft.util.datafix.fixes.References.BLOCK_NAME, in, 1631, org.domi.furnace.api.GameVersion.DATA_VERSION).getValue()).value());
        // 같은 데이터 꼴을 쓰는 바로 앞 판(1.21 = 3953, 1.21.2 = 4080)을 목표로 부르는 플러그인이 있다(NBT-API) — 결과가 같으니 올린다
        int sameFormat = org.domi.furnace.api.GameVersion.DATA_VERSION >= 4080 ? 4080 : 3953;
        assertEquals("minecraft:short_grass", ((net.minecraft.nbt.StringTag) fixer.update(net.minecraft.util.datafix.fixes.References.BLOCK_NAME, in, 1631, sameFormat).getValue()).value());
    }
}
