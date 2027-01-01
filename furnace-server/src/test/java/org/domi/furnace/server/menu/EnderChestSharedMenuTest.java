// 엔더 상자 창의 클릭이 다른 스레드의 쓰기와 섞이지 않는지.
package org.domi.furnace.server.menu;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.EnderChestInventory;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.EnderChestContainer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class EnderChestSharedMenuTest {

    private static final int CLICKS = 200_000;

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static final class Viewer {
        final PlayerInventory inv = new PlayerInventory();
        final CraftingMenuTest.Player player = new CraftingMenuTest.Player(inv, null);
        final EnderChestMenu menu;

        Viewer(EnderChestInventory chest) {
            menu = new EnderChestMenu(1, new InventoryMenu(inv, player).inventoryContainer(), new EnderChestContainer(chest, null, null), null, player);
        }

        /** 위 칸 셋과 자기 칸 셋 사이를 집고 놓고 옮긴다. */
        void play(long seed) {
            Random r = new Random(seed);
            for (int i = 0; i < CLICKS; i++) {
                int slot = r.nextBoolean() ? r.nextInt(3) : 27 + r.nextInt(3), button = r.nextInt(2);
                ClickType type = r.nextInt(3) == 0 ? ClickType.QUICK_MOVE : ClickType.PICKUP;
                assertTrue(menu.runClick(() -> menu.clicked(slot, button, type, player)));
            }
        }

        int total() {
            int n = menu.getCarried().count();
            for (ItemStack s : inv.snapshot()) if (s != null) n += s.count();
            for (ItemStack s : player.dropped) n += s.count();
            return n;
        }
    }

    @Test
    void twoViewersOnDifferentThreadsKeepTheItemCount() throws Exception {
        var chest = new EnderChestInventory();
        for (int i = 0; i < 3; i++) chest.set(i, B.stack("minecraft:diamond", 40));
        Viewer a = new Viewer(chest), b = new Viewer(chest);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            var fa = pool.submit(() -> { go.await(); a.play(1); return null; });
            var fb = pool.submit(() -> { go.await(); b.play(2); return null; });
            go.countDown();
            fa.get(60, TimeUnit.SECONDS);
            fb.get(60, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        int n = a.total() + b.total();
        for (ItemStack s : chest.snapshot()) n += s.count();
        assertEquals(120, n);
    }

    /** 처리기가 클릭 안에서 멈춰 있으면 다른 사람의 클릭은 한도까지만 기다리고 아무것도 바꾸지 않는다. */
    @Test
    void clickGivesUpWhileAnotherClickIsStuck() throws Exception {
        var chest = new EnderChestInventory();
        chest.set(0, B.stack("minecraft:diamond", 40));
        Viewer a = new Viewer(chest), b = new Viewer(chest);
        CountDownLatch in = new CountDownLatch(1), out = new CountDownLatch(1);
        Thread t = new Thread(() -> a.menu.runClick(() -> {
            in.countDown();
            try { out.await(30, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }));
        t.start();
        assertTrue(in.await(10, TimeUnit.SECONDS));
        assertFalse(b.menu.runClick(() -> b.menu.clicked(0, 0, ClickType.PICKUP, b.player)));
        out.countDown();
        t.join(10_000);
        assertEquals(0, b.total());
        assertEquals(40, chest.get(0).count());
    }
}
