// 틱 범위 표(TickRangeGrid)와 그것을 쓰는 Region 판정이, 플레이어를 청크마다 훑고 티켓을 하나씩 묻는 판정과 같은 답을 내는지.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TickRangeGridTest {

    private record P(int x, int z, int[] r) {}

    @Test
    void paintedSquaresMatchBruteForce() {
        SplittableRandom r = new SplittableRandom(7);
        TickRangeGrid g = new TickRangeGrid();
        int near = 0;
        for (int round = 0; round < 300; round++) {
            List<P> ps = new ArrayList<>();
            int spread = 1 + r.nextInt(60);
            int[] usual = {2 + r.nextInt(12), 2 + r.nextInt(9), 3 + r.nextInt(9), 3 + r.nextInt(9)};
            for (int n = r.nextInt(12); n > 0; n--) {
                int[] own = r.nextInt(4) == 0 ? new int[] {r.nextInt(15), r.nextInt(15), r.nextInt(15), r.nextInt(15)} : usual;
                ps.add(new P(r.nextInt(-spread, spread), r.nextInt(-spread, spread), own));
            }
            for (int again = 0; again < 2; again++) {
                g.begin(round, 0);
                for (P p : ps) g.player(p.x, p.z, p.r[0], p.r[1], p.r[2], p.r[3], p.r[0]);
                assertEquals(again == 0, g.end(), "같은 입력이면 다시 칠하지 않는다");
            }
            assertTrue(g.usable());
            for (int x = -80; x <= 80; x += 1) for (int z = -80; z <= 80; z += 3) {
                int want = 0;
                for (P p : ps) {
                    int d = Math.max(Math.abs(p.x - x), Math.abs(p.z - z));
                    for (int b = 0; b < 4; b++) if (d <= p.r[b]) want |= 1 << b;
                    if (d <= Region.NATURAL_SPAWN_RANGE) want |= TickRangeGrid.SPAWN_NEAR;
                }
                assertEquals(want, g.bits(g.cell(x, z)) & (15 | TickRangeGrid.SPAWN_NEAR), x + "," + z);
                if (want != 0) near++;
            }
        }
        assertTrue(near > 1000);
    }

    @Test
    void tooWideRegionIsNotPainted() {
        TickRangeGrid g = new TickRangeGrid();
        g.begin(0, 0);
        g.player(0, 0, 5, 5, 5, 5, 5);
        g.player(100_000, 100_000, 5, 5, 5, 5, 5);
        assertTrue(g.end());
        assertFalse(g.usable(), "플레이어를 직접 훑는 길로");
        g.begin(0, 0);
        assertTrue(g.end());
        assertTrue(g.usable(), "플레이어가 없으면 플레이어 몫은 어디나 없다");
        assertEquals(0, g.bits(g.cell(0, 0)));
    }

    /** 실제 region 에서: 플레이어를 옮기고 강제 로드·플러그인 티켓·포털 티켓·거리를 바꿔 가며 표 판정과 직접 판정을 견준다. */
    @Test
    void regionRangesFollowPlayersAndTickets(@TempDir Path tmp) throws Exception {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        ServerCore core = TestServers.core(tmp, sched);
        try {
            World w = core.world();
            w.setRegistries(BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"), ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
            int[] seen = new int[4];
            w.submitAtChunk(new ChunkPos(0, 0), r -> {
                Player[] ps = new Player[3];
                for (int i = 0; i < ps.length; i++) {
                    ps[i] = new Player(w.entityIds().next(), UUID.randomUUID(), "P" + i, new ConcurrentEmbeddedChannel());
                    ps[i].inventory(new PlayerInventory());
                    ps[i].applyMove(i * 40, -60, 8, 0, 0, true);
                    r.players().put(ps[i].entityId(), ps[i]);
                }
                SplittableRandom rnd = new SplittableRandom(3);
                try {
                    for (int step = 0; step < 120; step++) {
                        int cx = rnd.nextInt(-20, 20), cz = rnd.nextInt(-20, 20);
                        long before = r.rangeEpoch();
                        boolean mustAdvance = true;
                        switch (rnd.nextInt(9)) {
                            case 0 -> { mustAdvance = w.forcedChunks().set(cx, cz, true); }
                            case 1 -> { long[] k = w.forcedChunks().sortedKeys(); mustAdvance = k.length > 0 && w.forcedChunks().set(ForcedChunks.xOf(k[0]), ForcedChunks.zOf(k[0]), false); }
                            case 2 -> w.addPluginTicket(cx, cz, 1, true);
                            case 3 -> w.addTicket(cx, cz, 3, 300);
                            case 4 -> { core.setSimulationDistance(2 + step % 9); mustAdvance = false; }
                            case 5 -> { ps[0].vitals().setGameMode(step % 2 == 0 ? GameMode.SPECTATOR : GameMode.SURVIVAL); mustAdvance = false; }
                            default -> {
                                Player p = ps[rnd.nextInt(ps.length)];
                                int ox = (int) Math.floor(p.x()) >> 4;
                                int nx = rnd.nextInt(-300, 300);
                                p.applyMove(nx, -60, rnd.nextInt(-300, 300), 0, 0, true);
                                mustAdvance = ox != nx >> 4 && p.gameMode() != GameMode.SPECTATOR;
                            }
                        }
                        r.refreshTickRanges();
                        if (mustAdvance) assertTrue(r.rangeEpoch() > before, "범위가 바뀌면 세대가 는다");
                        long same = r.rangeEpoch();
                        r.refreshTickRanges();
                        assertEquals(same, r.rangeEpoch(), "그대로면 세대도 그대로");
                        for (int x = -40; x <= 40; x++) for (int z = -40; z <= 40; z += 2) {
                            String at = "걸음 " + step + " 청크 " + x + "," + z;
                            long key = Regionizer.chunkKey(x, z);
                            boolean section = r.naturalSpawningAllowed(x, z), entity = r.entityTicking(key), level = r.inBlockTickingRange(x, z, false), block = r.inBlockTickingRange(x, z, true);
                            assertEquals(section, r.sectionInRange(x, z), at);
                            assertEquals(entity, r.entityInRange(key), at);
                            assertEquals(level, r.blockInRange(x, z, false), at);
                            assertEquals(block, r.blockInRange(x, z, true), at);
                            if (section) seen[0]++;
                            if (entity) seen[1]++;
                            if (level) seen[2]++;
                            if (!section && level) seen[3]++;
                        }
                    }
                } finally {
                    r.players().clear();
                }
                return null;
            }).get(120, TimeUnit.SECONDS);
            for (int n : seen) assertTrue(n > 100, java.util.Arrays.toString(seen));
        } finally {
            core.plugins().close();
            sched.close();
            TestServers.drainIoPools();
        }
    }
}
