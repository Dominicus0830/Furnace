// 엑스레이 막기: 보내는 청크에서 가려지는 칸이 규칙과 같은지, 드러난 칸이 플레이어에게 진짜로 가는지, 월드는 그대로인지.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufInputStream;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.block.BlockInfo;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.identity.PacketTape;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.protocol.play.BlockUpdate;
import org.domi.furnace.server.net.protocol.play.LevelChunkWithLight;
import org.domi.furnace.server.net.protocol.play.SectionBlocksUpdate;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.gen.WorldSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AntiXrayTest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);
    private static final int MIN_Y = -64, SECTIONS = 24;

    private final BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private final AntiXraySettings on = AntiXraySettings.DEFAULT.withEnabled(true);
    private FurnaceSchedulerImpl sched;
    private ExecutorService io;
    private World w;
    private volatile boolean bypass;

    @AfterEach
    void close() {
        if (io != null) io.shutdownNow();
        if (sched != null) sched.close();
    }

    private int id(String name) { return reg.defaultStateId("minecraft:" + name); }

    /** 땅속에 광석·상자·굴·용암이 섞인 지형(좌표에서만 정해진다). 섹션 -3 은 심층암뿐, 다이아만 있는 섹션도 하나 있다. */
    private WorldSource ores() {
        String[] mix = {"diamond_ore", "deepslate_diamond_ore", "redstone_ore", "chest", "ender_chest", "clay", "air", "lava", "glass", "dirt", "oak_planks", "spawner"};
        return (cx, cz) -> {
            ChunkColumn c = new ChunkColumn(0, reg.directBits(), 7, MIN_Y, SECTIONS);
            Random r = new Random(cx * 341873128712L ^ cz * 132897987541L);
            for (int y = MIN_Y; y < 90; y++) {
                int s = Math.floorDiv(y, 16);
                for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    int st = s == -3 ? id("deepslate") : s == 1 && (cx & 1) == 0 ? id("diamond_ore")
                            : r.nextInt(100) < 12 ? id(mix[r.nextInt(mix.length)]) : id(y < 0 ? "deepslate" : "stone");
                    c.setGeneratedBlock(x, y, z, st);
                }
            }
            return c;
        };
    }

    private World world() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        io = Executors.newSingleThreadExecutor();
        w = new World(ores(), new ChunkWorkerPool(1), sched, 1, 16, 2, 2, reg.directBits(), 7, io);
        w.levelServices(new org.domi.furnace.server.block.LevelServices.Delegating(w.levelServices()) {
            @Override
            public int gameRuleInt(String name) { return name.equals("randomTickSpeed") ? 0 : super.gameRuleInt(name); }

            @Override
            public boolean antiXrayBypass(Player p) { return bypass; }
        });
        return w;
    }

    private <T> T at(ChunkPos cp, java.util.function.Function<Region, T> f) throws Exception { return w.submitAtChunk(cp, f).get(20, TimeUnit.SECONDS); }

    private void load(int r) throws Exception {
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            ChunkPos cp = new ChunkPos(x, z);
            at(cp, rg -> rg.loadChunk(cp)).get(20, TimeUnit.SECONDS);
        }
    }

    private byte[] body(ChunkPos cp, boolean plain) throws Exception { return w.serializedChunkBodyFor(cp, false, plain).get(20, TimeUnit.SECONDS); }

    // ------------------------------------------------------------------ 클라이언트 쪽 읽기

    private record Decoded(int cx, int cz, int[][] sections, int blockEntities) {
        int at(int x, int y, int z) { return sections[(y - MIN_Y) >> 4][((y - MIN_Y) & 15) << 8 | z << 4 | x]; }
    }

    private static Decoded decode(byte[] body) {
        ByteBuf b = Unpooled.wrappedBuffer(body);
        int cx = b.readInt(), cz = b.readInt();
        try {
            NbtIo.readUnnamed(new ByteBufInputStream(b));
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
        Types.readVarInt(b);
        int[][] out = new int[SECTIONS][];
        for (int s = 0; s < SECTIONS; s++) {
            b.readShort();
            out[s] = container(b, 4096, 8);
            container(b, 64, 3);
        }
        return new Decoded(cx, cz, out, Types.readVarInt(b));
    }

    private static int[] container(ByteBuf b, int size, int maxIndirect) {
        int bits = b.readUnsignedByte();
        int[] out = new int[size], pal = null;
        if (bits == 0) {
            Arrays.fill(out, Types.readVarInt(b));
            Types.readVarInt(b);
            return out;
        }
        if (bits <= maxIndirect) {
            pal = new int[Types.readVarInt(b)];
            for (int i = 0; i < pal.length; i++) pal[i] = Types.readVarInt(b);
        }
        long[] data = new long[Types.readVarInt(b)];
        for (int i = 0; i < data.length; i++) data[i] = b.readLong();
        BitStorage bs = BitStorage.wrap(bits, size, data);
        for (int i = 0; i < size; i++) out[i] = pal == null ? bs.get(i) : pal[bs.get(i)];
        return out;
    }

    // ------------------------------------------------------------------ 정답(칸마다 규칙대로)

    private boolean solid(int st, boolean lava) {
        String n = reg.nameOf(st);
        return BlockInfo.get().redstoneConductor(st) && !Set.of("minecraft:spawner", "minecraft:barrier", "minecraft:shulker_box", "minecraft:slime_block",
                "minecraft:mangrove_roots").contains(n) || lava && st == id("lava");
    }

    /** 진짜 블록. 안 올라온 청크·세계 밖은 -1. 주인 스레드에서만. */
    private int real(int x, int y, int z) {
        ChunkColumn c = w.loadedChunk(x >> 4, z >> 4);
        return c == null || y < MIN_Y || y >= MIN_Y + SECTIONS * 16 ? -1 : c.getBlock(x & 15, y, z & 15);
    }

    private boolean enclosed(int x, int y, int z, boolean lava, boolean missingSolid) {
        int[][] d = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (int[] o : d) {
            int st = real(x + o[0], y + o[1], z + o[2]);
            if (st < 0 ? o[1] != 0 || !missingSolid : !solid(st, lava)) return false;
        }
        return true;
    }

    private Set<String> hiddenNames(AntiXraySettings s) {
        Set<String> out = new HashSet<>(s.hiddenBlocks());
        if (s.engineMode() != 1) {
            out.removeAll(Set.of("chest", "ender_chest"));
            out.addAll(s.replacementBlocks());
        }
        return out;
    }

    /** 본문이 규칙과 같은가. 돌려주는 값: 가려진 칸 수. */
    private int check(ChunkPos cp, byte[] body, AntiXraySettings s, boolean missingSolid) throws Exception {
        Decoded d = decode(body);
        Set<String> names = hiddenNames(s);
        Set<Integer> fakes = new HashSet<>();
        for (String n : s.hiddenBlocks()) if (!n.contains("chest")) fakes.add(id(n));
        return at(cp, r -> {
            int n = 0;
            for (int y = MIN_Y; y < MIN_Y + SECTIONS * 16; y++) {
                int layer = -1;
                for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    int wx = cp.x() * 16 + x, wz = cp.z() * 16 + z, real = real(wx, y, wz), got = d.at(x, y, z);
                    boolean allAir = w.loadedChunk(cp.x(), cp.z()).sectionForRead((y - MIN_Y) >> 4).uniformBlock() == id("air");
                    boolean hide = y < (s.maxBlockHeight() >> 4 << 4) && !allAir && names.contains(reg.nameOf(real).substring(10))
                            && enclosed(wx, y, wz, s.lavaObscures(), missingSolid);
                    String where = wx + "," + y + "," + wz + " " + reg.nameOf(real) + " → " + reg.nameOf(got);
                    if (!hide) {
                        assertEquals(real, got, where);
                        continue;
                    }
                    n++;
                    if (s.engineMode() == 1) assertEquals(id(y < 0 ? "deepslate" : "stone"), got, where);
                    else assertTrue(fakes.contains(got), where);
                    if (s.engineMode() == 3) {
                        if (layer < 0) layer = got;
                        assertEquals(layer, got, "한 층은 한 가지: " + where);
                    }
                }
            }
            return n;
        });
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    void hidesExactlyTheEnclosedBlocks(int mode) throws Exception {
        world();
        AntiXraySettings s = on.withEngineMode(mode);
        w.antiXray(s);
        load(1);
        int n = check(C00, body(C00, false), s, false);
        assertTrue(n > (mode == 1 ? 100 : 5000), "가려진 칸 " + n);
    }

    @Test
    void lavaObscuresAndOtherHeight() throws Exception {
        world();
        AntiXraySettings s = new AntiXraySettings(true, 1, 37, 2, true, false, on.hiddenBlocks(), on.replacementBlocks());
        w.antiXray(s);
        load(1);
        assertTrue(check(C00, body(C00, false), s, false) > 100);
        AntiXraySettings all = new AntiXraySettings(true, 2, 400, 2, false, false, on.hiddenBlocks(), on.replacementBlocks());
        w.antiXray(all);
        assertTrue(check(C00, body(C00, false), all, false) > 5000);
    }

    @Test
    void sameFakesEveryTime_andHiddenBlockEntitiesAreLeftOut() throws Exception {
        world();
        w.antiXray(on.withEngineMode(2));
        load(1);
        byte[] a = body(C00, false);
        at(C00, r -> { r.level().setBlock(new Pos(3, 100, 3), id("dirt"), BlockLevel.UPDATE_ALL); return null; });   // 본문을 다시 만들게
        byte[] b = body(C00, false);
        assertNotSame(a, b);
        Decoded da = decode(a), db = decode(b);
        for (int s = 0; s < 8; s++) assertArrayEquals(da.sections[s], db.sections[s], "다시 받아도 같은 가짜");

        w.antiXray(on);
        int[] chest = at(C00, r -> {
            for (int y = MIN_Y + 1; y < 60; y++) for (int x = 1; x < 15; x++) for (int z = 1; z < 15; z++) {
                if (real(x, y, z) == id("stone") && enclosed(x, y, z, false, false)) return new int[] {x, y, z};
            }
            return null;
        });
        int before = decode(body(C00, false)).blockEntities, plainBefore = decode(body(C00, true)).blockEntities;
        at(C00, r -> { r.level().setBlock(new Pos(chest[0], chest[1], chest[2]), id("chest"), BlockLevel.UPDATE_ALL); return null; });
        Decoded d = decode(body(C00, false));
        assertEquals(id("stone"), d.at(chest[0], chest[1], chest[2]));
        assertEquals(before, d.blockEntities, "가린 상자는 목록에도 없다");
        assertEquals(plainBefore + 1, decode(body(C00, true)).blockEntities);
    }

    @Test
    void offIsByteIdentical_andWorldIsUntouched() throws Exception {
        world();
        load(1);
        byte[] off = body(C00, false);
        byte[] saved = at(C00, r -> digest(w.loadedChunk(0, 0)));
        assertNull(at(C00, r -> w.loadedChunk(0, 0).antiXray()), "꺼져 있으면 청크마다 드는 것이 없다");
        w.antiXray(on);
        byte[] hidden = body(C00, false);
        assertFalse(Arrays.equals(off, hidden));
        assertArrayEquals(off, body(C00, true), "우회 권한 몫은 가리지 않은 본문 그대로");
        assertArrayEquals(saved, at(C00, r -> digest(w.loadedChunk(0, 0))), "저장할 내용은 그대로");
        w.antiXray(AntiXraySettings.DEFAULT);
        assertArrayEquals(off, body(C00, false), "끄면 켜기 전과 같은 본문");
    }

    private byte[] digest(ChunkColumn c) {
        ByteBuf b = Unpooled.buffer();
        for (var s : ChunkSnapshot.forSave(0, 0, c).sections()) for (int st : s.blocks()) b.writeInt(st);
        byte[] out = new byte[b.readableBytes()];
        b.readBytes(out);
        return out;
    }

    /** 이웃 청크의 맞닿은 칸만 바뀌어도 이 청크의 캐시된 본문을 그대로 쓰지 않는다. 안쪽 칸이면 그대로 쓴다. */
    @Test
    void neighbourBorderChangeInvalidatesCachedBody() throws Exception {
        world();
        w.antiXray(on);
        load(1);
        byte[] a = body(C00, false);
        assertSame(a, body(C00, false), "그대로면 캐시");
        ChunkPos east = new ChunkPos(1, 0);
        at(east, r -> { r.level().setBlock(new Pos(24, 70, 8), id("air"), BlockLevel.UPDATE_ALL); return null; });
        assertSame(a, body(C00, false), "이웃 안쪽 칸은 상관없다");
        int[] p = at(C00, r -> {
            for (int y = MIN_Y + 1; y < 60; y++) for (int z = 0; z < 16; z++) {
                if (reg.nameOf(real(15, y, z)).endsWith("_ore") && enclosed(15, y, z, false, false)
                        && w.loadedChunk(0, 0).sectionForRead((y - MIN_Y) >> 4).uniformBlock() < 0) return new int[] {y, z, real(15, y, z)};
            }
            return null;
        });
        assertNotEquals(p[2], decode(a).at(15, p[0], p[1]));
        at(east, r -> { r.level().setBlock(new Pos(16, p[0], p[1]), id("glass"), BlockLevel.UPDATE_ALL); return null; });
        byte[] b = body(C00, false);
        assertEquals(p[2], decode(b).at(15, p[0], p[1]), "이웃 청크 쪽으로 드러난 광석");
        check(C00, b, on, false);
    }

    /** 아직 이웃이 없는 청크는 그쪽이 막힌 것으로 보고, 이웃이 올라오면 새 본문은 진짜 이웃을 본다. */
    @Test
    void missingNeighbourCountsAsSolid() throws Exception {
        world();
        w.antiXray(on);
        load(0);
        check(C00, body(C00, false), on, true);
        load(1);
        check(C00, body(C00, false), on, false);
    }

    // ------------------------------------------------------------------ 플레이어가 보는 것

    /** 플레이어 화면: 받은 청크에 블록 변경을 차례로 얹은 것. */
    private final Map<ChunkPos, Decoded> view = new HashMap<>();

    private void drain(EmbeddedChannel ch) throws Exception { at(C00, r -> { receive(ch); return null; }); }

    /** 받은 것을 화면에 얹는다. 주인 스레드에서만. */
    private void receive(EmbeddedChannel ch) {
        PacketTape tape = new PacketTape();
        tape.drain(ch, PacketTape.Wire.PLAIN);
        for (var p : tape.packets()) {
            ByteBuf b = Unpooled.wrappedBuffer(p.body());
            if (p.id() == LevelChunkWithLight.ID) {
                Decoded d = decode(p.body());
                view.put(new ChunkPos(d.cx, d.cz), d);
            } else if (p.id() == BlockUpdate.ID) {
                int[] at = Types.readBlockPos(b);
                put(at[0], at[1], at[2], Types.readVarInt(b));
            } else if (p.id() == SectionBlocksUpdate.ID) {
                long key = b.readLong();
                int sx = (int) (key >> 42), sz = (int) (key << 22 >> 42), sy = (int) (key << 44 >> 44);
                for (int n = Types.readVarInt(b); n > 0; n--) {
                    long v = Types.readVarLong(b);
                    int l = (int) (v & 4095);
                    put(sx << 4 | l >> 8 & 15, sy << 4 | l & 15, sz << 4 | l >> 4 & 15, (int) (v >>> 12));
                }
            } else if (p.id() == org.domi.furnace.server.net.protocol.play.UnloadChunk.ID) {
                int cz = b.readInt(), cx = b.readInt();   // 1.21.1 은 ChunkPos 를 long 하나로(위 32비트 z)
                view.remove(new ChunkPos(cx, cz));
            }
        }
    }

    private void put(int x, int y, int z, int state) {
        Decoded d = view.get(new ChunkPos(x >> 4, z >> 4));
        if (d != null) d.sections[(y - MIN_Y) >> 4][((y - MIN_Y) & 15) << 8 | (z & 15) << 4 | x & 15] = state;
    }

    /** 뚫린 칸에 맞닿은 칸은 화면에 진짜로 보여야 한다(받은 이웃 청크 사이만). 돌려주는 값: 아직 가려진 칸 수. */
    private int checkView(EmbeddedChannel ch) throws Exception {
        return at(C00, r -> {
            receive(ch);   // 비우고 견주는 사이에 틱이 돌면(용암이 흐름) 아직 안 읽은 변경이 가짜로 보인다
            int fake = 0;
            for (Decoded d : view.values()) {
                for (int y = MIN_Y; y < 70; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    int wx = d.cx * 16 + x, wz = d.cz * 16 + z, real = real(wx, y, wz), got = d.at(x, y, z);
                    if (real == got) continue;
                    fake++;
                    assertTrue(enclosed(wx, y, wz, false, true), "드러났는데 가짜로 보인다: " + wx + "," + y + "," + wz + " " + reg.nameOf(real) + " → " + reg.nameOf(got));
                }
            }
            return fake;
        });
    }

    private EmbeddedChannel join(double x) throws Exception {
        EmbeddedChannel ch = new ConcurrentEmbeddedChannel();
        Player a = new Player(1, UUID.randomUUID(), "A", ch);
        a.publishPosition(x, 100, 8.5, 0, 0, true);
        a.drainPending();
        w.playerOnline(a);
        w.submitAtChunk(C00, r -> { r.adopt(a); return null; }).get(20, TimeUnit.SECONDS);
        player = a;
        return ch;
    }

    private Player player;

    private void settle(EmbeddedChannel ch) throws Exception {
        for (int quiet = 0, n = view.size(); quiet < 8; ) {
            Thread.sleep(60);
            drain(ch);
            quiet = view.size() == n ? quiet + 1 : 0;
            n = view.size();
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void playerAlwaysSeesExposedBlocks_whileDiggingAndWalking(int mode) throws Exception {
        world();
        w.antiXray(on.withEngineMode(mode));
        EmbeddedChannel ch = join(8.5);
        w.startTicking();
        settle(ch);
        assertTrue(view.size() > 20, "받은 청크 " + view.size());
        assertTrue(checkView(ch) > 1000);
        Random rnd = new Random(7);
        for (int step = 0; step < 6; step++) {
            double px = 8.5 + step * 16;   // 걸어가며 새 청크를 받는다(시야 끝 청크의 이웃이 나중에 올라온다)
            Player a = player;
            w.submitAtChunk(C00, r -> { a.publishPosition(px, 100, 8.5, 0, 0, true); a.pushMove(px, 100, 8.5, true); return null; });
            for (int k = 0; k < 4; k++) {
                int bx = (int) px - 20 + rnd.nextInt(40), by = MIN_Y + 1 + rnd.nextInt(120), bz = rnd.nextInt(40) - 16;
                ChunkPos cp = new ChunkPos(bx >> 4, bz >> 4);
                boolean tunnel = rnd.nextBoolean();
                w.submitAtChunk(cp, r -> {
                    for (int i = 0; i < (tunnel ? 24 : 1); i++) {   // 청크 경계를 넘는 굴
                        Pos p = new Pos(bx + i, by, bz);
                        if (r.level().hasChunk(p.x() >> 4, p.z() >> 4)) r.level().setBlock(p, id("air"), BlockLevel.UPDATE_CLIENTS);
                    }
                    return null;
                });
            }
            settle(ch);
            checkView(ch);
        }
        // 끄면 남은 가짜가 모두 진짜로 바뀐다
        w.antiXray(AntiXraySettings.DEFAULT).get(30, TimeUnit.SECONDS);
        settle(ch);
        assertEquals(0, checkView(ch));
    }

    @Test
    void leftClickSendsTheSurroundings() throws Exception {
        world();
        w.antiXray(on);
        EmbeddedChannel ch = join(8.5);
        w.startTicking();
        settle(ch);
        int[] p = at(C00, r -> {
            for (int y = MIN_Y + 2; y < 60; y++) for (int x = 2; x < 14; x++) for (int z = 2; z < 14; z++) {
                if (view.get(C00).at(x, y, z) != real(x, y, z)) return new int[] {x, y, z};
            }
            return null;
        });
        at(C00, r -> { r.level().antiXrayLeftClick(new Pos(p[0] - 1, p[1] - 1, p[2])); return null; });
        settle(ch);
        assertEquals((int) at(C00, r -> real(p[0], p[1], p[2])), view.get(C00).at(p[0], p[1], p[2]), "거리 2 안은 진짜로");
    }

    @Test
    void bypassPermissionGetsTheRealChunk() throws Exception {
        world();
        w.antiXray(on.withUsePermission(true));
        bypass = true;
        EmbeddedChannel ch = join(8.5);
        w.startTicking();
        settle(ch);
        assertTrue(view.size() > 20);
        assertEquals(0, checkView(ch));
        bypass = false;
        assertTrue(decode(body(C00, false)).at(1, 1, 1) >= 0);
        check(C00, body(C00, false), on, false);
    }

    /** furnace.yml: 월드별 값이 이기고, 도는 중에 바꾸면 바로 적용된다. */
    @Test
    void settingsComeFromTheGameFile(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        assertEquals(AntiXraySettings.DEFAULT, AntiXraySettings.of(org.domi.furnace.server.config.game.GameValues.DEFAULT));
        java.nio.file.Path file = dir.resolve("furnace.yml");
        java.nio.file.Files.writeString(file, """
                anti-xray:
                  engine-mode: 2
                  hidden-blocks: [gold_ore]
                worlds:
                  mine:
                    anti-xray:
                      enabled: true
                      max-block-height: 32
                """);
        var game = org.domi.furnace.server.config.game.GameSettings.load(file, new java.util.Properties(), m -> {}, m -> {});
        assertNull(settings(game, "other"));
        AntiXraySettings mine = settings(game, "mine");
        assertEquals(new AntiXraySettings(true, 2, 32, 2, false, false, List.of("gold_ore"), List.of("stone", "oak_planks", "deepslate")), mine);

        world();
        w.gameHolder(game.holder("mine"));
        assertEquals(mine, w.antiXraySettings());
        game.onChange(c -> { if (c.world().equals("mine")) w.gameChanged(); });
        game.set("anti-xray.engine-mode", "mine", null, "3");
        assertEquals(3, w.antiXraySettings().engineMode());
        game.set("anti-xray.enabled", "mine", null, "false");
        assertNull(w.antiXraySettings());
    }

    private static AntiXraySettings settings(org.domi.furnace.server.config.game.GameSettings game, String world) {
        AntiXraySettings s = AntiXraySettings.of(game.holder(world).get());
        return s.enabled() ? s : null;
    }

    @Test
    void unknownNamesAreSkipped_andNetherUsesNetherrack() {
        Set<String> unknown = new HashSet<>();
        AntiXray x = AntiXray.create(new AntiXraySettings(true, 1, 64, 2, false, false, List.of("no_such_block", "minecraft:gold_ore", "air"), List.of()),
                reg, DimensionType.byLevelKey("minecraft:the_nether"), unknown);
        assertEquals(Set.of("no_such_block"), unknown);
        assertTrue(x.hides(id("gold_ore")));
        assertFalse(x.hides(id("air")));
        int[] blocks = new int[4096];
        Arrays.fill(blocks, id("netherrack"));
        blocks[5 << 8 | 5 << 4 | 5] = id("gold_ore");
        ChunkSnapshot.Section[] secs = new ChunkSnapshot.Section[16];
        Arrays.fill(secs, new ChunkSnapshot.Section((short) 4096, blocks, new int[64]));
        long[][] faces = new long[4][];
        Arrays.fill(faces, AntiXray.FACE_SOLID);
        ChunkSnapshot out = x.apply(new ChunkSnapshot(0, 0, null, null, null, secs, List.of(), null, null), 0, faces);
        assertEquals(id("netherrack"), out.sections()[0].blocks()[5 << 8 | 5 << 4 | 5]);
        assertEquals(id("gold_ore"), blocks[5 << 8 | 5 << 4 | 5]);
        assertSame(secs[4], out.sections()[4], "최대 높이 위는 그대로");
        assertNull(AntiXray.create(AntiXraySettings.DEFAULT, reg, DimensionType.byLevelKey("minecraft:overworld"), unknown));
    }
}
