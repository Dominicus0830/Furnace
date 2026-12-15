package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.TradeSelectEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Merchant;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.inventory.view.MerchantView;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Bukkit.createMerchant·HumanEntity#openMerchant·MerchantInventory·TradeSelectEvent: 플러그인 상인의 거래 창. */
class BukkitMerchantWindowTest {

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { RecorderPlugin.reset(); }

    private FurnaceTestServer start() throws Exception {
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        return FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
    }

    private static MerchantRecipe recipe(int maxUses) {
        MerchantRecipe r = new MerchantRecipe(new ItemStack(Material.DIAMOND), 0, maxUses, true);
        r.addIngredient(new ItemStack(Material.EMERALD, 3));
        return r;
    }

    @Test
    void customMerchantRecipesAreLive() throws Exception {
        try (FurnaceTestServer server = start()) {
            Merchant m = Bukkit.createMerchant(net.kyori.adventure.text.Component.text("Shop"));
            assertEquals(0, m.getRecipeCount());
            assertFalse(m.isTrading());
            assertNull(m.getTrader());
            m.setRecipes(java.util.List.of(recipe(5), recipe(7)));
            assertEquals(2, m.getRecipeCount());
            assertEquals(Material.DIAMOND, m.getRecipe(1).getResult().getType());
            m.getRecipe(1).setUses(3);   // Paper 처럼 돌려준 거래를 고치면 상인에 바로 반영된다
            assertEquals(3, m.getRecipe(1).getUses());
            m.setRecipe(0, recipe(9));
            assertEquals(9, m.getRecipe(0).getMaxUses());
            assertThrows(IndexOutOfBoundsException.class, () -> m.getRecipe(2));
            assertSame(Bukkit.createMerchant("x") instanceof Merchant ? Merchant.class : null, Merchant.class);
        }
    }

    @Test
    void openMerchantTradeSelectAndForce() throws Exception {
        try (FurnaceTestServer server = start()) {
            var a = server.join("Buyer");
            var b = server.join("Rival");
            server.tick(3);
            var pa = Compat.player(a.player());
            var pb = Compat.player(b.player());
            Merchant m = Bukkit.createMerchant(net.kyori.adventure.text.Component.text("Shop"));
            m.setRecipes(java.util.List.of(recipe(5), recipe(7)));

            var view = pa.openMerchant(m, false);
            assertNotNull(view);
            assertTrue(view instanceof MerchantView);
            server.tick(3);
            assertTrue(m.isTrading());
            assertEquals(pa.getUniqueId(), m.getTrader().getUniqueId());
            InventoryOpenEvent opened = RecorderPlugin.SEEN.stream().filter(InventoryOpenEvent.class::isInstance).map(InventoryOpenEvent.class::cast).findFirst().orElseThrow();
            assertEquals(InventoryType.MERCHANT, opened.getView().getType());
            assertSame(m, ((MerchantView) opened.getView()).getMerchant());

            var open = pa.getOpenInventory();
            assertEquals(InventoryType.MERCHANT, open.getType());
            MerchantInventory top = (MerchantInventory) open.getTopInventory();
            assertSame(m, top.getMerchant());
            assertEquals(3, top.getSize());
            assertEquals(0, top.getSelectedRecipeIndex());
            assertNull(top.getSelectedRecipe());

            // 거래 중이면 force 가 아닐 때 열지 못하고, force 면 앞 사람의 창을 닫고 연다
            assertNull(pb.openMerchant(m, false));
            assertNotNull(pb.openMerchant(m, true));
            server.tick(3);
            assertEquals(pb.getUniqueId(), m.getTrader().getUniqueId());
            assertEquals(InventoryType.CRAFTING, pa.getOpenInventory().getType());

            // 거래 선택: 이벤트가 오고, 취소하면 고르지 않는다
            RecorderPlugin.SEEN.clear();
            b.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_SELECT_TRADE, buf -> org.domi.furnace.server.net.io.Types.writeVarInt(buf, 1));
            server.tick(2);
            var ev = RecorderPlugin.SEEN.stream().filter(TradeSelectEvent.class::isInstance).map(TradeSelectEvent.class::cast).findFirst().orElseThrow();
            assertEquals(1, ev.getIndex());
            assertSame(m, ev.getMerchant());
            assertEquals(1, ((MerchantInventory) pb.getOpenInventory().getTopInventory()).getSelectedRecipeIndex());

            RecorderPlugin.ACTIONS.put("TradeSelectEvent", e -> ((TradeSelectEvent) e).setCancelled(true));
            b.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_SELECT_TRADE, buf -> org.domi.furnace.server.net.io.Types.writeVarInt(buf, 0));
            server.tick(2);
            assertEquals(1, ((MerchantInventory) pb.getOpenInventory().getTopInventory()).getSelectedRecipeIndex());
        }
    }
}
