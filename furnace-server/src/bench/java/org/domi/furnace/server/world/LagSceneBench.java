// 렉이 심할 만한 상황을 한 region 에 크게 만들어 놓고 틱 시간을 잰다(도미니코 2026-12-22: "저런 것처럼 렉 많이 걸리는 상황 더 있나").
//   ./gradlew -PskipOracle=true :furnace-server:bench --tests '*LagSceneBench*' -Dfurnace.bench.scenes=mob:zombie:2000:16,item:mixed:20000:32
// 장면 문법: 이름[:변형]:수[:너비]. 목록은 build() 의 갈래. 장면 하나가 JVM 하나를 쓰게 돌리는 것이 정확하다(main 도 있다).
// 자연 스폰·무작위 틱은 끈다. 설정은 운영 기본(활성 범위·밀기 상한 켬), -Dfurnace.bench.vanilla=true 면 바닐라 값.
// 끝에 블록·엔티티·난수 해시를 찍는다 — 같은 씨앗(-Dfurnace.test.seeded=true)·같은 틱 수면 고치기 전·뒤가 같아야 한다(한계 시간에 걸리면 비교 불가).
package org.domi.furnace.server.world;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.domi.furnace.api.sched.RegionPos;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.bench.BenchReport;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.ContainerBlockEntity;
import org.domi.furnace.server.config.EntityActivationSettings;
import org.domi.furnace.server.config.EntityHandleSettings;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Creeper;
import org.domi.furnace.server.entity.Entities;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.ExperienceOrb;
import org.domi.furnace.server.entity.ItemEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.identity.IdentityHash;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.scene.SceneKit;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.Test;

class LagSceneBench {
    /**
     * 바닐라가 JDK 전역 난수를 쓰는 곳(InsideBrownianWalk 의 Collections.shuffle, knockback 의 Math.random)도 같은 씨앗으로 맞춘다.
     * 안 맞추면 주민 장면은 같은 코드라도 돌릴 때마다 해시가 다르다. --add-opens java.base/java.util=ALL-UNNAMED --add-opens java.base/java.lang=ALL-UNNAMED 가 필요하다.
     */
    private static void seedJdkRandoms() {
        try {
            var shuffle = java.util.Collections.class.getDeclaredField("r");
            shuffle.setAccessible(true);
            shuffle.set(null, new java.util.Random(11));
            var math = Class.forName("java.lang.Math$RandomNumberGeneratorHolder").getDeclaredField("randomNumberGenerator");
            math.setAccessible(true);
            ((java.util.Random) math.get(null)).setSeed(12);
        } catch (ReflectiveOperationException | RuntimeException e) {
            System.out.println("LAGHASH 주의: JDK 전역 난수를 못 맞췄다(--add-opens 없음) — 주민 장면은 견줄 수 없다: " + e);
        }
    }

    private static final int Y = -60;   // 평지 땅 위 첫 칸

    @Test
    void scenes() throws Exception {
        for (String s : System.getProperty("furnace.bench.scenes", "mob:zombie:500:16").split(",")) run(s.trim());
    }

    public static void main(String[] a) throws Exception {
        try {
            for (String s : a) run(s);
        } catch (Throwable t) {   // region 스레드가 남아 JVM 이 끝나지 않는다
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);
    }

    /** 틱 안에서 부르는 장면 동작. */
    private interface Action { void tick(RegionLevel level, int t); }

    static void run(String scene) throws Exception {
        String[] f = scene.split(":");
        int ticks = Integer.getInteger("furnace.bench.ticks", 200), skip = Integer.getInteger("furnace.bench.skip", 0);
        int view = Integer.getInteger("furnace.bench.view", 10);
        long capNs = Integer.getInteger("furnace.bench.capSec", 60) * 1_000_000_000L;
        if (Boolean.getBoolean("furnace.bench.hash")) seedJdkRandoms();
        if (Boolean.getBoolean("furnace.bench.vanilla")) {
            EntityActivationSettings.install(EntityActivationSettings.OFF);
            EntityHandleSettings.install(EntityHandleSettings.VANILLA);
        }
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/1.21.10.txt")));
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        BlockRegistry reg = BlockRegistry.load("blocks/1.21.10.txt");
        var ioPool = Executors.newSingleThreadExecutor();
        var genPool = Executors.newFixedThreadPool(3);
        World w = new World(new SuperflatWorldSource(reg, 0), new ChunkWorkerPool(2), sched, sched.regionThreadCount(), 16, view, view, reg.directBits(), 7, ioPool, genPool);
        w.setRegistries(reg, ItemRegistry.load("items/1.21.10.txt"));
        w.levelServices(new org.domi.furnace.server.block.LevelServices.Delegating(w.levelServices()) {
            @Override public PlayerRoster.Level playerIndex() { return w.playerIndex(); }   // 실서버처럼 근접 색인을 쓴다(Delegating 은 넘기지 않는다)
            @Override public boolean gameRule(String name) { return (f[0].equals("natural") || !name.equals("doMobSpawning")) && super.gameRule(name); }
            @Override public String biomeAt(int x, int y, int z) { return f[0].equals("natural") ? "minecraft:plains" : super.biomeAt(x, y, z); }
            @Override public int gameRuleInt(String name) {
                if (name.equals("commandModificationBlockLimit")) return 32768;   // 바닐라 기본값
                return name.equals("randomTickSpeed") ? Integer.getInteger("furnace.bench.randomTicks", 0) : super.gameRuleInt(name);
            }
        });
        w.clock().setDayTime(Long.getLong("furnace.bench.daytime", 14000L));
        RegionPos rp = new RegionPos(0, 0);
        List<ConcurrentEmbeddedChannel> channels = new ArrayList<>();
        List<Player> players = new ArrayList<>();
        boolean many = List.of("players", "frames", "maps", "crowd", "pickup", "natural", "city", "gather").contains(f[0]);   // <이름>:<사람 수>:<너비>:… 모두 걷는다
        boolean sky = Boolean.getBoolean("furnace.bench.sky") || List.of("natural", "spawner", "raid", "zvillage").contains(f[0]);   // 하늘 밝기를 서버처럼 갱신한다(몹이 어두울 때만 생긴다). 나머지 장면은 예전 값과 견주려고 낮 밝기 그대로
        int nPlayers = many ? Integer.parseInt(f[1]) : 1;
        java.util.Random pr = new java.util.Random(7);
        int pspan = many && f.length > 2 ? Integer.parseInt(f[2]) : 0;
        int jump = Integer.getInteger("furnace.bench.jump", 0);   // players: 틱마다 1/jump 확률로 순간 이동
        var sent = new java.util.zip.CRC32[nPlayers];   // 플레이어끼리 보기 패킷(생성·제거·움직임)만 연결마다 차례대로
        java.util.Set<Integer> seenIds = java.util.Set.of(org.domi.furnace.server.net.protocol.play.MoveEntityPosRot.ID, org.domi.furnace.server.net.protocol.play.MoveEntityRot.ID,
                org.domi.furnace.server.net.protocol.play.TeleportEntity.ID, org.domi.furnace.server.net.protocol.play.SetHeadRotation.ID,
                org.domi.furnace.server.net.protocol.play.RemoveEntities.ID, org.domi.furnace.server.net.protocol.play.SpawnEntity.ID,
                org.domi.furnace.server.net.protocol.play.MapItemData.ID);
        long[] sentCount = new long[1];
        boolean wire = Boolean.getBoolean("furnace.bench.wire");   // 나간 것 모두(개수·바이트·차례대로 해시)
        var wireCrc = new java.util.zip.CRC32();
        long[] wireSum = new long[2];
        for (int i = 0; i < nPlayers; i++) {
            sent[i] = new java.util.zip.CRC32();
            var ch = new ConcurrentEmbeddedChannel();
            channels.add(ch);
            Player p = new Player(w.entityIds().next(), new UUID(1, i), "P" + i, ch);
            p.inventory(new PlayerInventory());
            p.vitals().loadGameTypes(null, f[0].equals("chase") || f[0].equals("city") || f[0].equals("gather") ? GameMode.SURVIVAL : GameMode.CREATIVE, false);
            double x = pspan > 0 ? pr.nextInt(pspan) - pspan / 2 + 0.5 : f[0].equals("chase") ? 0.5 : 24.5, z = pspan > 0 ? pr.nextInt(pspan) - pspan / 2 + 0.5 : 0.5;
            if (f[0].equals("maps")) p.inventory().set(36, map(0));   // 모두 같은 지도를 손에
            if (f[0].equals("pickup")) for (int k = 0; k < 36; k++) p.inventory().set(PlayerInventory.windowSlot(k), item("dirt", 64));   // 꽉 찬 인벤토리
            p.applyMove(x, Y, z, 0, 0, true);
            p.publishPosition(x, Y, z, 0, 0, true);
            players.add(p);
        }
        Action[] act = new Action[1];
        long s0 = System.nanoTime();
        sched.region(rp).execute(() -> {
            Region r = w.regionAt(rp);
            for (Player p : players) r.adopt(p);
            int cr = f[0].equals("gather") ? pspan / 32 + view + 3 : 13;   // 넓은 장면은 가장자리까지 미리 올려 둔다(걷는 동안 올라오면 해시가 판마다 다르다)
            for (int x = -cr; x <= cr; x++) for (int z = -cr; z <= cr; z++) r.chunkAtBlocking(new ChunkPos(x, z));
            act[0] = build(r.level(), f, players);
        }).get();
        long setupMs = (System.nanoTime() - s0) / 1_000_000;
        long[] ns = new long[ticks], actNs = new long[ticks];
        long[][] phases = new long[ticks][];
        int[] left = new int[1];
        jdk.jfr.Recording rec = null;
        if (Boolean.getBoolean("furnace.bench.cpujfr")) {
            rec = new jdk.jfr.Recording();
            rec.enable("jdk.ExecutionSample").withPeriod(java.time.Duration.ofMillis(5)).withStackTrace();
            rec.start();
        }
        GameRules rules = new GameRules();
        StringBuilder trace = new StringBuilder();
        long start = System.nanoTime();
        int done = 0;
        boolean capped = false;
        for (int t = 0; t < ticks; t++) {
            final int tt = t;
            w.clock().tickTime(rules, pk -> { });
            if (sky) w.updateSkyBrightness(w.clock());
            if (pspan > 0) for (int i = 0; i < nPlayers; i++) {   // 모두 천천히 걷는다
                Player p = players.get(i);
                double a = (t + i) * 0.05, x = p.x() + Math.cos(a) * 0.2, z = p.z() + Math.sin(a) * 0.2;
                if (jump > 0 && pr.nextInt(jump) == 0) {   // 가끔 멀리 뛴다(시야 밖으로 나갔다 들어오기·큰 이동)
                    x = pr.nextInt(pspan) - pspan / 2 + 0.5;
                    z = pr.nextInt(pspan) - pspan / 2 + 0.5;
                }
                p.publishPosition(x, Y, z, (float) Math.toDegrees(a) % 360f, 0, true);
                p.pushMove(x, Y, z, true);
            }
            sched.region(rp).execute(() -> {
                Region r = w.regionAt(rp);
                long[] before = r.phaseSum.clone();
                long t0 = System.nanoTime();
                if (act[0] != null) act[0].tick(r.level(), tt);
                if (Boolean.getBoolean("furnace.bench.freeze")) {   // 틱마다 모든 청크를 압축해 두고 돈다 — 해시가 안 켠 판과 같아야 한다
                    for (int x = -13; x <= 13; x++) for (int z = -13; z <= 13; z++) {
                        ChunkColumn c = r.level().chunkCached(x, z);
                        if (c == null) continue;
                        c.freezeSections();
                        if (c.light() != null) c.light().freeze();
                    }
                }
                long t1 = System.nanoTime();
                r.tick();
                long t2 = System.nanoTime();
                actNs[tt] = t1 - t0;
                ns[tt] = t2 - t0;
                phases[tt] = new long[before.length];
                for (int i = 0; i < before.length; i++) phases[tt][i] = r.phaseSum[i] - before[i];
                left[0] = r.level().entities().size();
                if (Boolean.getBoolean("furnace.bench.hashEach")) System.out.println("TICKHASH " + tt + " " + SceneKit.entities(r.level()));   // 어느 틱에서 갈라지는지 찾을 때
            }).get();
            Thread dr = new Thread(null, () -> {
                for (int i = 0; i < channels.size(); i++) {
                    var ch = channels.get(i);
                    ch.runPendingTasks();
                    Object o;
                    while ((o = ch.readOutbound()) != null) {
                        if (wire && o instanceof io.netty.buffer.ByteBuf w1 && w1.isReadable()) {
                            wireCrc.update(w1.nioBuffer());
                            wireSum[0]++;
                            wireSum[1] += w1.readableBytes();
                        }
                        if (pspan > 0 && o instanceof io.netty.buffer.ByteBuf b && b.isReadable() && seenIds.contains(org.domi.furnace.server.net.io.Types.readVarInt(b.duplicate()))) {
                            sent[i].update(b.nioBuffer());
                            sentCount[0]++;
                        }
                        io.netty.util.ReferenceCountUtil.release(o);
                    }
                }
            }, "bench-drain", 1L << 30);
            dr.start();
            dr.join();
            if (pspan > 0 && Boolean.getBoolean("furnace.bench.hashEach")) System.out.println("TICKSENT " + tt + " " + sentCount[0]);
            done = t + 1;
            if (t % Math.max(1, ticks / 20) == 0) trace.append(String.format(" t%d:%.0f/e%d", t, ns[t] / 1e6, left[0]));
            if (System.nanoTime() - start > capNs) { capped = done < ticks; break; }
        }
        if (rec != null) {
            rec.stop();
            java.nio.file.Path file = java.nio.file.Files.createTempFile("lagscene", ".jfr");
            rec.dump(file);
            rec.close();
            RegionTickBench.cpuProfile(file, Integer.getInteger("furnace.bench.top", 40));
            java.nio.file.Files.deleteIfExists(file);
        }
        String[] hash = {"-"};
        if (Boolean.getBoolean("furnace.bench.hash")) sched.region(rp).execute(() -> {
            var level = w.regionAt(rp).level();
            IdentityHash h = new IdentityHash();
            SceneKit.blocks(level, h, -80, -64, -80, 79, 40, 79);
            var light = new java.util.zip.CRC32();
            for (int cx = -5; cx < 5; cx++) for (int cz = -5; cz < 5; cz++) {
                var l = level.chunkCached(cx, cz).light();
                for (int i = 0; i < org.domi.furnace.server.light.ChunkLight.SECTIONS; i++) {
                    light.update(l.sky(i));
                    light.update(l.block(i));
                }
            }
            hash[0] = "light=" + Long.toHexString(light.getValue()) + " blocks=" + h + " entities=" + SceneKit.entities(level) + " random=" + level.random().nextLong();
            if (pspan > 0) {
                long all = 0;
                for (var c : sent) all = all * 31 + c.getValue();
                hash[0] += " sent=" + sentCount[0] + "/" + Long.toHexString(all);
            }
        }).get();
        if (wire) hash[0] += " wire=" + wireSum[0] + "/" + wireSum[1] + "B/" + Long.toHexString(wireCrc.getValue());
        int from = Math.min(skip, done - 1), n = done - from;
        long sum = 0, over = 0, act2 = 0;
        long[] ph = new long[phases[0].length];
        int worst = from;
        for (int i = from; i < done; i++) {
            sum += ns[i];
            act2 += actNs[i];
            if (ns[i] > 50_000_000L) over++;
            if (ns[i] > ns[worst]) worst = i;
            for (int k = 0; k < ph.length; k++) ph[k] += phases[i][k];
        }
        long[] so = Arrays.copyOfRange(ns, from, done);
        Arrays.sort(so);
        StringBuilder phs = new StringBuilder();
        String[] names = {"world", "light", "player", "vis", "misc"};
        for (int k = 0; k < ph.length; k++) phs.append(String.format(" %s=%.1f", k < names.length ? names[k] : "p" + k, ph[k] / 1e6 / n));
        System.out.printf("LAG %-32s ticks=%d%s total=%.0fms avg=%.1f p50=%.1f p95=%.1f max=%.1f(t%d) over50=%d act=%.1f |%s | ents=%d setup=%dms%n", scene, done, capped ? "(CAP)" : "",
                sum / 1e6, sum / 1e6 / n, so[n / 2] / 1e6, so[n * 95 / 100] / 1e6, so[n - 1] / 1e6, worst, over, act2 / 1e6 / n, phs, left[0], setupMs);
        System.out.println("LAGTRACE " + scene + trace);
        System.out.println("LAGHASH " + scene + " " + hash[0]);
        BenchReport.of("LagSceneBench").variant(scene.replace(':', '-')).scene(scene).put("ticks", done).put("total_ms", sum / 1e6).put("over50", over)
                .put("hash", hash[0]).timesNs("tick_", so, 0, n).write();
        ioPool.shutdown();
        genPool.shutdown();
        sched.close();
    }

    private static int st(String s) { return B.defaultState(s); }

    private static int with(String block, String... kv) {
        int s = st(block);
        for (int i = 0; i < kv.length; i += 2) s = B.prop(kv[i]).with(s, kv[i + 1]);
        return s;
    }

    private static ItemStack item(String name, int count) { return new ItemStack(ItemContext.id("minecraft:item", "minecraft:" + name), count); }

    private static final java.util.Map<Integer, ItemStack> MAPS = new java.util.HashMap<>();

    /** i 번째 시험 지도(가운데 0,0). */
    private static ItemStack map(int i) { return MAPS.computeIfAbsent(i, k -> org.domi.furnace.server.map.MapItems.create("minecraft:overworld", 0, 0, (byte) 0, true, false)); }

    private static void box(RegionLevel l, int x0, int y0, int z0, int x1, int y1, int z1, int state, int flags) {
        for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) l.setBlock(new Pos(x, y, z), state, flags);
    }

    /** 가운데 span×span 을 높이 h 유리벽으로 두른다. */
    private static void pen(RegionLevel l, int span, int h) {
        int a = -span / 2 - 1, b = a + span + 1, glass = st("glass");
        for (int y = Y; y < Y + h; y++) for (int i = a; i <= b; i++) {
            l.setBlock(new Pos(i, y, a), glass, 2);
            l.setBlock(new Pos(i, y, b), glass, 2);
            l.setBlock(new Pos(a, y, i), glass, 2);
            l.setBlock(new Pos(b, y, i), glass, 2);
        }
    }

    /** 여러 블록이 섞인 덩어리(꽉 찬 블록·투명·모양이 이웃에 따라 바뀌는 것·블록 엔티티·빛). */
    private static void mixed(RegionLevel l, int x0, int y0, int z0, int side) {
        java.util.Random q = new java.util.Random(5);
        int[] pool = {st("stone"), st("stone"), st("stone"), st("dirt"), st("dirt"), st("oak_planks"), st("glass"), st("oak_stairs"), st("oak_fence"), st("cobblestone_wall"), st("air"), st("air"),
                st("glowstone"), st("oak_slab"), st("chest"), st("oak_leaves")};
        for (int y = 0; y < side; y++) for (int z = 0; z < side; z++) for (int x = 0; x < side; x++) {
            int s = pool[q.nextInt(q.nextInt(16) == 0 ? 16 : 14)];
            l.setBlock(new Pos(x0 + x, y0 + y, z0 + z), s, 2);
        }
    }

    /**
     * city:<사람 수>:<너비>[:<배수>] — 붐비는 도시 한 region. 길을 걷는 사람들, 집과 주민(자유 72·거래소 80), 가축 우리 넷(240), 어두운 상자 속 좀비 80,
     * 상자에서 상자로 옮기는 깔때기 2,000, 비교기, 관찰자 시계 40, 주기 8 로 움직이는 가루·피스톤·램프, 일하는 화로 100, 갑옷 거치대·액자·바닥 아이템.
     * 배수는 주민·가축·좀비·깔때기 수에 곱한다.
     */
    private static Action city(RegionLevel l, java.util.Random rnd, int span, int mul) {
        int stone = st("stone"), cobble = st("cobblestone"), air = st("air"), glass = st("glass"), rb = st("redstone_block");
        int head = with("red_bed", "part", "head", "facing", "north"), foot = with("red_bed", "part", "foot", "facing", "north");
        String[] jobs = {"composter", "blast_furnace", "smoker", "barrel", "lectern", "cartography_table", "fletching_table", "grindstone", "smithing_table", "stonecutter", "loom", "brewing_stand"};
        int k = 0;
        for (int hx = -48; hx < 48; hx += 16) for (int hz = -48; hz < 48; hz += 16, k++) {   // 집 36채: 문 자리가 뚫린 7×7
            box(l, hx + 4, Y, hz + 4, hx + 10, Y + 3, hz + 10, cobble, 2);
            box(l, hx + 5, Y, hz + 5, hx + 9, Y + 2, hz + 9, air, 2);
            box(l, hx + 7, Y, hz + 4, hx + 7, Y + 1, hz + 4, air, 2);
            l.setBlock(new Pos(hx + 5, Y, hz + 9), foot, 2);
            l.setBlock(new Pos(hx + 5, Y, hz + 8), head, 3);
            l.setBlock(new Pos(hx + 9, Y, hz + 9), foot, 2);
            l.setBlock(new Pos(hx + 9, Y, hz + 8), head, 3);
            l.setBlock(new Pos(hx + 9, Y, hz + 5), st(jobs[k % jobs.length]), 3);
            l.setBlock(new Pos(hx + 7, Y + 2, hz + 7), st("torch"), 2);
            for (int i = 0; i < 2 * mul; i++) put(l, "villager", hx + 6.5 + i % 3, Y, hz + 6.5, rnd);
            put(l, "armor_stand", hx + 12.5, Y, hz + 5.5, rnd);
            put(l, "armor_stand", hx + 12.5, Y, hz + 7.5, rnd);
            for (int i = 0; i < 2; i++) {
                var e = new org.domi.furnace.server.entity.ItemFrame(l, l.nextEntityId(), new Pos(hx + 5 + i * 4, Y + 1, hz + 3), org.domi.furnace.server.block.Dir.NORTH, false);
                e.setItem(item("diamond_sword", 1), false, false);
                l.addFreshEntity(e);
            }
        }
        l.setBlock(new Pos(1, Y, 1), st("bell"), 3);
        for (int i = 0; i < 80 * mul; i++) {   // 거래소: 한 칸 방
            int x = -60 + i % 40 * 3, z = -72 + i / 40 * 3;
            box(l, x - 1, Y, z - 1, x + 1, Y + 2, z + 1, glass, 2);
            box(l, x, Y, z, x, Y + 1, z, air, 2);
            l.setBlock(new Pos(x + 1, Y, z), st("lectern"), 3);
            put(l, "villager", x + 0.5, Y, z + 0.5, rnd);
        }
        String[] stock = {"cow", "sheep", "pig", "chicken"};
        for (int i = 0; i < 4; i++) {   // 가축 우리 12×12
            int x0 = 56, z0 = -40 + i * 20;
            for (int q = 0; q <= 13; q++) for (int[] c : new int[][] {{x0 + q, z0}, {x0 + q, z0 + 13}, {x0, z0 + q}, {x0 + 13, z0 + q}}) l.setBlock(new Pos(c[0], Y, c[1]), st("oak_fence"), 3);
            for (int j = 0; j < 60 * mul; j++) put(l, stock[i], x0 + 1.5 + rnd.nextDouble() * 11, Y, z0 + 1.5 + rnd.nextDouble() * 11, rnd);
        }
        box(l, -76, Y, -10, -60, Y + 4, 6, stone, 2);   // 몹 농장: 빛이 없는 방
        box(l, -75, Y, -9, -61, Y + 3, 5, air, 2);
        for (int i = 0; i < 80 * mul; i++) put(l, "zombie", -74.5 + rnd.nextDouble() * 13, Y, -8.5 + rnd.nextDouble() * 13, rnd);
        int east = with("hopper", "facing", "east");
        for (int i = 0; i < 2000 * mul; i++) {   // 창고: 10칸 깔때기 줄, 머리에 상자, 끝에 통
            int x = -55 + i % 100 + i % 100 / 10, z = 56 + i / 100 % 10 * 2, y = Y + 1 + i / 1000 * 4;
            l.setBlock(new Pos(x, y, z), east, 2);
            if (i % 10 == 0) fill(l, new Pos(x, y + 1, z), "chest");
            if (i % 10 == 9) l.setBlock(new Pos(x + 1, y, z), st("barrel"), 2);
            if (i % 10 == 5) l.setBlock(new Pos(x, y, z + 1), with("comparator", "facing", "north"), 3);
        }
        int up = with("observer", "facing", "east"), dn = with("observer", "facing", "west");
        for (int i = 0; i < 40; i++) {
            l.setBlock(new Pos(-76 + i % 5 * 3, Y + 1, 20 + i / 5 * 2), up, 3);
            l.setBlock(new Pos(-75 + i % 5 * 3, Y + 1, 20 + i / 5 * 2), dn, 3);
        }
        for (int i = 0; i < 100; i++) {
            Pos p = new Pos(-78 + i % 10, Y, -50 + i / 10 * 2);
            l.setBlock(p, st("furnace"), 2);
            if (l.getBlockEntity(p) instanceof ContainerBlockEntity c) {
                c.items[0] = item("raw_iron", 64);
                c.items[1] = item("coal", 64);
            }
        }
        for (int i = 0; i < 300; i++) l.addFreshEntity(new ItemEntity(l, l.nextEntityId(), -span / 2.0 + rnd.nextDouble() * span, Y + 1, -span / 2.0 + rnd.nextDouble() * span, item("diamond_sword", 1)));
        int dust = st("redstone_wire"), lamp = st("redstone_lamp"), piston = with("sticky_piston", "facing", "up");
        for (int i = 0; i < 20; i++) {   // 전원 하나가 가루 12칸으로 램프와 피스톤을 켠다
            int x = -78, z = 38 + i * 2;
            for (int q = 1; q <= 12; q++) l.setBlock(new Pos(x + q, Y, z), dust, 3);
            l.setBlock(new Pos(x + 13, Y, z), i % 2 == 0 ? lamp : piston, 3);
            if (i % 2 == 1) l.setBlock(new Pos(x + 13, Y + 1, z), stone, 3);
        }
        return (lv, t) -> {
            if (t % 8 == 0) for (int i = 0; i < 20; i++) lv.setBlock(new Pos(-78, Y, 38 + i * 2), t / 8 % 2 == 0 ? rb : stone, 3);
        };
    }

    /**
     * gather:<사람 수>:<너비>[:<몬스터 수>] — 넓은 곳(800×800)에 많은 사람이 모인 한 region. 160 칸마다 마을 하나(주민 6·소와 양 8·깔때기 고리 둘·관찰자 시계 넷)가 있고,
     * 밤이라 몬스터(좀비·스켈레톤·거미)가 고르게 퍼져 사람을 쫓는다. 사람은 생존 모드지만 틱마다 체력을 채운다(죽으면 장면이 달라진다).
     */
    private static Action gather(RegionLevel l, java.util.Random rnd, int span, int monsters, List<Player> players) {
        int half = span / 2;
        for (int tx = -half + 80; tx < half; tx += 160) for (int tz = -half + 80; tz < half; tz += 160) {
            for (int i = 0; i < 2; i++) {   // 깔때기 고리: 넷이 돌아가며 옮긴다
                int hx = tx - 20 + i * 3, hz = tz - 20;
                l.setBlock(new Pos(hx + 1, Y, hz), with("hopper", "facing", "south"), 3);
                l.setBlock(new Pos(hx + 1, Y, hz + 1), with("hopper", "facing", "west"), 3);
                l.setBlock(new Pos(hx, Y, hz + 1), with("hopper", "facing", "north"), 3);
                l.setBlock(new Pos(hx, Y, hz), with("hopper", "facing", "east"), 3);
                if (l.getBlockEntity(new Pos(hx, Y, hz)) instanceof ContainerBlockEntity c) c.items[0] = item("cobblestone", 64);
            }
            for (int i = 0; i < 4; i++) {
                int x = tx + 8, z = tz - 20 + i * 2;
                l.setBlock(new Pos(x, Y, z), st("redstone_lamp"), 3);
                l.setBlock(new Pos(x + 3, Y, z), st("redstone_lamp"), 3);
                l.setBlock(new Pos(x + 1, Y, z), with("observer", "facing", "east"), 3);
                l.setBlock(new Pos(x + 2, Y, z), with("observer", "facing", "west"), 3);
            }
            for (int i = 0; i < 14; i++) put(l, i < 6 ? "villager" : i < 10 ? "cow" : "sheep", tx - 16 + rnd.nextDouble() * 20, Y, tz - 12 + rnd.nextDouble() * 30, rnd);
        }
        String[] kinds = {"zombie", "zombie", "skeleton", "spider"};
        for (int i = 0; i < monsters; i++) put(l, kinds[i % kinds.length], -half + rnd.nextDouble() * span, Y, -half + rnd.nextDouble() * span, rnd);
        return (lv, t) -> { for (Player p : players) p.vitals().heal(20f); };
    }

    private static void put(RegionLevel l, String mob, double x, double y, double z, java.util.Random rnd) {
        Entity e = Entities.create(l, "minecraft:" + mob);
        e.moveTo(x, y, z, rnd.nextFloat() * 360, 0);
        l.addFreshEntity(e);
    }

    private static void fill(RegionLevel l, Pos p, String chest) {
        l.setBlock(p, st(chest), 2);
        if (l.getBlockEntity(p) instanceof ContainerBlockEntity c) for (int i = 0; i < c.items.length; i++) c.items[i] = item("cobblestone", 64);
    }

    private static Action build(RegionLevel l, String[] f, List<Player> players) {
        java.util.Random rnd = new java.util.Random(1);
        switch (f[0]) {
            case "natural" -> {   // natural:<사람 수>:<너비>[:<주기>] — 밤 평지에서 몹이 저절로 생긴다. 주기를 주면 그때마다 몹을 지운다(빨리 날아다녀 몹이 늘 뒤에 남는 것처럼)
                if (f.length < 4) return null;
                int every = Integer.parseInt(f[3]);
                return (lv, t) -> { if (t % every == every - 1) for (Entity e : lv.entities().tickSnapshot()) e.discard(); };
            }
            case "idle", "players", "maps" -> { return null; }
            case "frames" -> {   // frames:<사람 수>:<너비>:<액자 수>:<same|each> — 지도 액자 벽을 여럿이 본다. same 은 지도 한 장, each 는 액자마다 다른 지도
                int n = Integer.parseInt(f[3]);
                for (int i = 0; i < n; i++) {
                    Pos p = new Pos(-20 + i % 40, Y + 1 + i / 40, 5);
                    l.setBlock(p.relative(org.domi.furnace.server.block.Dir.SOUTH), st("stone"), 2);
                    var e = new org.domi.furnace.server.entity.ItemFrame(l, l.nextEntityId(), p, org.domi.furnace.server.block.Dir.NORTH, false);
                    e.setItem(map(f.length > 4 && f[4].equals("each") ? i : 0), false, false);
                    l.addFreshEntity(e);
                }
                return null;
            }
            case "crowd" -> {   // crowd:<사람 수>:<너비>:<몹>:<몹 수> — 사람도 몹도 많은 곳(추적기)
                int n = Integer.parseInt(f[4]), span = Integer.parseInt(f[2]);
                for (int i = 0; i < n; i++) {
                    Entity e = Entities.create(l, "minecraft:" + f[3]);
                    e.moveTo(-span / 2.0 + rnd.nextDouble() * span, Y, -span / 2.0 + rnd.nextDouble() * span, rnd.nextFloat() * 360, 0);
                    l.addFreshEntity(e);
                }
                return null;
            }
            case "pickup" -> {   // pickup:<사람 수>:<너비>:<아이템 수> — 인벤토리가 꽉 찬 사람들이 아이템 더미 위를 걷는다
                int n = Integer.parseInt(f[3]), span = Integer.parseInt(f[2]);
                for (int i = 0; i < n; i++)
                    l.addFreshEntity(new ItemEntity(l, l.nextEntityId(), -span / 2.0 + rnd.nextDouble() * span, Y, -span / 2.0 + rnd.nextDouble() * span, item("diamond_sword", 1)));
                return null;
            }
            case "hall" -> {   // hall:<수> — 주민 거래소: 한 칸 방마다 주민 하나와 직업 블록
                int n = Integer.parseInt(f[1]), glass = st("glass");
                for (int i = 0; i < n; i++) {
                    int x = -60 + i % 40 * 3, z = -60 + i / 40 * 3;
                    box(l, x - 1, Y, z - 1, x + 1, Y + 2, z + 1, glass, 2);
                    box(l, x, Y, z, x, Y + 1, z, st("air"), 2);
                    l.setBlock(new Pos(x + 1, Y, z), st("lectern"), 3);
                    Entity e = Entities.create(l, "minecraft:villager");
                    e.moveTo(x + 0.5, Y, z + 0.5, 0, 0);
                    l.addFreshEntity(e);
                }
                return null;
            }
            case "shoot" -> {   // shoot:<투사체>:<틱당 수>:<너비> — 틱마다 위로 쏜다(땅에 박히거나 부서진다)
                int n = Integer.parseInt(f[2]), span = Integer.parseInt(f[3]);
                return (lv, t) -> {
                    for (int i = 0; i < n; i++) {
                        Entity e = Entities.create(lv, "minecraft:" + f[1]);
                        e.moveTo(-span / 2.0 + rnd.nextDouble() * span, Y + 2, -span / 2.0 + rnd.nextDouble() * span, 0, 0);
                        e.setDeltaMovement(rnd.nextDouble() - 0.5, 0.5 + rnd.nextDouble(), rnd.nextDouble() - 0.5);
                        lv.addFreshEntity(e);
                    }
                };
            }
            case "loop" -> {   // loop:<장치>:<수>:<주기> — 전원을 주기마다 켜고 끄는 장치들. 장치: repeater·comparator·redstone_lamp·dispenser·dropper·note_block·powered_rail·redstone_torch·crafter …
                int n = Integer.parseInt(f[2]), period = Integer.parseInt(f[3]);
                int rb = st("redstone_block"), stone = st("stone");
                boolean torch = f[1].equals("redstone_torch");
                for (int i = 0; i < n; i++) {
                    int x = -60 + i % 40 * 3, z = -60 + i / 40 % 40 * 3, y = Y + 1 + i / 1600 * 3;
                    int s = st(f[1]);
                    if (f[1].equals("repeater") || f[1].equals("comparator")) s = B.prop("facing").with(s, "west");   // 입력이 서쪽
                    l.setBlock(new Pos(x + 1, y - 1, z), stone, 2);
                    l.setBlock(new Pos(x, y, z), stone, 2);
                    l.setBlock(torch ? new Pos(x, y + 1, z) : new Pos(x + 1, y, z), s, 3);
                    if (l.getBlockEntity(new Pos(x + 1, y, z)) instanceof ContainerBlockEntity c && !f[1].equals("crafter")) for (int k = 0; k < c.items.length; k++) c.items[k] = item(f.length > 4 ? f[4] : "cobblestone", 64);
                }
                return (lv, t) -> {
                    if (t % period != 0) return;
                    for (int i = 0; i < n; i++) lv.setBlock(new Pos(-60 + i % 40 * 3, Y + 1 + i / 1600 * 3, -60 + i / 40 % 40 * 3), t / period % 2 == 0 ? rb : stone, 3);
                };
            }
            case "raid", "zvillage" -> {   // raid:<주민 수>:<불길한 징조 단계> — 침대가 있는 마을에서 습격(첫 물결까지 약 300틱). zvillage:<주민 수>:<좀비 수> — 밤 마을에 좀비 떼
                int n = Integer.parseInt(f[1]), omen = Integer.parseInt(f[2]);
                for (int i = 0; i < n; i++) {
                    int x = -20 + i % 10 * 4, z = -20 + i / 10 * 4;
                    l.setBlock(new Pos(x, Y, z), with("red_bed", "part", "foot", "facing", "north"), 2);
                    l.setBlock(new Pos(x, Y, z - 1), with("red_bed", "part", "head", "facing", "north"), 3);
                    Entity e = Entities.create(l, "minecraft:villager");
                    e.moveTo(x + 1.5, Y, z + 0.5, 0, 0);
                    l.addFreshEntity(e);
                }
                if (f[0].equals("zvillage")) return (lv, t) -> {
                    if (t == 60) for (int i = 0; i < omen; i++) {   // 주민이 침대를 차지한 뒤
                        Entity e = Entities.create(lv, "minecraft:zombie");
                        e.moveTo(-40 + rnd.nextDouble() * 80, Y, 30 + rnd.nextDouble() * 20, 0, 0);
                        lv.addFreshEntity(e);
                    }
                };
                return (lv, t) -> {
                    if (t != 100) return;
                    Player p = lv.getNearestPlayer(0, Y, 0, 64, false);
                    p.vitals().addEffect(new org.domi.furnace.server.effect.MobEffectInstance(org.domi.furnace.server.effect.MobEffect.RAID_OMEN, 600, omen - 1));
                    System.out.println("RAID " + lv.raids().createOrExtendRaid(p, new Pos(0, Y, 0)).center());
                };
            }
            case "spawner" -> {   // spawner:<몹>:<수> — 플레이어 둘레 16칸에 도는 몹 생성기
                int n = Integer.parseInt(f[2]);
                for (int i = 0; i < n; i++) {
                    Pos p = new Pos(14 + i % 21, Y + 4 + i / 441, -10 + i / 21 % 21);
                    l.setBlock(p, st("spawner"), 2);
                    ((org.domi.furnace.server.block.entity.SpawnerBlockEntity) l.getBlockEntity(p)).setEntityId("minecraft:" + f[1], l);
                }
                return null;
            }
            case "seek" -> {   // seek:<몹>:<수> — 찾는 블록(거북 알·농작물·물·용암·침대·상자·열매)이 드문드문 있는 땅
                int n = Integer.parseInt(f[2]);
                int[] finds = {st("turtle_egg"), st("water"), st("lava"), st("red_bed"), st("chest"), with("sweet_berry_bush", "age", "3"), st("sand")};
                for (int i = 0; i < 60; i++) l.setBlock(new Pos(rnd.nextInt(100) - 50, Y - 1 + (i % 3 == 0 ? 1 : 0), rnd.nextInt(100) - 50), finds[i % finds.length], 2);
                for (int i = 0; i < 20; i++) {
                    Pos p = new Pos(rnd.nextInt(100) - 50, Y - 1, rnd.nextInt(100) - 50);
                    l.setBlock(p, st("farmland"), 2);
                    l.setBlock(p.above(), with("carrots", "age", "7"), 2);
                }
                for (int i = 0; i < n; i++) {
                    Entity e = Entities.create(l, "minecraft:" + f[1]);
                    e.moveTo(-32 + rnd.nextDouble() * 64, Y, -32 + rnd.nextDouble() * 64, 0, 0);
                    l.addFreshEntity(e);
                }
                return null;
            }
            case "burst" -> {   // burst:<몹>:<수>:<주기> — 주기마다 한꺼번에 소환하고 다음 주기 직전에 지운다(소환 순간의 비용)
                int n = Integer.parseInt(f[2]), every = Integer.parseInt(f[3]);
                List<Entity> all = new ArrayList<>();
                return (lv, t) -> {
                    if (t % every == every - 1) {
                        for (Entity e : all) e.discard();
                        all.clear();
                    }
                    if (t % every != 0) return;
                    long t0 = System.nanoTime();
                    for (int i = 0; i < n; i++) {
                        Entity e = Entities.create(lv, "minecraft:" + f[1]);
                        e.moveTo(-32 + rnd.nextDouble() * 64, Y, -32 + rnd.nextDouble() * 64, 0, 0);
                        lv.addFreshEntity(e);
                        all.add(e);
                    }
                    System.out.printf("BURST t%d %.1fms%n", t, (System.nanoTime() - t0) / 1e6);
                };
            }
            case "sculk" -> {   // sculk:<센서 수>:<소 수> — 센서 밭에 소가 걸어 다닌다
                int n = Integer.parseInt(f[1]), cows = Integer.parseInt(f[2]), side = (int) Math.ceil(Math.sqrt(n));
                for (int i = 0; i < n; i++) l.setBlock(new Pos(-side + i % side * 2, Y, -side + i / side * 2), st("sculk_sensor"), 3);
                for (int i = 0; i < cows; i++) {
                    Entity e = Entities.create(l, "minecraft:cow");
                    e.moveTo(-side + rnd.nextDouble() * side * 2, Y + 1, -side + rnd.nextDouble() * side * 2, rnd.nextFloat() * 360, 0);
                    l.addFreshEntity(e);
                }
                return null;
            }
            case "farm" -> {   // farm:<작물>:<한 변>:<층> — 작물 밭(무작위 틱은 -Dfurnace.bench.randomTicks=3)
                int side = Integer.parseInt(f[2]), floors = Integer.parseInt(f[3]), hh = side / 2;
                String soil = switch (f[1]) { case "wheat", "carrots", "potatoes", "beetroots", "melon_stem", "pumpkin_stem" -> "farmland"; case "cactus" -> "sand"; case "nether_wart" -> "soul_sand"; case "kelp" -> "stone"; case "chorus_flower" -> "end_stone"; default -> "grass_block"; };
                int gap = f[1].equals("cactus") ? 2 : 1;
                for (int k = 0; k < floors; k++) {
                    int y = Y + 1 + k * 5;
                    box(l, -hh, y - 1, -hh, side - hh - 1, y - 1, side - hh - 1, st(soil), 2);
                    for (int x = -hh; x < side - hh; x++) for (int z = -hh; z < side - hh; z++) {
                        if (f[1].equals("sugar_cane") && Math.floorMod(x, 3) == 0) l.setBlock(new Pos(x, y - 1, z), st("water"), 2);
                        else if (soil.equals("farmland") && Math.floorMod(x, 9) == 4 && Math.floorMod(z, 9) == 4) l.setBlock(new Pos(x, y - 1, z), st("water"), 2);
                        else if (Math.floorMod(x + z, gap) == 0) l.setBlock(new Pos(x, y, z), st(f[1]), 2);
                    }
                }
                return null;
            }
            case "kill" -> {   // kill:<몹>:<수>:<너비> — 한꺼번에 죽인다(드롭·경험치·죽음 처리)
                int n = Integer.parseInt(f[2]), span = Integer.parseInt(f[3]);
                List<Entity> all = new ArrayList<>();
                for (int i = 0; i < n; i++) {
                    Entity e = Entities.create(l, "minecraft:" + f[1]);
                    e.moveTo(-span / 2.0 + rnd.nextDouble() * span, Y, -span / 2.0 + rnd.nextDouble() * span, 0, 0);
                    l.addFreshEntity(e);
                    all.add(e);
                }
                return (lv, t) -> { if (t == 20) for (Entity e : all) e.kill(); };
            }
            case "rail" -> {   // rail:<수레 수>:<줄 수> — 전동 레일 왕복 선로에 수레를 가득
                int n = Integer.parseInt(f[1]), lines = Integer.parseInt(f[2]);
                int rail = with("powered_rail", "shape", "east_west", "powered", "true");
                for (int i = 0; i < lines; i++) for (int x = -50; x <= 50; x++) {
                    l.setBlock(new Pos(x, Y, -lines + i * 2), st("redstone_block"), 2);
                    l.setBlock(new Pos(x, Y + 1, -lines + i * 2), Math.abs(x) == 50 ? st("stone") : rail, 2);
                }
                for (int i = 0; i < n; i++) {
                    Entity e = Entities.create(l, "minecraft:minecart");
                    e.moveTo(-49 + rnd.nextInt(98) + 0.5, Y + 1.0625, -lines + rnd.nextInt(lines) * 2 + 0.5, 0, 0);
                    e.setDeltaMovement(rnd.nextBoolean() ? 0.3 : -0.3, 0, 0);
                    l.addFreshEntity(e);
                }
                return null;
            }
            case "lit" -> {   // lit:<furnace|campfire|brewing_stand|hopper_items>:<수> — 실제로 일하는 블록 엔티티
                int n = Integer.parseInt(f[2]);
                for (int i = 0; i < n; i++) {
                    Pos p = new Pos(-60 + i % 60 * 2, Y + 1 + i / 3600 * 2, -60 + i / 60 % 60 * 2);
                    boolean hop = f[1].equals("hopper_items");
                    l.setBlock(p, st(hop ? "hopper" : f[1]), 2);
                    if (hop) l.addFreshEntity(new ItemEntity(l, l.nextEntityId(), p.x() + 0.5, p.y() + 1, p.z() + 0.5, item("diamond_sword", 1)));
                    else if (l.getBlockEntity(p) instanceof ContainerBlockEntity c) {
                        if (f[1].equals("brewing_stand")) {
                            c.items[4] = item("blaze_powder", 64);
                            c.items[3] = item("nether_wart", 64);
                        } else {
                            c.items[0] = item("raw_iron", 64);
                            c.items[1] = item("coal", 64);
                        }
                    }
                }
                return null;
            }
            case "mob", "chase" -> {   // mob:<종류>:<수>:<너비> — 우리 안에 몰아넣는다. chase 는 유리 상자 속 생존 플레이어를 쫓는다(닿지 못해 길찾기를 되풀이)
                int n = Integer.parseInt(f[2]), span = Integer.parseInt(f[3]);
                pen(l, span, 4);
                if (f[0].equals("chase")) {
                    int g = st("glass");
                    box(l, -1, Y, -1, 1, Y + 2, 1, g, 2);
                    box(l, 0, Y, 0, 0, Y + 1, 0, st("air"), 2);
                    for (int i = 0; i < span * span / 12; i++) box(l, rnd.nextInt(span) - span / 2, Y, rnd.nextInt(span) - span / 2, 0, Y - 1, 0, g, 2);
                }
                for (int i = 0; i < n; i++) {
                    Entity e = Entities.create(l, "minecraft:" + f[1]);
                    e.moveTo(-span / 2.0 + 0.5 + rnd.nextDouble() * (span - 1), Y, -span / 2.0 + 0.5 + rnd.nextDouble() * (span - 1), rnd.nextFloat() * 360, 0);
                    l.addFreshEntity(e);
                }
                return null;
            }
            case "item" -> {   // item:<mixed|full|cobble>:<수>:<너비> — mixed 는 안 겹치는 도구, full 은 꽉 찬 묶음, cobble 은 1개씩(합쳐진다)
                int n = Integer.parseInt(f[2]), span = Integer.parseInt(f[3]);
                pen(l, span, 4);
                for (int i = 0; i < n; i++) {
                    ItemStack s = f[1].equals("mixed") ? item("diamond_sword", 1) : item("cobblestone", f[1].equals("full") ? 64 : 1);
                    l.addFreshEntity(new ItemEntity(l, l.nextEntityId(), -span / 2.0 + rnd.nextDouble() * span, Y + rnd.nextDouble() * 3, -span / 2.0 + rnd.nextDouble() * span, s));
                }
                return null;
            }
            case "xp" -> {   // xp:<same|mixed>:<수>:<너비>
                int n = Integer.parseInt(f[2]), span = Integer.parseInt(f[3]);
                pen(l, span, 4);
                for (int i = 0; i < n; i++)
                    l.addFreshEntity(new ExperienceOrb(l, l.nextEntityId(), -span / 2.0 + rnd.nextDouble() * span, Y + rnd.nextDouble() * 3, -span / 2.0 + rnd.nextDouble() * span,
                            f[1].equals("same") ? 3 : 1 + rnd.nextInt(2000)));
                return null;
            }
            case "wire" -> {   // wire:<한 변>:<주기> — 가루로 꽉 찬 판. 16칸마다 전원이 있고 한꺼번에 껐다 켠다
                int side = Integer.parseInt(f[1]), period = Integer.parseInt(f[2]), h = side / 2;
                box(l, -h, Y, -h, side - h - 1, Y, side - h - 1, st("stone"), 2);
                box(l, -h, Y + 1, -h, side - h - 1, Y + 1, side - h - 1, st("redstone_wire"), 3);
                int rb = st("redstone_block"), stone = st("stone");
                return (lv, t) -> {
                    if (t % period != 0) return;
                    for (int x = -h + 8; x < side - h; x += 16) for (int z = -h + 8; z < side - h; z += 16) lv.setBlock(new Pos(x, Y, z), t / period % 2 == 0 ? rb : stone, 3);
                };
            }
            case "observer" -> {   // observer:<수> — 마주 보는 관찰자 쌍(2틱마다 영원히)
                int n = Integer.parseInt(f[1]);
                int up = with("observer", "facing", "east"), dn = with("observer", "facing", "west");
                for (int i = 0; i < n; i++) {
                    int x = -40 + i % 26 * 3, z = -40 + i / 26 % 40 * 2, y = Y + 1 + i / 1040 * 2;
                    l.setBlock(new Pos(x, y, z), up, 3);
                    l.setBlock(new Pos(x + 1, y, z), dn, 3);
                }
                return null;
            }
            case "piston" -> {   // piston:<수>:<주기> — 끈끈이 피스톤이 점액 11칸을 밀고 당긴다
                int n = Integer.parseInt(f[1]), period = Integer.parseInt(f[2]);
                int p = with("sticky_piston", "facing", "east"), slime = st("slime_block"), rb = st("redstone_block"), air = st("air");
                for (int i = 0; i < n; i++) {
                    int z = -60 + i % 60 * 2, y = Y + 1 + i / 60 / 5 * 2, x = -60 + i / 60 % 5 * 24;
                    l.setBlock(new Pos(x, y, z), p, 2);
                    for (int k = 1; k <= 11; k++) l.setBlock(new Pos(x + k, y, z), slime, 2);
                }
                return (lv, t) -> {
                    if (t % period != 0) return;
                    for (int i = 0; i < n; i++) lv.setBlock(new Pos(-61 + i / 60 % 5 * 24, Y + 1 + i / 60 / 5 * 2, -60 + i % 60 * 2), t / period % 2 == 0 ? rb : air, 3);
                };
            }
            case "hopper" -> {   // hopper:<full|empty|items>:<수> — full: 상자→깔때기 줄, empty: 빈 깔때기만
                int n = Integer.parseInt(f[2]);
                int east = with("hopper", "facing", "east");
                boolean full = f[1].equals("full");
                for (int i = 0; i < n; i++) {
                    int x = -50 + i % 100, z = -50 + i / 100 % 50 * 2, y = Y + 1 + i / 5000 * 3;
                    l.setBlock(new Pos(x, y, z), east, 2);
                    if (full && i % 10 == 0) {
                        l.setBlock(new Pos(x, y + 1, z), st("chest"), 2);
                        if (l.getBlockEntity(new Pos(x, y + 1, z)) instanceof ContainerBlockEntity c) for (int k = 0; k < c.items.length; k++) c.items[k] = item("cobblestone", 64);
                    }
                }
                return null;
            }
            case "flood" -> {   // flood:<water|lava>:<한 변>:<높이> — 공중에 뜬 물 덩어리(원천)를 한꺼번에 흐르게 한다
                int side = Integer.parseInt(f[2]), h = Integer.parseInt(f[3]), hh = side / 2, y = Y + 12;
                int s = st(f[1]), barrier = st("glass");
                box(l, -hh, y, -hh, side - hh - 1, y + h - 1, side - hh - 1, s, 2);
                box(l, -hh, y - 1, -hh, side - hh - 1, y - 1, side - hh - 1, barrier, 2);
                return (lv, t) -> { if (t == 2) box(lv, -hh, y - 1, -hh, side - hh - 1, y - 1, side - hh - 1, st("air"), 3); };
            }
            case "sand" -> {   // sand:<한 변>:<높이> — 받침을 한꺼번에 없앤다
                int side = Integer.parseInt(f[1]), h = Integer.parseInt(f[2]), hh = side / 2, y = Y + 20;
                box(l, -hh, y - 1, -hh, side - hh - 1, y - 1, side - hh - 1, st("glass"), 2);
                box(l, -hh, y, -hh, side - hh - 1, y + h - 1, side - hh - 1, st("sand"), 2);
                return (lv, t) -> { if (t == 2) box(lv, -hh, y - 1, -hh, side - hh - 1, y - 1, side - hh - 1, st("air"), 3); };
            }
            case "fill" -> {   // fill:<블록>:<개수>:<주기> — 32×32×32 를 놓았다 지운다(/fill 과 같은 길), 개수만큼 같은 틱에
                int count = Integer.parseInt(f[2]), period = Integer.parseInt(f[3]);
                int s = st(f[1]), air = st("air");
                return (lv, t) -> {
                    if (t % period != 0) return;
                    for (int c = 0; c < count; c++) {
                        int x0 = -64 + c % 4 * 32, z0 = -64 + c / 4 % 4 * 32, y0 = Y + c / 16 * 32, to = t / period % 2 == 0 ? s : air;
                        List<Pos> changed = new ArrayList<>();
                        for (int z = z0; z < z0 + 32; z++) for (int y = y0; y < y0 + 32; y++) for (int x = x0; x < x0 + 32; x++) {
                            Pos p = new Pos(x, y, z);
                            if (lv.setBlock(p, to, 2)) changed.add(p);
                        }
                        for (Pos p : changed) lv.blockUpdated(p, B.block(lv.getBlockState(p)));
                    }
                };
            }
            case "fillcmd" -> {   // fillcmd:<블록>:<개수>:<주기>[:<소 수>] — /fill 본문 그대로, 32×32×32 를 놓았다 지운다. 소는 둘레를 돌아다닌다(길 다시 찾기 몫)
                int count = Integer.parseInt(f[2]), period = Integer.parseInt(f[3]), s = st(f[1]), air = st("air");
                for (int i = 0, n = f.length > 4 ? Integer.parseInt(f[4]) : 0; i < n; i++) {
                    Entity e = Entities.create(l, "minecraft:cow");
                    e.moveTo(-64 + rnd.nextDouble() * 128, Y, 66 + rnd.nextDouble() * 24, rnd.nextFloat() * 360, 0);
                    l.addFreshEntity(e);
                }
                return (lv, t) -> {
                    if (t % period != 0) return;
                    for (int c = 0; c < count; c++) {
                        int x0 = -64 + c % 4 * 32, z0 = -64 + c / 4 % 4 * 32, y0 = Y + c / 16 * 32;
                        org.domi.furnace.server.command.builtin.BlockCommandBenchAccess.fill(lv, x0, y0, z0, x0 + 31, y0 + 31, z0 + 31, t / period % 2 == 0 ? s : air);
                    }
                };
            }
            case "clone" -> {   // clone:<개수>:<주기> — 돌·유리·계단·상자·흙이 섞인 32×32×32 를 /clone 본문 그대로 옮기고, 다음 번엔 빈 곳을 옮겨 지운다
                int count = Integer.parseInt(f[1]), period = Integer.parseInt(f[2]);
                mixed(l, -64, Y, -64, 32);
                return (lv, t) -> {
                    if (t % period != 0) return;
                    boolean put = t / period % 2 == 0;
                    for (int c = 1; c <= count; c++) {
                        int x0 = -64 + c % 4 * 32, z0 = -64 + c / 4 % 4 * 32, y0 = Y + c / 16 * 32, from = put ? Y : Y + 160;
                        org.domi.furnace.server.command.builtin.BlockCommandBenchAccess.clone(lv, -64, from, -64, -33, from + 31, -33, x0, y0, z0);
                    }
                };
            }
            case "api", "nophysics" -> {   // api:<블록|mixed>:<개수>:<주기> — 플러그인이 칸마다 Block.set(setType). nophysics 는 setType(…, false) 의 깃발로
                int count = Integer.parseInt(f[2]), period = Integer.parseInt(f[3]);
                boolean api = f[0].equals("api");
                var handle = api ? new org.domi.furnace.server.plugin.WorldHandleBenchAccess(l.world()) : null;
                var data = org.domi.furnace.api.world.BlockData.parse(f[1]);
                int s = st(f[1]), air = st("air");
                return (lv, t) -> {
                    if (t % period != 0) return;
                    boolean put = t / period % 2 == 0;
                    for (int c = 0; c < count; c++) {
                        int x0 = -64 + c % 4 * 32, z0 = -64 + c / 4 % 4 * 32, y0 = Y + c / 16 * 32;
                        for (int x = x0; x < x0 + 32; x++) for (int y = y0; y < y0 + 32; y++) for (int z = z0; z < z0 + 32; z++) {
                            if (api) handle.set(x, y, z, put ? data : org.domi.furnace.api.world.BlockData.AIR);
                            else lv.setBlock(new Pos(x, y, z), put ? s : air, 2 | 16 | 1024);
                        }
                    }
                };
            }
            case "edits" -> {   // edits:<블록>:<개수>:<주기> — 빠른 블록 쓰기(World.editBlocks 기본 모드)
                int count = Integer.parseInt(f[2]), period = Integer.parseInt(f[3]), s = st(f[1]), air = st("air");
                return (lv, t) -> {
                    if (t % period != 0) return;
                    BlockEditBuffer buf = new BlockEditBuffer(lv.minBuildHeight(), lv.maxBuildHeight());
                    for (int c = 0; c < count; c++) {
                        int x0 = -64 + c % 4 * 32, z0 = -64 + c / 4 % 4 * 32, y0 = Y + c / 16 * 32;
                        for (int x = x0; x < x0 + 32; x++) for (int y = y0; y < y0 + 32; y++) for (int z = z0; z < z0 + 32; z++) buf.set(x, y, z, t / period % 2 == 0 ? s : air);
                    }
                    BlockEdits.applyNow(java.util.Map.of(lv.world().regionAt(new RegionPos(0, 0)), buf.chunks()), buf, new BlockEdits.Mode(11, false, false, false, 0));
                };
            }
            case "template" -> {   // template:<한 변>:<개수>:<주기> — 구조물 템플릿 놓기(사본 격자 → 월드에 옮기기)
                int side = Integer.parseInt(f[1]), count = Integer.parseInt(f[2]), period = Integer.parseInt(f[3]);
                mixed(l, -64, Y, -64, side);
                return (lv, t) -> {
                    if (t % period != 0) return;
                    for (int c = 1; c <= count; c++) {
                        int x0 = -64 + c % 2 * 64, z0 = -64 + c / 2 % 2 * 64;
                        LiveGrid grid = LiveGrid.covering(lv, x0 >> 4, z0 >> 4, x0 + side - 1 >> 4, z0 + side - 1 >> 4, 0);
                        boolean put = t / period % 2 == 0;
                        for (int y = 0; y < side; y++) for (int z = 0; z < side; z++) for (int x = 0; x < side; x++)
                            grid.view.trySetBlock(x0 + x, Y + y, z0 + z, put ? lv.getBlockState(new Pos(-64 + x, Y + y, -64 + z)) : 0);
                        grid.commit(2);
                    }
                };
            }
            case "roof" -> {   // roof:<한 변>:<높이>:<주기> — 하늘 높이 큰 지붕을 덮었다 걷는다(하늘빛 전체 갱신)
                int side = Integer.parseInt(f[1]), y = Y + Integer.parseInt(f[2]), period = Integer.parseInt(f[3]), hh = side / 2;
                return (lv, t) -> { if (t % period == 0) box(lv, -hh, y, -hh, side - hh - 1, y, side - hh - 1, st(t / period % 2 == 0 ? "stone" : "air"), 2); };
            }
            case "lamps" -> {   // lamps:<수>:<주기> — 흩어진 발광 블록을 한꺼번에 껐다 켠다
                int n = Integer.parseInt(f[1]), period = Integer.parseInt(f[2]);
                return (lv, t) -> {
                    if (t % period != 0) return;
                    int s = st(t / period % 2 == 0 ? "glowstone" : "stone");
                    java.util.Random q = new java.util.Random(3);
                    for (int i = 0; i < n; i++) lv.setBlock(new Pos(q.nextInt(120) - 60, Y + q.nextInt(40), q.nextInt(120) - 60), s, 2);
                };
            }
            case "villager" -> {   // villager:<수>:<너비> — 침대·직업 블록이 있는 마을
                int n = Integer.parseInt(f[1]), span = Integer.parseInt(f[2]);
                int head = with("red_bed", "part", "head");
                String[] jobs = {"composter", "blast_furnace", "smoker", "barrel", "lectern", "cartography_table", "fletching_table", "grindstone", "smithing_table", "stonecutter", "loom", "brewing_stand"};
                int k = 0;
                for (int x = -span / 2; x < span / 2; x += 4) for (int z = -span / 2; z < span / 2; z += 4, k++) {
                    l.setBlock(new Pos(x, Y, z), head, 3);
                    l.setBlock(new Pos(x + 2, Y, z + 2), st(jobs[k % jobs.length]), 3);
                }
                l.setBlock(new Pos(1, Y, 1), st("bell"), 3);
                for (int i = 0; i < n; i++) {
                    Entity e = Entities.create(l, "minecraft:villager");
                    e.moveTo(rnd.nextInt(span) - span / 2 + 0.5, Y + 1, rnd.nextInt(span) - span / 2 + 0.5, rnd.nextFloat() * 360, 0);
                    l.addFreshEntity(e);
                }
                return null;
            }
            case "city" -> { return city(l, rnd, Integer.parseInt(f[2]), f.length > 3 ? Integer.parseInt(f[3]) : 1); }
            case "gather" -> { return gather(l, rnd, Integer.parseInt(f[2]), f.length > 3 ? Integer.parseInt(f[3]) : 1000, players); }
            case "boom" -> {   // boom:<creeper|end_crystal|tnt_minecart>:<수>:<너비> — 한꺼번에 점화
                int n = Integer.parseInt(f[2]), span = Integer.parseInt(f[3]);
                box(l, -30, Y, -30, 29, Y + 3, 29, st("stone"), 2);
                for (int i = 0; i < n; i++) {
                    Entity e = Entities.create(l, "minecraft:" + f[1]);
                    e.moveTo(-span / 2.0 + rnd.nextDouble() * span, Y + 4, -span / 2.0 + rnd.nextDouble() * span, 0, 0);
                    l.addFreshEntity(e);
                    if (e instanceof Creeper c) c.ignite();
                }
                return (lv, t) -> {
                    if (t != 2 || f[1].equals("creeper")) return;
                    lv.explode(null, 0.5, Y + 5, 0.5, 4f, false, lv.destroyType("TNT"));
                };
            }
            case "fire" -> {   // fire:<한 변>:<높이> — 양털 덩어리에 불
                int side = Integer.parseInt(f[1]), h = Integer.parseInt(f[2]), hh = side / 2;
                box(l, -hh, Y, -hh, side - hh - 1, Y + h - 1, side - hh - 1, st("white_wool"), 2);
                box(l, -hh, Y + h, -hh, side - hh - 1, Y + h, side - hh - 1, st("fire"), 3);
                return null;
            }
            case "be" -> {   // be:<블록>:<수> — 틱하는 블록 엔티티를 많이
                int n = Integer.parseInt(f[2]), s = st(f[1]);
                for (int i = 0; i < n; i++) l.setBlock(new Pos(-60 + i % 120, Y + 1 + i / 14400 * 2, -60 + i / 120 % 120), s, 2);
                return null;
            }
            case "leaves" -> {   // leaves:<한 변>:<높이> — 나뭇잎 덩어리 가운데 통나무를 없앤다(거리 갱신 연쇄)
                int side = Integer.parseInt(f[1]), h = Integer.parseInt(f[2]), hh = side / 2;
                box(l, -hh, Y + 1, -hh, side - hh - 1, Y + h, side - hh - 1, with("oak_leaves", "distance", "1"), 2);
                for (int x = -hh + 3; x < side - hh; x += 7) for (int z = -hh + 3; z < side - hh; z += 7) box(l, x, Y + 1, z, x, Y + h, z, st("oak_log"), 2);
                return (lv, t) -> {
                    if (t == 2) for (int x = -hh + 3; x < side - hh; x += 7) for (int z = -hh + 3; z < side - hh; z += 7) box(lv, x, Y + 1, z, x, Y + h, z, st("air"), 3);
                };
            }
            default -> throw new IllegalArgumentException("모르는 장면 " + f[0]);
        }
    }
}
