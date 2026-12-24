package b;
import java.util.*; import java.util.function.*;
import org.bukkit.*; import org.bukkit.block.*; import org.bukkit.block.data.BlockData; import org.bukkit.plugin.java.JavaPlugin;
/** 콘솔 명령 없이 켜지면 장면을 차례로 돌리고 MB 줄을 찍는다. 장면마다 8번, 앞 2번은 버린다. */
public class MassBench extends JavaPlugin {
    static final int REPS = Integer.getInteger("mb.reps", 8); boolean end; static final List<String> ONLY = System.getProperty("mb.only") == null ? List.of() : List.of(System.getProperty("mb.only").split(","));
    record Scene(String name, IntConsumer act) {}
    World w; final List<Scene> scenes = new ArrayList<>(); long last; double gap; volatile long rlast; volatile double rgap; int si, rep, phase; long t0; double call, done; final List<double[]> rows = new ArrayList<>(); long tick;
    static final int S = 64, H = 16, Y = -40;
    void area(boolean phys, BlockData d) { for (int y = Y; y < Y + H; y++) for (int z = 0; z < S; z++) for (int x = 0; x < S; x++) w.getBlockAt(x, y, z).setBlockData(d, phys); }
    void cmd(String c) { Bukkit.dispatchCommand(Bukkit.getConsoleSender(), c); }
    @Override public void onEnable() {
        Bukkit.getScheduler().runTaskLater(this, this::begin, 60);
    }
    static final String[] MIX = {"stone", "oak_fence", "cobblestone_wall", "sand", "oak_stairs[facing=north]", "redstone_wire", "torch", "water", "glass_pane", "air", "redstone_block", "powered_rail", "chest", "oak_leaves", "observer", "dirt", "grass_block", "iron_bars", "lever", "redstone_lamp"};
    String mix(int x, int y, int z) { return MIX[Math.floorMod((x * 73856093 ^ y * 19349663 ^ z * 83492791) >>> 7, MIX.length)]; }
    /** 방법마다 32×6×32 섞은 블록을 놓고 60틱 뒤 블록 문자열 해시 — 고치기 전·뒤·Paper 비교. */
    void verify(int k) {
        String[] how = {"settype", "nophysics", "function", "we"};
        if (k >= how.length) { System.out.println("MB END"); return; }
        int ox = 0, oz = 0;
        for (int y = Y; y < Y + 12; y++) for (int z = -8; z < 48; z++) for (int x = -8; x < 48; x++) w.getBlockAt(x, y, z).setType(y == Y ? Material.STONE : Material.AIR, false);
        if (how[k].equals("we")) { if (!Bukkit.getPluginManager().isPluginEnabled("WorldEdit") && !Bukkit.getPluginManager().isPluginEnabled("FastAsyncWorldEdit")) { verify(k + 1); return; } We.mix(this); }
        else if (how[k].equals("function")) cmd("function mb:mix");
        else for (int y = Y + 1; y < Y + 7; y++) for (int z = 0; z < 32; z++) for (int x = 0; x < 32; x++) w.getBlockAt(x, y, z).setBlockData(Bukkit.createBlockData("minecraft:" + mix(x, y, z)), k == 0);
        if (Boolean.getBoolean("mb.trace")) for (int t = 0; t < 100; t++) { int at = t; Bukkit.getScheduler().runTaskLater(this, () -> trace(how[k], at), t + 1); }
        Bukkit.getScheduler().runTaskLater(this, () -> {
            long h = 7; int n = 0; StringBuilder dump = new StringBuilder(); Map<String, Integer> c = new TreeMap<>();
            for (int y = Y - 3; y < Y + 14; y++) for (int z = -16; z < 56; z++) for (int x = -16; x < 56; x++) { String t = w.getBlockAt(x, y, z).getBlockData().getAsString(); h = h * 1000003 + t.hashCode(); if (Boolean.getBoolean("mb.dump")) dump.append(x).append(' ').append(y).append(' ').append(z).append(' ').append(t).append('\n'); if (!t.contains("air")) n++; if (t.contains("water") || t.contains("sand") || t.contains("fence") || t.contains("wire")) c.merge(t.replaceAll("\\[.*", ""), 1, Integer::sum); }
            if (dump.length() > 0) try { java.nio.file.Files.writeString(java.nio.file.Path.of("dump-" + how[k] + ".txt"), dump); } catch (java.io.IOException e) { e.printStackTrace(); }
            System.out.println("MB HASH " + how[k] + " " + Long.toHexString(h) + " n=" + n + " " + c); verify(k + 1);
        }, 100);
    }
    /** 틱마다 바뀐 칸을 trace-<방법>.txt 에 남긴다 — 다른 서버와 처음 갈라지는 틱을 찾을 때. */
    final Map<Long, String> seen = new HashMap<>();
    void trace(String how, int at) {
        StringBuilder out = new StringBuilder(); if (at == 0) seen.clear();
        for (int y = Y - 3; y < Y + 14; y++) for (int z = -16; z < 56; z++) for (int x = -16; x < 56; x++) {
            String t = w.getBlockAt(x, y, z).getBlockData().getAsString(); long key = (y + 64L) << 40 | (z + 64L) << 20 | x + 64;
            if (!t.equals(seen.put(key, t)) && at > 0) out.append(at).append(' ').append(x).append(' ').append(y).append(' ').append(z).append(' ').append(t).append('\n');
        }
        try { java.nio.file.Files.writeString(java.nio.file.Path.of("trace-" + how + ".txt"), out, java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND); } catch (java.io.IOException e) { e.printStackTrace(); }
    }
    /** 시험용: -Dmb.sample=<스레드 이름> 의 줄기를 2ms 마다 떠서 표본 파일로(JFR 이 깊은 줄기를 놓칠 때). */
    static void sampler(String name) {
        Thread t = new Thread(() -> {
            Thread target = Thread.getAllStackTraces().keySet().stream().filter(x -> x.getName().equals(name)).findFirst().orElseThrow();
            StringBuilder out = new StringBuilder(); long end = System.nanoTime() + 20_000_000_000L;
            while (System.nanoTime() < end) {
                try { Thread.sleep(2); } catch (InterruptedException e) { return; }
                StackTraceElement[] st = target.getStackTrace(); if (st.length < 8 || target.getState() != Thread.State.RUNNABLE) continue;
                out.append("S\n"); for (StackTraceElement e : st) out.append(e.getClassName()).append('.').append(e.getMethodName()).append(':').append(e.getLineNumber()).append('\n');
            }
            try { java.nio.file.Files.writeString(java.nio.file.Path.of("samples.txt"), out); } catch (java.io.IOException e) { e.printStackTrace(); }
        }, "sampler"); t.setDaemon(true); t.start();
    }
    /** -Dmb.split=<틱>: 데이터 팩만 돌리고 그 틱 뒤 점수판(mb)을 찍는다 — 함수가 한 틱 안에 끝났는지. */
    /** -Dmb.packs=<틱>: 매 틱 도는 데이터 팩 값 — 그 틱 동안 서버 스레드들이 쓴 CPU(틱당 ms)와 두 구역이 실제로 돈 틱(소의 나이). -Dmb.mobs=true 면 구역마다 주민 400. */
    void packs(int n) { w = Bukkit.getWorlds().get(0);
        if (System.getProperty("mb.sample") != null) sampler(System.getProperty("mb.sample")); for (int i = Integer.getInteger("mb.mobs", 0); i > 0; i--) cmd("function mb:mobs");
        Bukkit.getScheduler().runTaskLater(this, () -> {
            Map<String, Long> cpu = cpu(); long t0 = System.nanoTime(); int[] a = ages(); int fn0 = fns();
            Bukkit.getScheduler().runTaskLater(this, () -> {
                double sec = (System.nanoTime() - t0) / 1e9; int fn1 = fns(); int[] b = ages(); Map<String, Long> now = cpu(); StringBuilder o = new StringBuilder();
                now.forEach((k, v) -> { double ms = (v - cpu.getOrDefault(k, 0L)) / 1e6 / n; if (ms > 0.05) o.append(String.format(" %s=%.2f", k, ms)); });
                System.out.println(String.format("MB PACKS global-tps=%.1f fn-runs/s=%.1f region-tps=%.1f,%.1f cpu-ms/tick:%s", n / sec, (fn1 - fn0) / sec, (b[0] - a[0]) / sec, (b[1] - a[1]) / sec, o)); System.out.println("MB END");
            }, n);
        }, 400);
    }
    static int fns() { return Bukkit.getScoreboardManager().getMainScoreboard().getObjective("mb").getScore("#a").getScore(); }
    int[] ages() {
        int[] r = new int[2]; int i = 0;
        for (String k : new String[] {"clock0", "clock3200"}) { for (var e : w.getEntities()) if (e.getScoreboardTags().contains(k)) r[i] = ((org.bukkit.entity.Cow) e).getAge(); i++; }
        return r;
    }
    static Map<String, Long> cpu() {
        var mx = java.lang.management.ManagementFactory.getThreadMXBean(); Map<String, Long> m = new TreeMap<>();
        for (Thread t : Thread.getAllStackTraces().keySet()) { String k = t.getName().replaceAll("[0-9]+", "").replaceAll("-+$", ""); if (k.startsWith("furnace") || k.startsWith("Server thread")) m.merge(k, mx.getThreadCpuTime(t.threadId()), Long::sum); }
        return m;
    }
    void begin() {
        if (Integer.getInteger("mb.packs") != null) { Bukkit.getScheduler().runTaskLater(this, () -> packs(Integer.getInteger("mb.packs")), 100); return; }
        if (Integer.getInteger("mb.split") != null) {
            for (int i = Integer.getInteger("mb.mobs", 0); i > 0; i--) cmd("function mb:mobs");
            Bukkit.getScheduler().runTaskLater(this, () -> {
                var sb = Bukkit.getScoreboardManager().getMainScoreboard(); var o = sb.getObjective("mb"); TreeMap<String, Integer> t = new TreeMap<>();
                for (String e : sb.getEntries()) if (!e.startsWith("#") && o.getScore(e).isScoreSet()) t.put(e, o.getScore(e).getScore());
                System.out.println("MB SPLIT " + t); System.out.println("MB END");
            }, Integer.getInteger("mb.split")); return;
        }
        if (System.getProperty("mb.sample") != null) sampler(System.getProperty("mb.sample"));
        w = Bukkit.getWorlds().get(0);
        cmd("forceload add -32 -32 159 159"); cmd("gamerule doMobSpawning false"); cmd("gamerule maxCommandChainLength 1000000"); cmd("gamerule commandModificationBlockLimit 1000000");
        BlockData stone = Material.STONE.createBlockData(), air = Material.AIR.createBlockData();
        if (Boolean.getBoolean("mb.verify")) { cmd("gamerule randomTickSpeed 0"); cmd("gamerule doTileDrops false"); Bukkit.getScheduler().runTaskLater(this, () -> verify(Integer.getInteger("mb.from", 0)), 60); return; }
        scenes.add(new Scene("settype", i -> { Material m = i % 2 == 0 ? Material.STONE : Material.AIR; for (int y = Y; y < Y + H; y++) for (int z = 0; z < S; z++) for (int x = 0; x < S; x++) w.getBlockAt(x, y, z).setType(m); }));
        scenes.add(new Scene("nophysics", i -> area(false, i % 2 == 0 ? stone : air)));
        scenes.add(new Scene("gettype", i -> { int n = 0; for (int k = Integer.getInteger("mb.inner", 1); k > 0; k--) for (int y = Y; y < Y + H; y++) for (int z = 0; z < S; z++) for (int x = 0; x < S; x++) if (w.getBlockAt(x, y, z).getType() == Material.STONE) n++; if (n < 0) System.out.println(n); }));
        BlockData stair = Bukkit.createBlockData("oak_stairs[facing=east,half=top]");
        scenes.add(new Scene("stairs", i -> area(true, i % 2 == 0 ? stair : air)));
        scenes.add(new Scene("state", i -> { Material m = i % 2 == 0 ? Material.STONE : Material.AIR; for (int y = Y; y < Y + H; y++) for (int z = 0; z < S; z++) for (int x = 0; x < S; x++) { BlockState st = w.getBlockAt(x, y, z).getState(); st.setType(m); st.update(true, false); } }));
        scenes.add(new Scene("fill", i -> { for (int y = Y; y < Y + H; y += 8) cmd("fill 0 " + y + " 0 63 " + (y + 7) + " 63 " + (i % 2 == 0 ? "stone" : "air")); }));
        scenes.add(new Scene("function", i -> cmd("function mb:" + (i % 2 == 0 ? "stone" : "air"))));
        scenes.add(new Scene("clone", i -> { if (i % 2 == 0) cmd("clone 0 -64 0 63 -57 63 64 -40 64"); else cmd("fill 64 -40 64 127 -33 127 air"); }));
        scenes.add(new Scene("fillbiome", i -> cmd("fillbiome 0 -40 0 63 -9 63 " + (i % 2 == 0 ? "desert" : "plains"))));
        if (Bukkit.getPluginManager().isPluginEnabled("WorldEdit") || Bukkit.getPluginManager().isPluginEnabled("FastAsyncWorldEdit")) We.add(this, scenes);
        Bukkit.getScheduler().runTaskTimer(this, this::step, 100, 1);
        Bukkit.getRegionScheduler().runAtFixedRate(this, new Location(w, 5, Y, 5), t -> { long n = System.nanoTime(); double g = (n - rlast) / 1e6; rlast = n; if (g > rgap) rgap = g; }, 60, 1);
    }
    static final Set<String> SEEN = Set.of("settype", "nophysics", "stairs", "state", "fill", "function", "weset");
    boolean reached() { String n = scenes.get(si).name; return !SEEN.contains(n) || w.getBlockAt(63, Y + H - 1, 63).getType().isAir() == (rep % 2 == 1); }
    void step() {
        long n = System.nanoTime(); double g = (n - last) / 1e6; last = n; tick++;
        if (si < scenes.size() && !ONLY.isEmpty() && !ONLY.contains(scenes.get(si).name)) { si++; return; }
        if (si >= scenes.size()) { if (!end) System.out.println("MB END"); end = true; return; }
        if (phase == 0) { if (tick % 5 != 0) return; gap = 0; rgap = 0; t0 = System.nanoTime();
            try { scenes.get(si).act.accept(rep); } catch (Throwable t) { t.printStackTrace(); }
            call = (System.nanoTime() - t0) / 1e6; phase = 1; last = t0; done = 0; return; }
        if (done == 0 && reached()) done = (System.nanoTime() - t0) / 1e6;
        gap = Math.max(gap, g); phase++;
        if (phase < 15 || (done == 0 && phase < 400)) return;
        rows.add(new double[]{call, Math.max(gap, rgap), done}); phase = 0; rep++;
        if (rep < REPS) return;
        double[] c = rows.stream().skip(2).mapToDouble(r -> r[0]).sorted().toArray(), m = rows.stream().skip(2).mapToDouble(r -> r[1]).sorted().toArray();
        double[] dn = rows.stream().skip(2).mapToDouble(r -> r[2]).sorted().toArray(); Material at = w.getBlockAt(5, Y + 3, 5).getType();
        System.out.println(String.format("MB %-10s call=%.1f gap=%.1f gapmax=%.1f first=%.0f done=%.0f end=%s", scenes.get(si).name, c[c.length / 2], m[m.length / 2], m[m.length - 1], rows.get(0)[1], dn[dn.length / 2], at));
        rows.clear(); rep = 0; si++;
    }
}
