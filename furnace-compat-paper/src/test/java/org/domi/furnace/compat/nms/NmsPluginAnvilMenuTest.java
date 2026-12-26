package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.inventory.InventoryType;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 플러그인이 만든 모루 창(docs/roadmap/plugin-menus-2026-12-19.md): AnvilGUI 꼴(하위 클래스가 결과 계산·닫기를 덮음)과 덮지 않은 모루가 서버 모루 짝에 붙는가.
 * 기대값은 Paper 1.21.1 의 동작(하위 클래스의 createResult·removed 가 불리고, 덮지 않으면 바닐라 모루가 돌려주기·결과 계산을 한다).
 * 플러그인의 필드 읽기·쓰기는 링커가 {@link FieldRedirects} 접근자로 바꾸므로 여기서 접근자를 바로 부른다. 비용 칸({@code cost} — {@code DataSlot} 은 ref 틀이라
 * 이 빌드에서 던진다)과 {@code ContainerLevelAccess.create} 는 전체 껍데기 시험 {@code PluginAnvilShellTest} 가 본다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsPluginAnvilMenuTest {

    FurnaceTestServer server;
    TestPlayer tp;
    CraftPlayer bukkit;

    /** AnvilGUI 의 판 감싸개와 같은 꼴: 결과 = 왼쪽 칸 복사, 닫을 때 아이템을 돌려주지 않는다(비용 0 쓰기는 전체 껍데기 시험). */
    static final class GuiAnvil extends AnvilMenu {
        int removedCalls;

        GuiAnvil(int containerId, Inventory inventory) {
            super(containerId, inventory);
            FieldRedirects.set$AbstractContainerMenu$checkReachable(this, false);
            setTitle(Component.literal("Gui"));
        }

        @Override
        public void createResult() {
            Slot output = getSlot(2);
            if (!output.hasItem()) output.set(getSlot(0).getItem().copy());
            broadcastChanges();
        }

        @Override
        public void removed(Player player) { removedCalls++; }

        @Override
        protected void clearContainer(Player player, Container container) {}
    }

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Smith");
        server.tick(3);
        bukkit = (CraftPlayer) Compat.player(tp.player());
    }

    @AfterAll
    void stop() { server.close(); }

    @BeforeEach
    void clear() {
        bukkit.getInventory().clear();
        server.tick(2);
    }

    /** AnvilGUI 의 여는 순서: 번호표 → 창 만들기 → containerMenu 에 넣기 → initMenu. */
    private <M extends AnvilMenu> M open(java.util.function.BiFunction<Integer, Inventory, M> make) {
        ServerPlayer sp = bukkit.getHandle();
        int id = sp.nextContainerCounter();
        M menu = make.apply(id, sp.getInventory());
        assertEquals(id, menu.containerId, "플러그인이 받은 번호표");
        FieldRedirects.set$Player$containerMenu(sp, menu);
        sp.initMenu(menu);
        return menu;
    }

    @Test
    void anvilGuiStyleMenuRunsThePluginOverrides() {
        ServerPlayer sp = bukkit.getHandle();
        GuiAnvil menu = open(GuiAnvil::new);
        assertSame(menu, FieldRedirects.get$Player$containerMenu(sp), "containerMenu 는 플러그인 객체 그대로");
        assertEquals("Gui", menu.getTitle().getString());
        assertFalse(FieldRedirects.get$AbstractContainerMenu$checkReachable(menu));

        var view = bukkit.getOpenInventory();
        assertEquals(InventoryType.ANVIL, view.getTopInventory().getType());
        assertEquals(menu.getBukkitView().getTopInventory(), view.getTopInventory(), "Bukkit 위 인벤토리 = 그 창");
        assertSame(menu.getBukkitView(), menu.getBukkitView());

        // 이름 바꾸기 → 서버 모루 → 플러그인 createResult(왼쪽 복사·비용 0)
        menu.getSlot(0).set(new ItemStack(Items.PAPER, 3));
        menu.setItemName("hello");
        assertEquals("hello", FieldRedirects.get$AnvilMenu$itemName(menu));
        assertEquals(Items.PAPER, menu.getSlot(2).getItem().getItem(), "결과 칸 = 플러그인 계산");
        assertEquals(Material.PAPER, view.getTopInventory().getItem(2).getType());
        assertEquals("hello", ((org.bukkit.inventory.AnvilInventory) menu.getBukkitView().getTopInventory()).getRenameText());

        // 닫기 → 플러그인 removed(아이템을 돌려주지 않는다)
        sp.doCloseContainer();
        assertEquals(1, menu.removedCalls);
        assertSame(FieldRedirects.get$Player$inventoryMenu(sp), FieldRedirects.get$Player$containerMenu(sp));
        assertFalse(bukkit.getInventory().contains(Material.PAPER), "덮은 removed 는 돌려주지 않는다");
        assertNotEquals(InventoryType.ANVIL, bukkit.getOpenInventory().getTopInventory().getType());
    }

    @Test
    void plainPluginAnvilIsTheVanillaAnvil() {
        ServerPlayer sp = bukkit.getHandle();
        AnvilMenu menu = open(AnvilMenu::new);
        menu.getSlot(0).set(new ItemStack(Items.DIRT, 5));
        menu.setItemName("named");
        // 바닐라 모루: 이름만 바꿔도 결과가 생기고 비용은 1 이상
        assertEquals(Items.DIRT, menu.getSlot(2).getItem().getItem());
        assertTrue(((org.bukkit.inventory.AnvilInventory) menu.getBukkitView().getTopInventory()).getRepairCost() >= 1);
        // 덮지 않은 닫기 = 바닐라: 입력 칸을 플레이어에게 돌려준다(결과는 사라진다)
        sp.doCloseContainer();
        server.tick(1);
        assertTrue(bukkit.getInventory().contains(Material.DIRT, 5), "입력 칸 돌려주기");
        assertSame(FieldRedirects.get$Player$inventoryMenu(sp), FieldRedirects.get$Player$containerMenu(sp));
    }
}
