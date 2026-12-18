package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.destroystokyo.paper.event.inventory.PrepareResultEvent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.event.EventPriority;
import org.bukkit.plugin.RegisteredListener;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper CraftEventFactory.callPrepareResultEvent — 열린 창의 결과 칸을 이벤트로 바꿀 수 있고, 바뀐 값이 창에 되쓰인다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsPrepareResultEventTest {

    FurnaceTestServer server;
    CraftPlayer bukkit;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("Preparer");
        server.tick(3);
        bukkit = (CraftPlayer) Compat.player(tp.player());
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void resultSlotIsRewrittenFromTheEvent() throws Exception {
        var chest = Bukkit.createInventory(null, 27, "Box");
        chest.setItem(5, new org.bukkit.inventory.ItemStack(Material.GOLD_BLOCK, 3));
        bukkit.openInventory(chest);
        server.tick(3);
        AbstractContainerMenu m = org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$containerMenu(bukkit.getHandle());
        List<PrepareResultEvent> seen = new ArrayList<>();
        var rl = new RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
            if (e instanceof PrepareResultEvent ev) {
                seen.add(ev);
                ev.setResult(new org.bukkit.inventory.ItemStack(Material.DIAMOND, 2));
            }
        }, EventPriority.NORMAL, NmsBlockPlaceTest.fakePlugin(), false);
        PrepareResultEvent.getHandlerList().register(rl);
        try {
            CraftEventFactory.callPrepareResultEvent(m, 5);
            assertEquals(1, seen.size());
            assertEquals(Material.DIAMOND, bukkit.getOpenInventory().getTopInventory().getItem(5).getType());
            assertEquals(2, bukkit.getOpenInventory().getTopInventory().getItem(5).getAmount());
        } finally {
            PrepareResultEvent.getHandlerList().unregister(rl);
        }
    }
}
