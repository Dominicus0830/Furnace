// TNT 를 한 덩어리(기본 40×40×40 = 64,000개)로 쌓고 가운데 하나를 터뜨려 연쇄 폭발이 끝날 때까지 region 틱을 잰다(도미니코 2026-12-22: 65,000개에서 TPS 급락).
//   ./gradlew -PskipOracle=true :furnace-server:bench --tests '*TntPileBench*' -Dfurnace.bench.side=40 -Dfurnace.bench.ticks=400
// 끝에 남은 블록·엔티티·난수 해시를 찍는다 — 같은 씨앗(-Dfurnace.test.seeded=true)이면 고치기 전·뒤가 같아야 한다. 한계 시간(furnace.bench.capSec)에 걸리면 그때까지의 해시.
package org.domi.furnace.server.world;

import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.domi.furnace.api.sched.RegionPos;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.bench.BenchReport;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockInfo;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.data.PackRepository;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.data.ResourceManager;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.entity.PrimedTnt;
import org.domi.furnace.server.identity.IdentityHash;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.loot.LootData;
import org.domi.furnace.server.loot.LootParams;
import org.domi.furnace.server.loot.LootRegistries;
import org.domi.furnace.server.loot.LootWorld;
import org.domi.furnace.server.loot.NetworkComponents;
import org.domi.furnace.server.loot.RandomSequences;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.scene.SceneKit;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.domi.furnace.server.world.gen.noise.NoiseRandom;
import org.junit.jupiter.api.Test;

class TntPileBench {

    @Test
    void pile() throws Exception {
        int side = Integer.getInteger("furnace.bench.side", 40);
        int height = Integer.getInteger("furnace.bench.height", side);
        int ticks = Integer.getInteger("furnace.bench.ticks", 400);
        int view = Integer.getInteger("furnace.bench.view", 10);
        int ground = Integer.getInteger("furnace.bench.ground", 8);   // 돌바닥 두께 — 폭발이 지형도 부수고 드롭을 만든다
        long capNs = Integer.getInteger("furnace.bench.capSec", 300) * 1_000_000_000L;
        boolean watch = !"false".equals(System.getProperty("furnace.bench.player"));
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/1.20.1.txt")));
        // 바닐라 전리품 표가 든 폴더(tools/vanilla-data/server-1.21.1)를 주면 부서진 블록이 아이템을 떨군다. 이때 땅 위쪽 넷은 흙으로 깐다
        String packs = System.getProperty("furnace.bench.lootDir");
        Drops drops = packs == null ? null : new Drops(java.nio.file.Path.of(packs));
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        BlockRegistry reg = BlockRegistry.load("blocks/1.20.1.txt");
        var ioPool = Executors.newSingleThreadExecutor();
        var genPool = Executors.newFixedThreadPool(4);
        World w = new World(new SuperflatWorldSource(reg, 0), new ChunkWorkerPool(2), sched, sched.regionThreadCount(), 16, view, view, reg.directBits(), 7, ioPool, genPool);
        w.setRegistries(reg, ItemRegistry.load("items/1.20.1.txt"));
        w.levelServices(new org.domi.furnace.server.block.LevelServices.Delegating(w.levelServices()) {
            @Override public boolean gameRule(String name) { return !name.equals("doMobSpawning") && super.gameRule(name); }
            // 무작위 틱은 끈다 — 청크가 언제 올라왔는지에 따라 레벨 난수가 달라져 실행마다 결과가 갈린다
            @Override public int gameRuleInt(String name) { return name.equals("randomTickSpeed") ? 0 : super.gameRuleInt(name); }
            @Override
            public java.util.List<ItemStack> blockDrops(String table, int state, double x, double y, double z, ItemStack tool, Object entity, Float radius,
                    org.domi.furnace.server.net.io.nbt.NbtCompound be) {
                return drops == null ? java.util.List.of() : drops.of(table, state, x, y, z, radius);
            }
        });
        RegionPos rp = new RegionPos(0, 0);
        var ch = new ConcurrentEmbeddedChannel();
        Player p = new Player(w.entityIds().next(), UUID.nameUUIDFromBytes(new byte[] {1}), "A", ch);
        p.inventory(new PlayerInventory());
        p.vitals().loadGameTypes(null, GameMode.CREATIVE, false);
        double px = side / 2.0 + 60, py = -40;
        p.applyMove(px, py, 0.5, 0, 0, true);
        p.publishPosition(px, py, 0.5, 0, 0, true);
        int base = -60;
        sched.region(rp).execute(() -> {
            Region r = w.regionAt(rp);
            if (watch) r.adopt(p);
            for (int x = -14; x <= 18; x++) for (int z = -14; z <= 14; z++) r.chunkAtBlocking(new ChunkPos(x, z));
            var level = r.level();
            int stone = B.defaultState("stone"), dirt = B.defaultState("dirt"), tnt = B.defaultState("tnt");
            int h = side / 2, g = h + 24;
            for (int y = base; y < base + ground; y++) for (int x = -g; x < g; x++) for (int z = -g; z < g; z++) level.setBlock(new Pos(x, y, z), drops != null && y >= base + ground - 4 ? dirt : stone, 2);
            for (int y = 0; y < height; y++) for (int x = 0; x < side; x++) for (int z = 0; z < side; z++)
                level.setBlock(new Pos(x - h, base + ground + y, z - h), tnt, 2);
            PrimedTnt t = new PrimedTnt(level, level.nextEntityId(), 0.5, base + ground + height, 0.5, null);
            t.setFuse(10);
            level.addFreshEntity(t);
        }).get();
        long[] ns = new long[ticks];
        jdk.jfr.Recording rec = null;
        if (Boolean.getBoolean("furnace.bench.cpujfr")) {
            rec = new jdk.jfr.Recording();
            rec.enable("jdk.ExecutionSample").withPeriod(java.time.Duration.ofMillis(5)).withStackTrace();
            rec.start();
        }
        long start = System.nanoTime();
        int done = 0, quiet = 0, lastLeft = -1;
        int[] left = new int[2];
        StringBuilder trace = new StringBuilder();
        for (int t = 0; t < ticks; t++) {
            final int tt = t;
            sched.region(rp).execute(() -> {
                Region r = w.regionAt(rp);
                long t0 = System.nanoTime();
                r.tick();
                ns[tt] = System.nanoTime() - t0;
                left[0] = 0;
                left[1] = r.level().entities().size();
                for (var e : r.level().entities().all()) if (e instanceof PrimedTnt) left[0]++;
            }).get();
            Thread dr = new Thread(null, () -> {
                ch.runPendingTasks();
                Object o;
                while ((o = ch.readOutbound()) != null) io.netty.util.ReferenceCountUtil.release(o);
            }, "bench-drain", 1L << 30);
            dr.start();
            dr.join();
            done = t + 1;
            if (t % 10 == 9) trace.append(String.format(" t%d:%.0fms/tnt%d/ent%d", t + 1, ns[t] / 1e6, left[0], left[1]));
            // 다 터졌거나, 틱하지 않는 먼 청크로 날아간 몇 개만 남아 수가 그대로면 끝(도화선은 길어야 80틱)
            quiet = left[0] == lastLeft ? quiet + 1 : 0;
            lastLeft = left[0];
            if (t > 20 && quiet > (left[0] == 0 ? 5 : 81)) break;
            if (System.nanoTime() - start > capNs) { System.out.println("TNTPILE 한계 시간에 멈춤 tick=" + done); break; }
        }
        if (rec != null) {
            rec.stop();
            java.nio.file.Path f = java.nio.file.Files.createTempFile("tntpile", ".jfr");
            rec.dump(f);
            rec.close();
            RegionTickBench.cpuProfile(f, Integer.getInteger("furnace.bench.top", 40));
            java.nio.file.Files.deleteIfExists(f);
        }
        System.out.println("TNTPILE trace" + trace);
        String[] hash = new String[1];
        sched.region(rp).execute(() -> {
            var level = w.regionAt(rp).level();
            IdentityHash h = new IdentityHash();
            SceneKit.blocks(level, h, -80, -64, -80, 79, 40, 79);
            hash[0] = "blocks=" + h + " entities=" + SceneKit.entities(level) + " random=" + level.random().nextLong();
        }).get();
        long[] s = Arrays.copyOf(ns, done);
        long sum = 0, over = 0;
        for (long v : s) { sum += v; if (v > 50_000_000L) over++; }
        long[] so = s.clone();
        Arrays.sort(so);
        System.out.printf("TNTPILE side=%d height=%d ticks=%d total=%.0fms avg=%.1fms p50=%.1fms p95=%.1fms max=%.1fms over50=%d leftTnt=%d%n", side, height, done, sum / 1e6,
                sum / 1e6 / done, so[done / 2] / 1e6, so[done * 95 / 100] / 1e6, so[done - 1] / 1e6, over, left[0]);
        System.out.println("TNTPILE hash " + hash[0]);
        BenchReport.of("TntPileBench").variant("side" + side + "x" + height).scene("tnt-pile").put("side", side).put("height", height).put("ticks", done)
                .put("total_ms", sum / 1e6).put("over50", over).put("hash", hash[0]).timesNs("tick_", so, 0, done).write();
        ioPool.shutdown();
        genPool.shutdown();
        sched.close();
    }

    /** ServerCore.blockDrops 와 같은 길로 블록 전리품 표를 평가한다(난수 순열 씨앗 0). */
    private static final class Drops {
        private final LootData loot;
        private final NetworkComponents network;
        private final RandomSequences sequences = new RandomSequences(0L);
        private final LootWorld world = new LootWorld() {
            @Override public NoiseRandom random() { throw new AssertionError("블록 표는 난수 순열을 쓴다"); }
            @Override public NoiseRandom randomSequence(ResourceId id) { return sequences.get(id); }
        };

        Drops(java.nio.file.Path dir) throws Exception {
            PackRepository repo = new PackRepository(dir, null);
            repo.reload();
            repo.setSelected(java.util.List.of("vanilla"));
            TagRegistries regs = new TagRegistries(RegistrySet.load("registries/1.20.1.txt"));
            try (ResourceManager rm = repo.openResourceManager()) {
                loot = LootData.load(rm, new LootRegistries(regs, regs.loadAll(rm)));
            }
            network = new NetworkComponents(regs);
        }

        java.util.List<ItemStack> of(String name, int state, double x, double y, double z, Float radius) {
            var table = loot.table(name);
            var params = new LootParams().with(LootParams.ORIGIN, new double[] {x, y, z}).with(LootParams.EXPLOSION_RADIUS, radius);
            java.util.List<ItemStack> out = new java.util.ArrayList<>();
            for (var s : table.getRandomItems(table.context(loot, world, params, 0L))) {
                ItemStack is = network.toItemStack(s);
                if (is != null && !is.isEmpty()) out.add(is);
            }
            return out;
        }
    }
}
