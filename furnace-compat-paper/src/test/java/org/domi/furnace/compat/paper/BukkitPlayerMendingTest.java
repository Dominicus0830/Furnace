package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Paper Player#applyMending·giveExp(n, true): 임시 구슬로 한 번 고치고(PlayerItemMendEvent) 남은 경험치를 돌려준다. */
class BukkitPlayerMendingTest {

    @Test
    void applyMendingRepairsOnceAndFiresEvent() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start()) {
            var a = server.join("Rhea");
            server.tick(3);
            Player p = Compat.player(a.player());
            var log = new CopyOnWriteArrayList<String>();
            var cancel = new boolean[1];
            var cap = new int[] {-1};
            server.api().events().subscribe(server.plugin(CompatTestPlugin.class), org.domi.furnace.api.event.player.PlayerItemMendEvent.class,
                    org.domi.furnace.api.event.EventPriority.NORMAL, false, e -> {
                        log.add(e.slot() + " " + e.repairAmount() + "/" + e.consumedExperience() + " " + (e.orb() != null));
                        if (cap[0] >= 0) e.setRepairAmount(cap[0]);
                        if (cancel[0]) e.setCancelled(true);
                    });
            var pool = java.util.concurrent.Executors.newSingleThreadExecutor();
            try {
                assertEquals(10, call(server, pool, () -> p.applyMending(10)), "고칠 장비가 없으면 그대로");
                assertTrue(log.isEmpty());

                call(server, pool, () -> { p.getInventory().setItemInMainHand(damaged()); return 0; });
                assertEquals(0, call(server, pool, () -> p.applyMending(10)), "경험치 10 → 내구도 20, 경험치 10 소비");
                assertEquals(80, damage(server, pool, p));
                assertEquals(java.util.List.of("MAIN_HAND 20/10 true"), log);

                cap[0] = 4;
                assertEquals(8, call(server, pool, () -> p.applyMending(10)), "1.20.1: 쓴 경험치는 바꾼 양(4)으로 다시 센다");
                assertEquals(76, damage(server, pool, p));

                cap[0] = -1;
                cancel[0] = true;
                assertEquals(10, call(server, pool, () -> p.applyMending(10)), "취소하면 그대로 돌려준다");
                assertEquals(76, damage(server, pool, p));
            } finally {
                pool.shutdown();
            }
        }
    }

    private static ItemStack damaged() {
        ItemStack it = new ItemStack(Material.DIAMOND_PICKAXE);
        var meta = it.getItemMeta();
        meta.addEnchant(Enchantment.MENDING, 1, true);
        ((Damageable) meta).setDamage(100);
        it.setItemMeta(meta);
        return it;
    }

    private static int damage(FurnaceTestServer server, java.util.concurrent.ExecutorService pool, Player p) throws Exception {
        return call(server, pool, () -> ((Damageable) p.getInventory().getItemInMainHand().getItemMeta()).getDamage());
    }

    /** 소유 스레드로 넘겨 기다리는 호출이라 다른 스레드에서 부르고, 시험 스레드는 틱을 돌려 준다. */
    private static int call(FurnaceTestServer server, java.util.concurrent.ExecutorService pool, java.util.concurrent.Callable<Integer> c) throws Exception {
        var f = pool.submit(c);
        while (!f.isDone()) server.tick(1);
        return f.get();
    }
}
