// T-016: 차원별 플레이어 목록(바닐라 ServerLevel.players 순서)과 청크 격자 근접 색인이 옛 조회와 같은 답을 내는지(IdentityKit 차분).
//
// 오라클 = 바닐라 목록 규칙(접속·차원 이동·리스폰 때 끝에 붙고 떠나면 빠짐)으로 만든 목록 + 옛 ChunkLevel 조회 사본(LegacyPlayerQueries).
// 후보 = PlayerRoster(실제 접속자 집합) + ChunkLevel 의 새 조회(격자 후보). 같은 각본(접속·이동·순간이동·탑승 위치·차원 이동·리스폰·
// 퇴장·다시 접속·조회 섞음)을 양쪽에 돌려 목록 순서와 조회 결과(고른 플레이어 eid, 상자 안 플레이어 순서)를 한 줄씩 비교한다.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.Consumer;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.LevelServices;
import org.domi.furnace.server.config.game.GameTest;
import org.domi.furnace.server.config.game.GameValues;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.ai.targeting.TargetingConditions;
import org.domi.furnace.server.identity.Differential;
import org.domi.furnace.server.identity.legacy.players.LegacyPlayerQueries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.PlayerRoster;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PlayerRosterIdentityTest {

    @BeforeAll
    static void install() { ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"))); }

    static final String[] DIMS = {"minecraft:overworld", "minecraft:the_nether", "minecraft:the_end"};
    static final GameMode[] MODES = {GameMode.SURVIVAL, GameMode.SURVIVAL, GameMode.SURVIVAL, GameMode.CREATIVE, GameMode.SPECTATOR, GameMode.ADVENTURE};
    static final double[] DISTS = {-1, -1, -1, 2, 5, 8, 16, 24, 32, 44, 64, 127.5, 128, 129, 200, 600, Double.NaN};
    static final double[] BOXES = {0.6, 0.9, 1.4, 3, 8, 20, 130, 300};
    static final TargetingConditions[] CONDS = {
            TargetingConditions.forNonCombat().range(8.0).ignoreLineOfSight(),
            TargetingConditions.forNonCombat().range(16.0).ignoreLineOfSight().ignoreInvisibilityTesting(),
            TargetingConditions.forCombat().range(35.0).ignoreLineOfSight(),
            TargetingConditions.forCombat().range(128.0).ignoreLineOfSight(),
            TargetingConditions.forNonCombat().range(1.5).ignoreLineOfSight(),
            TargetingConditions.forCombat().range(300.0).ignoreLineOfSight(),
            TargetingConditions.forNonCombat().ignoreLineOfSight(),
    };

    /** 각본: 플레이어 시작 상태 + 단계들. 양쪽이 각자 새 Player 를 만들어 같은 단계를 밟는다. */
    record Scene(int n, int[] dim, int[] mode, boolean[] dead, double[][] pos, int[] joinOrder, List<double[]> steps) {
        String summary() { return "players=" + n + " steps=" + steps.size(); }
    }

    static double coord(SplittableRandom r, double[] centers) {
        if (centers.length == 1) return r.nextInt(3) == 0 ? Math.round(centers[0] + r.nextDouble(-48, 48)) : centers[0] + r.nextDouble(-48, 48);   // 붐비는 도시
        return switch (r.nextInt(4)) {
            case 0 -> r.nextDouble(-1500, 1500);                                       // 흩어짐
            case 1 -> centers[r.nextInt(centers.length)] + r.nextDouble(-40, 40);     // 무리
            case 2 -> Math.round(r.nextDouble(-300, 300));                              // 정수 — 같은 거리 동률
            default -> 128.0 * r.nextInt(-6, 7) + r.nextDouble(-3, 3);                  // 격자 칸 경계 근처
        };
    }

    static Scene scene(SplittableRandom r) {
        int n = r.nextInt(5) == 0 ? r.nextInt(60, 221) : r.nextInt(1, 90);   // 1/5 은 큰 서버(비트 long 2개 이상 경로)
        return scene(r, n, false);
    }

    /** 너비 96 블록 안에 100~260명(칸 경계에 걸치게) — 촘촘한 격자와 짧은 반경부터 찾는 길. */
    static Scene crowdScene(SplittableRandom r) { return scene(r, r.nextInt(100, 260), true); }

    static Scene scene(SplittableRandom r, int n, boolean crowd) {
        double[] cx = crowd ? new double[] {r.nextInt(-200, 200)} : new double[] {r.nextDouble(-500, 500), r.nextDouble(-500, 500), 0.0};
        double[] cz = crowd ? new double[] {r.nextInt(-200, 200)} : new double[] {r.nextDouble(-500, 500), r.nextDouble(-500, 500), 0.0};
        int[] dim = new int[n], mode = new int[n];
        boolean[] dead = new boolean[n];
        double[][] pos = new double[n][];
        for (int i = 0; i < n; i++) {
            dim[i] = r.nextInt(10) < 7 ? 0 : 1 + r.nextInt(2);
            mode[i] = r.nextInt(MODES.length);
            dead[i] = r.nextInt(12) == 0;
            pos[i] = new double[] {coord(r, cx), r.nextInt(3) == 0 ? Math.round(r.nextDouble(-60, 120)) : r.nextDouble(-60, 120), coord(r, cz)};
        }
        int[] order = new int[n];
        for (int i = 0; i < n; i++) order[i] = i;
        for (int i = n - 1; i > 0; i--) {
            int j = r.nextInt(i + 1), t = order[i];
            order[i] = order[j];
            order[j] = t;
        }
        List<double[]> steps = new ArrayList<>();
        int m = r.nextInt(20, 90);
        for (int s = 0; s < m; s++) {
            int kind = r.nextInt(14);
            int who = r.nextInt(n);
            double qx = r.nextBoolean() ? pos[r.nextInt(n)][0] + r.nextDouble(-30, 30) : coord(r, cx);
            double qz = r.nextBoolean() ? pos[r.nextInt(n)][2] + r.nextDouble(-30, 30) : coord(r, cz);
            double qy = r.nextDouble(-60, 120);
            if (r.nextInt(3) == 0) { qx = Math.round(qx); qy = Math.round(qy); qz = Math.round(qz); }
            steps.add(new double[] {kind, who, qx, qy, qz, r.nextInt(1 << 20), r.nextDouble(-3, 3), r.nextDouble(-3, 3)});
        }
        return new Scene(n, dim, mode, dead, pos, order, steps);
    }

    static Player newPlayer(Scene s, int i) {
        var p = new Player(1000 + i, new UUID(0, i), "P" + i, new ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, MODES[s.mode[i]], false);
        p.applyMove(s.pos[i][0], s.pos[i][1], s.pos[i][2], 0, 0, true);
        if (s.dead[i]) p.vitals().setHealth(0.0f);
        return p;
    }

    /** 한쪽 실행: 목록 관리와 조회. */
    interface Side {
        void join(Player p);
        void leave(Player p);
        void changeDim(Player p, String d);
        void respawn(Player p);
        List<Player> list(String dim);
        /** 서버 전체 접속자 순서(바닐라 PlayerList.players). */
        List<Player> global();
        // 오버월드 레벨 조회
        Player nearest(double x, double y, double z, double dist, boolean ignoreCreative);
        Player nearestFrom(Cow from, double dist);
        boolean hasAlive(double x, double y, double z, double range);
        void inBox(AABB box, Consumer<Player> c);
        Player nearestCond(TargetingConditions c, Mob source, double x, double y, double z);
        BlockPlacementTest.TestLevel level();
    }

    /** 오라클: 바닐라 목록 규칙 + 옛 조회 사본. reorder 는 변이 점검용(옛 eid 해시 순 흉내). */
    static final class OracleSide implements Side {
        final Map<String, List<Player>> lists = new HashMap<>();
        final Set<Player> online = new HashSet<>();
        final List<Player> global = new ArrayList<>();   // placeNewPlayer 끝에, 퇴장 때 빼고, 리스폰은 빼고 끝에
        final BlockPlacementTest.TestLevel level = new BlockPlacementTest.TestLevel();
        final boolean eidOrder;

        OracleSide(boolean eidOrder) { this.eidOrder = eidOrder; }

        List<Player> l(String d) { return lists.computeIfAbsent(d, k -> new ArrayList<>()); }

        public void join(Player p) {
            if (online.add(p)) {
                l(p.dimension()).add(p);
                global.add(p);
            }
        }

        public void leave(Player p) {
            if (online.remove(p)) {
                l(p.dimension()).remove(p);
                global.remove(p);
            }
        }

        public void changeDim(Player p, String d) {
            if (d.equals(p.dimension())) return;   // 바닐라 changeDimension 같은 차원 = 순간이동만(목록 그대로)
            if (online.contains(p)) {
                l(p.dimension()).remove(p);
                p.dimension(d);
                l(d).add(p);
            } else {
                p.dimension(d);
            }
        }

        public void respawn(Player p) {
            if (!online.contains(p)) return;
            l(p.dimension()).remove(p);
            l(p.dimension()).add(p);
            global.remove(p);
            global.add(p);
        }

        public List<Player> global() {
            List<Player> out = new ArrayList<>(global);
            if (eidOrder) out.sort((a, b) -> Integer.compare(a.entityId(), b.entityId()));
            return out;
        }

        public List<Player> list(String dim) {
            List<Player> out = new ArrayList<>(l(dim));
            if (eidOrder) out.sort((a, b) -> Integer.compare(a.entityId(), b.entityId()));
            return out;
        }

        List<Player> here() { return list(DIMS[0]); }

        public Player nearest(double x, double y, double z, double dist, boolean ic) { return LegacyPlayerQueries.getNearestPlayer(here(), x, y, z, dist, ic); }
        public Player nearestFrom(Cow from, double dist) { return LegacyPlayerQueries.getNearestPlayerFrom(here(), from.x(), from.y(), from.z(), dist); }
        public boolean hasAlive(double x, double y, double z, double range) {
            // 의도한 바닐라 수정(PR #308 검토 R1): 음수 거리는 거리 무관(EntityGetter.hasNearbyAlivePlayer 의 range < 0.0 ||). 옛 코드는 d < range².
            if (range < 0.0) {
                for (Player p : here()) if (!p.isDisconnected() && !p.isSpectator() && p.isAlive()) return true;
                return false;
            }
            return LegacyPlayerQueries.hasNearbyAlivePlayer(here(), x, y, z, range);
        }
        public void inBox(AABB box, Consumer<Player> c) { LegacyPlayerQueries.forEachPlayerIn(here(), box, c); }
        public Player nearestCond(TargetingConditions c, Mob source, double x, double y, double z) {
            return LegacyPlayerQueries.getNearestPlayer(here(), c, source, x, y, z);
        }
        public BlockPlacementTest.TestLevel level() { return level; }
    }

    /** 후보: 실제 접속자 집합(PlayerRoster) + 격자 색인을 쓰는 ChunkLevel 조회. */
    static final class RosterSide implements Side {
        final PlayerRoster roster = new PlayerRoster();
        final PlayerRoster.Level here = roster.level(DIMS[0]);
        final BlockPlacementTest.TestLevel level = new BlockPlacementTest.TestLevel() {
            final LevelServices services = new LevelServices.Delegating(LevelServices.DEFAULT) {
                @Override public void forEachPlayer(Consumer<Player> c) { here.forEach(c); }
                @Override public PlayerRoster.Level playerIndex() { return here; }
            };

            @Override protected LevelServices services() { return services; }
            @Override public GameValues game() { return game; }
        };
        GameValues game = GameValues.DEFAULT;
        final Map<Integer, Player> online = new HashMap<>();

        public void join(Player p) {
            roster.put(p);
            online.put(p.entityId(), p);
            check();
        }

        public void leave(Player p) {
            roster.remove(p.entityId());
            online.remove(p.entityId());
            check();
        }

        public void changeDim(Player p, String d) {
            p.dimension(d);
            check();
        }

        public void respawn(Player p) {
            roster.relist(p);
            check();
        }

        /** 목록에 든 집합 = 옛 정의(접속 중이고 차원 필드가 그 차원). */
        void check() {
            for (String d : DIMS) {
                Set<Player> want = new HashSet<>();
                for (Player p : online.values()) if (d.equals(p.dimension())) want.add(p);
                Set<Player> got = new HashSet<>(List.of(roster.level(d).toArray()));
                if (!want.equals(got)) throw new AssertionError("집합 다름 " + d);
            }
        }

        public List<Player> list(String dim) { return List.of(roster.level(dim).toArray()); }

        public List<Player> global() { return roster.onlineInOrder(); }

        public Player nearest(double x, double y, double z, double dist, boolean ic) { return level.getNearestPlayer(x, y, z, dist, ic); }
        public Player nearestFrom(Cow from, double dist) { return level.getNearestPlayer(from, dist); }
        public boolean hasAlive(double x, double y, double z, double range) { return level.hasNearbyAlivePlayer(x, y, z, range); }
        public void inBox(AABB box, Consumer<Player> c) { level.forEachPlayerIn(box, c); }
        public Player nearestCond(TargetingConditions c, Mob source, double x, double y, double z) { return level.getNearestPlayer(c, source, x, y, z); }
        public BlockPlacementTest.TestLevel level() { return level; }
    }

    static String id(Player p) { return p == null ? "-" : Integer.toString(p.entityId()); }

    static String ids(List<Player> l) {
        StringBuilder b = new StringBuilder();
        for (Player p : l) b.append(p.entityId()).append(',');
        return b.toString();
    }

    /** 각본을 한쪽에서 돌려 기록 줄들을 돌려준다. */
    static List<String> run(Scene s, Side side) {
        List<String> out = new ArrayList<>();
        Player[] ps = new Player[s.n];
        for (int i = 0; i < s.n; i++) ps[i] = newPlayer(s, i);
        for (int i : s.joinOrder) {
            ps[i].dimension(DIMS[s.dim[i]]);
            side.join(ps[i]);
        }
        Cow cow = new Cow(side.level(), side.level().nextEntityId());
        cow.moveTo(0, -60, 0, 0, 0);
        side.level().addFreshEntity(cow);
        Set<Player> left = new HashSet<>();
        for (double[] st : s.steps) {
            int kind = (int) st[0];
            Player p = ps[(int) st[1]];
            double qx = st[2], qy = st[3], qz = st[4], ex = st[6], ez = st[7];
            int bits = (int) st[5];
            switch (kind) {
                case 0 -> p.applyMove(p.x() + ex * 10, p.y(), p.z() + ez * 10, 0, 0, true);   // 걸음(칸 경계를 넘기도)
                case 1 -> p.setPosRaw(qx, qy, qz);                                            // 순간이동
                case 2 -> p.setRidingPos(p.x() + ex, p.y() + 0.5, p.z() + ez);                // 탈것이 옮김
                case 3 -> side.changeDim(p, DIMS[bits % 3]);
                case 4 -> side.respawn(p);
                case 5 -> {
                    side.leave(p);
                    left.add(p);
                }
                case 6 -> {
                    if (left.remove(p)) side.join(p);
                }
                default -> {   // 조회
                    double dist = DISTS[bits % DISTS.length];
                    boolean ic = (bits >> 5 & 1) == 1;
                    cow.moveTo(qx, qy, qz, 0, 0);
                    switch ((bits >> 6) % 5) {
                        case 0 -> out.add("near " + id(side.nearest(qx, qy, qz, dist, ic)));
                        case 1 -> out.add("from " + id(side.nearestFrom(cow, dist)));
                        case 2 -> out.add("alive " + side.hasAlive(qx, qy, qz, Double.isNaN(dist) ? 5 : dist));
                        case 3 -> {
                            double h = BOXES[(bits >> 9) % BOXES.length] / 2;
                            List<Player> got = new ArrayList<>();
                            side.inBox(new AABB(qx - h, qy - h, qz - h, qx + h, qy + h, qz + h), got::add);
                            out.add("box " + ids(got));
                        }
                        default -> {
                            TargetingConditions c = CONDS[(bits >> 9) % CONDS.length];
                            out.add("cond " + id(side.nearestCond(c, cow, qx, qy + 1, qz)) + " " + id(side.nearestCond(c, null, qx, qy, qz)));
                        }
                    }
                }
            }
            if (kind <= 6) out.add("list " + ids(side.list(DIMS[0])) + " | " + ids(side.list(DIMS[1])) + " | 전체 " + ids(side.global()));
        }
        return out;
    }

    /** 처음 다른 줄(번호·양쪽 줄). */
    static String firstDifference(List<String> a, List<String> b) {
        for (int i = 0; i < Math.min(a.size(), b.size()); i++) {
            if (!a.get(i).equals(b.get(i))) return "줄 " + i + " 옛=" + a.get(i) + " 새=" + b.get(i) + (i > 0 ? " 앞줄=" + a.get(i - 1) : "");
        }
        return a.size() == b.size() ? null : "줄 수 " + a.size() + " / " + b.size();
    }

    static Differential<Scene, List<String>> differential() {
        return Differential.<Scene, List<String>>of("t016-player-roster", PlayerRosterIdentityTest::scene)
                .seed(0x7016L).iterations(400).describe(Scene::summary).compare(PlayerRosterIdentityTest::firstDifference);
    }

    @Test
    void sameListsAndQueriesAsVanillaOrderedLegacy() {
        differential().check(s -> run(s, new OracleSide(false)), s -> run(s, new RosterSide()));
    }

    @Test
    void sameQueriesInACrowdedCity() {
        Differential.<Scene, List<String>>of("city-player-roster", PlayerRosterIdentityTest::crowdScene)
                .seed(0xC17FL).iterations(250).describe(Scene::summary).compare(PlayerRosterIdentityTest::firstDifference)
                .check(s -> run(s, new OracleSide(false)), s -> run(s, new RosterSide()));
    }

    /** 변이 점검: 옛 순서(eid 순 — 예전 ConcurrentHashMap 값 순서 흉내)로 돌리면 이 차분이 잡는다(순서가 결과에 드러난다). */
    @Test
    void detectsOldEidOrder() {
        differential().iterations(100).assertDetects(s -> run(s, new OracleSide(false)), s -> run(s, new OracleSide(true)));
    }

    /** 예전 Mob.checkDespawn(기억 없이 매번 가장 가까운 사람을 찾는다): 사라져야 하면 참. */
    static boolean legacyCheckDespawn(Mob m, List<Player> here, int hard, int soft, int idle) {
        Player nearest = null;
        double best = Double.MAX_VALUE;
        for (Player p : here) {
            if (p.isSpectator() || p.isDisconnected() || !p.isAlive() || !p.affectsSpawning()) continue;
            double dx = p.x() - m.x(), dy = p.y() - m.y(), dz = p.z() - m.z(), d = dx * dx + dy * dy + dz * dz;
            if (d < best) {
                best = d;
                nearest = p;
            }
        }
        if (nearest == null) return false;
        boolean gone = hard >= 0 && best > (double) hard * hard;
        double near = soft < 0 ? 1024.0 : (double) soft * soft;
        if (soft >= 0 && m.noActionTime > idle && m.random.nextInt(800) == 0 && best > near) gone = true;
        else if (best < near) m.noActionTime = 0;
        return gone;
    }

    /** 몹의 사라짐 검사: 지난번 가까이 있던 사람을 먼저 보는 길이 매번 찾는 것과 같은 결과·같은 난수를 낸다(사람이 걷고 뛰고, 관전자가 되고, 죽고, 나가고, 다시 온다). */
    @Test
    void despawnCheckSameAsSearchingEveryTime() { despawnCheck(GameValues.DEFAULT, 128, 32, 600, 5000, 300); }

    /** furnace.yml mob-despawn 을 바꿔도 같다: 즉시 거리가 짧은 것·긴 것·꺼진 것, 가끔 사라지기를 끈 것. */
    @Test
    void despawnCheckSameWithOtherSettings() {
        for (int[] v : new int[][] {{64, 48, 610}, {20, 48, 600}, {128, 8, 0}, {-1, 32, 620}, {40, -1, 600}, {10, 16, 600}}) {
            despawnCheck(GameTest.values("mob-despawn: {hard-distance: " + v[0] + ", soft-distance: " + v[1] + ", idle-ticks: " + v[2] + "}\n"), v[0], v[1], v[2], 1, v[0] < 0 ? 0 : 1);
        }
    }

    private static void despawnCheck(GameValues rules, int hard, int soft, int idleLimit, int minKept, int minGone) {
        SplittableRandom r = new SplittableRandom(0xDE5);
        int kept = 0, gone = 0;
        for (int round = 0; round < 60; round++) {
            RosterSide side = new RosterSide();
            side.game = rules;
            Scene sc = scene(r, r.nextInt(1, 40), true);
            Player[] ps = new Player[sc.n];
            for (int i = 0; i < sc.n; i++) side.join(ps[i] = newPlayer(sc, i));
            double cx = ps[0].x(), cz = ps[0].z();
            Zombie got = null, want = null;
            for (int t = 0; t < 400; t++) {
                if (got == null || got.isRemoved()) {
                    got = new Zombie(side.level(), side.level().nextEntityId());
                    want = new Zombie(side.level(), side.level().nextEntityId());
                    long seed = r.nextLong();
                    for (Zombie z : List.of(got, want)) {
                        z.moveTo(cx, 30, cz, 0, 0);
                        ((org.domi.furnace.server.block.LegacyRandomSource) z.random).setSeed(seed);
                    }
                }
                Player p = ps[r.nextInt(sc.n)];
                switch (r.nextInt(12)) {
                    case 0 -> p.setPosRaw(cx + r.nextDouble(-200, 200), 30, cz + r.nextDouble(-200, 200));
                    case 1 -> p.setPosRaw(cx + r.nextDouble(-34, 34), 30, cz + r.nextDouble(-34, 34));
                    case 2 -> p.vitals().loadGameTypes(null, MODES[r.nextInt(MODES.length)], false);
                    case 3 -> p.affectsSpawning(r.nextBoolean());
                    case 4 -> p.vitals().setHealth(r.nextInt(3) == 0 ? 0f : 20f);
                    case 5 -> side.leave(p);
                    case 6 -> side.join(p);
                    case 7 -> side.changeDim(p, DIMS[r.nextInt(2)]);
                    default -> p.applyMove(p.x() + r.nextDouble(-2, 2), p.y(), p.z() + r.nextDouble(-2, 2), 0, 0, true);
                }
                int idle = r.nextInt(4) == 0 ? 601 + r.nextInt(50) : got.noActionTime + 1;
                got.noActionTime = want.noActionTime = idle;
                boolean remove = legacyCheckDespawn(want, side.list(DIMS[0]), hard, soft, idleLimit);
                got.checkDespawn();
                assertEquals(remove, got.isRemoved(), "사라짐");
                assertEquals(want.noActionTime, got.noActionTime, "noActionTime");
                assertEquals(want.random.nextLong(), got.random.nextLong(), "난수");
                if (remove) gone++;
                else if (want.noActionTime == 0) kept++;
            }
        }
        assertTrue(kept >= minKept && gone >= minGone, "가까운 회차 " + kept + ", 사라진 회차 " + gone);
    }

    /** 격자 후보는 상자 안 플레이어를 모두 담고 목록 순서를 지킨다(같은 스레드에서 위치를 바꾼 직후에도). */
    @Test
    void nearCandidatesAreSupersetInListOrder() {
        SplittableRandom r = new SplittableRandom(16);
        for (int round = 0; round < 300; round++) {
            PlayerRoster roster = new PlayerRoster();
            PlayerRoster.Level lv = roster.level(DIMS[0]);
            int n = r.nextInt(1, 200);
            List<Player> ps = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                var p = new Player(5000 + i, new UUID(1, i), "Q" + i, new ConcurrentEmbeddedChannel());
                p.applyMove(r.nextDouble(-700, 700), 0, r.nextDouble(-700, 700), 0, 0, true);
                roster.put(p);
                ps.add(p);
            }
            for (int k = 0; k < 40; k++) {
                Player mv = ps.get(r.nextInt(n));
                mv.setPosRaw(r.nextDouble(-700, 700), 0, r.nextDouble(-700, 700));
                double x0 = r.nextDouble(-800, 800), z0 = r.nextDouble(-800, 800);
                double x1 = x0 + r.nextDouble(0, 400), z1 = z0 + r.nextDouble(0, 400);
                List<Player> got = new ArrayList<>();
                lv.forEachNear(x0, z0, x1, z1, got::add);
                List<Player> order = List.of(lv.toArray());
                int last = -1;
                for (Player p : got) {
                    int at = order.indexOf(p);
                    assertTrue(at > last, "목록 순서");
                    last = at;
                }
                for (Player p : order) {
                    if (p.x() >= x0 && p.x() <= x1 && p.z() >= z0 && p.z() <= z1) assertTrue(got.contains(p), "상자 안 플레이어 빠짐");
                }
            }
        }
    }

    /** 바닐라 순서 고정 예: 같은 차원 리스폰은 끝으로, 차원 이동은 떠난 쪽에서 빠지고 닿은 쪽 끝에. */
    @Test
    void vanillaOrderExamples() {
        PlayerRoster roster = new PlayerRoster();
        Player a = new Player(1, new UUID(2, 1), "A", new ConcurrentEmbeddedChannel());
        Player b = new Player(2, new UUID(2, 2), "B", new ConcurrentEmbeddedChannel());
        Player c = new Player(3, new UUID(2, 3), "C", new ConcurrentEmbeddedChannel());
        roster.put(c);
        roster.put(a);
        roster.put(b);
        assertEquals(List.of(c, a, b), List.of(roster.level(DIMS[0]).toArray()), "접속 순");
        assertEquals(List.of(c, a, b), roster.onlineInOrder(), "서버 전체도 접속 순");
        roster.relist(c);
        assertEquals(List.of(a, b, c), List.of(roster.level(DIMS[0]).toArray()), "리스폰은 끝으로");
        assertEquals(List.of(a, b, c), roster.onlineInOrder(), "서버 전체도 리스폰은 끝으로(PlayerList.respawn)");
        a.dimension(DIMS[1]);
        assertEquals(List.of(b, c), List.of(roster.level(DIMS[0]).toArray()));
        a.dimension(DIMS[0]);
        assertEquals(List.of(b, c, a), List.of(roster.level(DIMS[0]).toArray()), "돌아오면 끝에");
        assertEquals(List.of(a, b, c), roster.onlineInOrder(), "차원 이동은 서버 전체 순서를 안 바꾼다");
        roster.put(b);   // 멱등(Region.adopt) — 순서 그대로
        assertEquals(List.of(b, c, a), List.of(roster.level(DIMS[0]).toArray()));
        roster.remove(c.entityId());
        assertEquals(List.of(b, a), List.of(roster.level(DIMS[0]).toArray()));
        assertNull(c.rosterLevel());
        c.dimension(DIMS[1]);   // 접속 안 한 플레이어의 차원 바꾸기는 목록에 영향 없음
        assertTrue(roster.level(DIMS[1]).isEmpty());
    }
}
