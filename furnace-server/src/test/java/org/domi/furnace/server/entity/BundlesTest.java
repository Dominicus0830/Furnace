// 꾸러미를 누르고 있기(바닐라 1.21.3 BundleItem.use·onUseTick): 첫 틱에 한 묶음, 열 틱 뒤부터 두 틱마다 한 묶음씩 앞으로 던진다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.menu.BundleContents;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.ItemRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BundlesTest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;

    @BeforeEach
    void setUp() throws Exception {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        core.world().setRegistries(BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"), ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        core.world().submitAtChunk(C00, r -> r.chunkAtBlocking(C00)).get(30, TimeUnit.SECONDS);
    }

    @AfterEach
    void tearDown() throws Exception {
        core.plugins().close();
        sched.close();
        TestServers.drainIoPools();
    }

    @Test
    void holdingUseThrowsOneStackAtATime() throws Exception {
        ItemStack bundle = B.stack("minecraft:blue_bundle", 1);
        var c = BundleContents.of(bundle);
        c.tryInsert(B.stack("minecraft:stone", 5));
        c.tryInsert(B.stack("minecraft:dirt", 6));
        c.tryInsert(B.stack("minecraft:stick", 7));
        PlayerInventory inv = new PlayerInventory();
        inv.set(36, c.applyTo(bundle));
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
        p.inventory(inv);
        p.inventoryHost(new Player.InventoryHost() {
            public ItemStack slot(int w) { return inv.get(w); }
            public int selected() { return 0; }
            public void replace(int w, ItemStack expect, ItemStack now) { inv.replace(w, expect, now); }
            public int permissionLevel() { return 0; }
        });
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        List<String> thrown = core.world().submitAtChunk(C00, r -> {
            r.adopt(p);
            r.handleUseItem(p, 0, 1, 0f, 0f);
            assertEquals(0, p.usingHand);
            assertEquals(Bundles.USE_TICKS, p.usingTicks);
            List<String> out = new ArrayList<>();
            java.util.Set<Object> seen = new java.util.HashSet<>();
            for (int tick = 0; tick < 200; tick++) {
                Consuming.tick(p, r);
                for (var e : r.level().entities().tickSnapshot()) {
                    if (e instanceof ItemEntity ie && seen.add(ie.uuid())) {
                        out.add(tick + " " + ItemTools.itemName(ie.getItem()) + " " + ie.getItem().count());
                        assertTrue(ie.vz() > 0.1, "보는 쪽(+z)으로 던진다");
                    }
                }
            }
            return out;
        }).get(30, TimeUnit.SECONDS);
        assertEquals(List.of("0 minecraft:stick 7", "12 minecraft:dirt 6", "14 minecraft:stone 5"), thrown);
        assertTrue(BundleContents.of(inv.get(36)).isEmpty());
        assertEquals(-1, p.usingHand, "200 틱이면 끝난다");
    }
}
