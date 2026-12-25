package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * NMS shim "컨테이너 묶음": {@code ServerPlayer.getInventory()}·{@code containerMenu}·{@code inventoryMenu}. 기대값은 Paper 1.21.1 의 칸 번호·동작(Bukkit 쪽 같은
 * 칸과 견준다)이고, 접속한 플레이어의 인벤토리는 서버 인벤토리를 그대로 비춘다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsInventoryMenuTest {

    FurnaceTestServer server;
    TestPlayer tp;
    CraftPlayer bukkit;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Packer");
        server.awaitPlayersTicking();
        bukkit = (CraftPlayer) Compat.player(tp.player());
    }

    @AfterAll
    void stop() { server.close(); }

    /** 앞서 부른 일(창 여닫기·칸 쓰기)이 연결의 이벤트 루프를 지난 뒤 n 틱, 그 틱이 넘긴 일까지. 틱만 돌면 바쁜 컴퓨터에서 창이 아직 안 열렸거나 안 닫혔다. */
    private void settle(int n) {
        tp.sync();
        server.tick(n);
        tp.sync();
    }

    private void clear() {
        bukkit.getInventory().clear();
        settle(2);
    }

    @Test
    void slotNumbersAreTheVanillaOnesAndTheViewIsLive() {
        clear();
        var pi = bukkit.getInventory();
        pi.setItem(0, new org.bukkit.inventory.ItemStack(Material.STONE, 5));          // 핫바 첫 칸
        pi.setItem(20, new org.bukkit.inventory.ItemStack(Material.DIRT, 7));          // 주 칸
        pi.setBoots(new org.bukkit.inventory.ItemStack(Material.IRON_BOOTS));          // 36
        pi.setHelmet(new org.bukkit.inventory.ItemStack(Material.DIAMOND_HELMET));     // 39
        pi.setItemInOffHand(new org.bukkit.inventory.ItemStack(Material.SHIELD));      // 40
        settle(2);
        Inventory inv = bukkit.getHandle().getInventory();
        assertSame(inv, bukkit.getHandle().getInventory(), "플레이어마다 같은 객체");
        assertEquals(41, inv.getContainerSize());
        assertEquals(Items.STONE, inv.getItem(0).getItem());
        assertEquals(5, inv.getItem(0).getCount());
        assertEquals(Items.DIRT, inv.getItem(20).getItem());
        assertEquals(Items.IRON_BOOTS, inv.getItem(36).getItem());
        assertEquals(Items.DIAMOND_HELMET, inv.getItem(39).getItem());
        assertEquals(Items.SHIELD, inv.getItem(Inventory.SLOT_OFFHAND).getItem());
        assertSame(ItemStack.EMPTY, inv.getItem(41), "범위 밖은 EMPTY");
        assertSame(ItemStack.EMPTY, inv.getItem(-1));
        // 필드 목록도 같은 번호를 본다
        assertEquals(36, inv.items.size());
        assertEquals(4, inv.armor.size());
        assertEquals(1, inv.offhand.size());
        assertEquals(Items.STONE, inv.items.get(0).getItem());
        assertEquals(Items.DIAMOND_HELMET, inv.armor.get(3).getItem());
        assertEquals(Items.IRON_BOOTS, inv.getArmor(0).getItem());
        assertEquals(Items.SHIELD, inv.offhand.get(0).getItem());
        // getContents 는 items → armor → offhand 순서(Paper)
        var all = inv.getContents();
        assertEquals(41, all.size());
        assertEquals(Items.IRON_BOOTS, all.get(36).getItem());
        assertFalse(inv.isEmpty());
        // 고치면 그 칸에 되쓴다(바닐라: 칸에 든 객체)
        inv.getItem(0).shrink(2);
        assertEquals(3, bukkit.getInventory().getItem(0).getAmount());
        // 쓰기: setItem 은 칸을 바꾸고 Bukkit 도 본다
        inv.setItem(1, new ItemStack(Items.COBBLESTONE, 9));
        assertEquals(Material.COBBLESTONE, bukkit.getInventory().getItem(1).getType());
        assertEquals(9, bukkit.getInventory().getItem(1).getAmount());
        inv.setItem(99, new ItemStack(Items.COBBLESTONE, 1));   // 범위 밖은 조용히 무시(바닐라)
        inv.items.set(2, new ItemStack(Items.GOLD_INGOT, 4));
        assertEquals(Material.GOLD_INGOT, bukkit.getInventory().getItem(2).getType());
    }

    @Test
    void removeAddAndContainsFollowTheVanillaRules() {
        clear();
        Inventory inv = bukkit.getHandle().getInventory();
        assertTrue(inv.isEmpty());
        inv.setItem(3, new ItemStack(Items.DIAMOND, 10));
        ItemStack part = inv.removeItem(3, 4);
        assertEquals(4, part.getCount());
        assertEquals(6, inv.getItem(3).getCount());
        assertEquals(6, inv.removeItem(3, 100).getCount(), "있는 만큼만");
        assertTrue(inv.getItem(3).isEmpty());
        assertSame(ItemStack.EMPTY, inv.removeItem(3, 1), "빈 칸");
        inv.setItem(4, new ItemStack(Items.EMERALD, 2));
        ItemStack whole = inv.removeItemNoUpdate(4);
        assertEquals(2, whole.getCount());
        assertTrue(inv.getItem(4).isEmpty());
        // add: 같은 종류를 먼저 합치고(든 칸 → 왼손 → 0..35), 남은 것은 첫 빈 칸에, 못 넣은 나머지는 스택에 남는다
        inv.setItem(5, new ItemStack(Items.STONE, 60));
        ItemStack more = new ItemStack(Items.STONE, 10);
        assertTrue(inv.add(more));
        assertTrue(more.isEmpty());
        assertEquals(64, inv.getItem(5).getCount());
        assertEquals(6, inv.getItem(0).getCount(), "남은 6개는 첫 빈 칸(0번)에");
        assertEquals(Items.STONE, inv.getItem(0).getItem());
        // 꽉 차면 거짓
        for (int i = 0; i < 36; i++) inv.setItem(i, new ItemStack(Items.DIRT, 64));
        ItemStack none = new ItemStack(Items.STONE, 3);
        assertFalse(inv.add(none));
        assertEquals(3, none.getCount());
        assertEquals(-1, inv.getFreeSlot());
        assertTrue(inv.contains(new ItemStack(Items.DIRT, 1)));
        assertFalse(inv.contains(new ItemStack(Items.STONE, 1)));
        assertTrue(inv.contains(s -> s.is(Items.DIRT)));
        assertEquals(0, inv.findSlotMatchingItem(new ItemStack(Items.DIRT)));
        inv.clearContent();
        assertTrue(inv.isEmpty());
        assertEquals(0, inv.getFreeSlot());
        settle(1);
        assertTrue(bukkit.getInventory().getItem(0) == null || bukkit.getInventory().getItem(0).getType().isAir());
    }

    @Test
    void selectedFollowsTheServerAndWritesGoBack() {
        clear();
        bukkit.getInventory().setItem(2, new org.bukkit.inventory.ItemStack(Material.STICK, 3));
        settle(2);
        bukkit.getInventory().setHeldItemSlot(2);
        settle(2);
        Inventory inv = bukkit.getHandle().getInventory();
        assertEquals(2, inv.selected);
        assertEquals(Items.STICK, inv.getSelected().getItem());
        // 플러그인이 필드에 쓴 값은 다음 메서드 호출 때 서버에 알린다
        inv.selected = 5;
        assertTrue(inv.getSelected().isEmpty());   // 서버가 바꾸는 동안에도 쓴 값 그대로
        assertEquals(5, inv.selected);
        settle(2);
        assertEquals(5, bukkit.getInventory().getHeldItemSlot());
        assertEquals(5, inv.selected);
        // 서버가 바꾼 값은 다음 호출 때 보인다
        bukkit.getInventory().setHeldItemSlot(2);
        settle(2);
        assertEquals(Items.STICK, inv.getSelected().getItem());
        assertEquals(2, inv.selected);
        assertTrue(Inventory.isHotbarSlot(8));
        assertFalse(Inventory.isHotbarSlot(9));
    }

    @Test
    void inventoryMenuIsTheInventoryWindowAndContainerMenuStartsAsIt() {
        clear();
        bukkit.getInventory().setItem(7, new org.bukkit.inventory.ItemStack(Material.APPLE, 2));
        bukkit.getInventory().setChestplate(new org.bukkit.inventory.ItemStack(Material.IRON_CHESTPLATE));
        settle(2);
        ServerPlayer p = bukkit.getHandle();   // getHandle 이 필드를 서버 창에 맞춘다
        assertSame(org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$inventoryMenu(p), org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$containerMenu(p), "열린 창이 없으면 containerMenu 는 inventoryMenu");
        InventoryMenu menu = org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$inventoryMenu(p);
        assertEquals(0, menu.containerId);
        assertEquals(46, menu.slots.size());
        assertSame(menu, org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$inventoryMenu(bukkit.getHandle()), "플레이어마다 같은 객체");
        assertEquals(Items.APPLE, menu.getSlot(36 + 7).getItem().getItem(), "핫바 칸은 창 번호 36..44");
        assertEquals(Items.IRON_CHESTPLATE, menu.getSlot(6).getItem().getItem(), "가슴 갑옷은 창 번호 6");
        assertSame(p.getInventory(), menu.getSlot(36 + 7).container, "플레이어 인벤토리 칸의 컨테이너는 그 플레이어의 Inventory");
        assertEquals(7, menu.getSlot(36 + 7).getContainerSlot());
        assertEquals(38, menu.getSlot(6).getContainerSlot(), "가슴 갑옷(창 6)은 Inventory 38");
        // 서버 인벤토리 창의 동작(이식 줄, 표지 hand): 커서 칸·상태 번호·시프트 클릭·제작 칸 비우기
        menu.setCarried(new ItemStack(Items.STICK, 3));
        assertEquals(3, menu.getCarried().getCount());
        menu.getCarried().shrink(1);
        assertEquals(2, menu.getCarried().getCount(), "인벤토리 창의 커서 칸도 묶인 스택");
        menu.setCarried(ItemStack.EMPTY);
        assertTrue(menu.getCarried().isEmpty());
        int state = menu.getStateId();
        assertEquals((state + 1) & 32767, menu.incrementStateId());
        assertTrue(menu.stillValid(p));
        ItemStack moved = menu.quickMoveStack(p, 36 + 7);   // 핫바 → 주 칸 9..35 의 첫 빈 칸(바닐라 InventoryMenu.quickMoveStack)
        assertEquals(Items.APPLE, moved.getItem());
        assertEquals(Material.APPLE, bukkit.getInventory().getItem(9).getType());
        assertTrue(bukkit.getInventory().getItem(7) == null || bukkit.getInventory().getItem(7).getType() == Material.AIR);
        menu.getSlot(1).set(new ItemStack(Items.OAK_PLANKS, 2));   // 제작 칸 0
        assertEquals(Items.OAK_PLANKS, menu.getSlot(1).getItem().getItem());
        menu.getSlot(1).set(ItemStack.EMPTY);
        assertTrue(menu.getSlot(1).getItem().isEmpty());
    }

    @Test
    void anOpenWindowIsAViewOfTheServerWindow() throws Exception {
        clear();
        bukkit.getInventory().setItem(3, new org.bukkit.inventory.ItemStack(Material.BREAD, 4));
        var chest = Bukkit.createInventory(null, 27, "Box");
        chest.setItem(5, new org.bukkit.inventory.ItemStack(Material.GOLD_BLOCK, 3));
        bukkit.openInventory(chest);
        settle(3);
        ServerPlayer p = bukkit.getHandle();
        AbstractContainerMenu m = org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$containerMenu(p);
        assertNotSame(org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$inventoryMenu(p), m);
        assertTrue(m.containerId > 0);
        assertEquals("minecraft:generic_9x3", ((MenuType<?>) m.getType()).furnaceKey());
        assertEquals(27 + 36, m.slots.size());
        // 창의 컨테이너 칸은 마지막으로 알린 값, 플레이어 칸은 지금 값
        assertEquals(Items.GOLD_BLOCK, m.getSlot(5).getItem().getItem());
        assertEquals(3, m.getSlot(5).getItem().getCount());
        Slot mine = m.getSlot(27 + 27 + 3);   // 창의 핫바 칸 3 = Inventory 3
        assertSame(p.getInventory(), mine.container);
        assertEquals(Items.BREAD, mine.getItem().getItem());
        mine.getItem().shrink(1);
        assertEquals(3, bukkit.getInventory().getItem(3).getAmount(), "플레이어 칸은 고치면 되쓴다");
        mine.set(new ItemStack(Items.CARROT, 2));
        assertEquals(Material.CARROT, bukkit.getInventory().getItem(3).getType());
        assertEquals(m.slots.size(), m.getItems().size());
        assertTrue(m.isValidSlotIndex(-999));
        assertTrue(m.isValidSlotIndex(62));
        assertFalse(m.isValidSlotIndex(63));
        // 창이 가진 컨테이너 칸도 Paper 처럼 고치면 서버 컨테이너에 되쓴다(창 줄과 같은 잠금·스레드 규칙 — kinds/container.md)
        m.getSlot(5).getItem().shrink(1);
        assertEquals(2, chest.getItem(5).getAmount());
        m.getSlot(5).set(new ItemStack(Items.DIRT));
        assertEquals(Material.DIRT, chest.getItem(5).getType());
        m.getSlot(5).set(new ItemStack(Items.GOLD_BLOCK, 3));
        assertTrue(m.getCarried().isEmpty());
        // 커서 칸·상태 번호·유효성은 서버 창의 것(이식 줄, 표지 hand)
        ItemStack cursor = new ItemStack(Items.DIRT, 2);
        m.setCarried(cursor);
        assertEquals(Items.DIRT, m.getCarried().getItem());
        assertEquals(2, m.getCarried().getCount());
        // 바닐라: 커서 칸은 객체를 그대로 든다 — 넘긴 객체도, 돌려받은 객체도 고치면 커서 칸이 바뀐다
        cursor.grow(3);
        assertEquals(5, m.getCarried().getCount());
        ItemStack got = m.getCarried();
        got.shrink(4);
        assertEquals(1, m.getCarried().getCount());
        m.setCarried(new ItemStack(Items.STONE));
        got.shrink(1);   // 칸이 바뀐 뒤의 옛 객체는 떨어져서 칸을 안 바꾼다
        assertEquals(Items.STONE, m.getCarried().getItem());
        m.setCarried(ItemStack.EMPTY);
        assertTrue(m.getCarried().isEmpty());
        int state = m.getStateId();
        assertEquals((state + 1) & 32767, m.incrementStateId());
        assertEquals((state + 1) & 32767, m.getStateId());
        assertTrue(m.stillValid(p), "Bukkit 이 만든 창은 거리 검사 없음");
        assertEquals(m.containerId, org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$containerMenu(bukkit.getHandle()).containerId);
        // Bukkit 쪽 같은 창
        assertSame(bukkit.getOpenInventory().getTopInventory(), m.getBukkitView().getTopInventory());
        // 다른 스레드에서도 읽힌다
        var seen = new AtomicReference<Object>();
        var t = new Thread(() -> {
            try {
                seen.set(m.getSlot(5).getItem().getItem());
            } catch (Throwable e) {
                seen.set(e);
            }
        });
        t.start();
        t.join(10_000);
        assertSame(Items.GOLD_BLOCK, seen.get());
        // 창 종류 클래스의 칸 메서드: 서버 창 보기에서도 바닐라 칸 번호로 답한다
        var chestMenu = (net.minecraft.world.inventory.ChestMenu) m;
        assertSame(chestMenu.getSlot(0).container, chestMenu.getContainer());
        // 시프트 클릭: 서버 창 규칙으로 상자 칸 5 → 플레이어 핫바 끝부터(바닐라 ChestMenu.quickMoveStack)
        ItemStack moved = m.quickMoveStack(p, 5);
        assertEquals(Items.GOLD_BLOCK, moved.getItem());
        assertEquals(3, moved.getCount());
        assertTrue(chest.getItem(5) == null || chest.getItem(5).getType() == Material.AIR);
        assertEquals(Material.GOLD_BLOCK, bukkit.getInventory().getItem(8).getType());
        // 창을 닫으면 containerMenu 는 다시 inventoryMenu
        ItemStack held = mine.getItem();   // 닫기 전에 쥔 플레이어 칸의 스택
        bukkit.closeInventory();
        settle(3);
        // 닫힌 뒤에도 쥔 스택을 고치면 바닐라처럼 그 인벤토리 칸에 되쓴다(예외 없이)
        held.shrink(1);
        assertEquals(1, bukkit.getInventory().getItem(3).getAmount(), "닫힌 창에서 쥔 스택도 인벤토리 칸에 되쓴다");
        ServerPlayer again = bukkit.getHandle();
        assertSame(org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$inventoryMenu(again), org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$containerMenu(again));
        // 닫힌 창의 칸을 읽으면 조용히 틀린 값을 주지 않는다
        assertThrows(UnsupportedNmsCall.class, () -> m.getSlot(5).getItem());
    }

    @Test
    void aPlayerNotInTheWorldHasItsOwnInventory() {
        var level = ((CraftWorld) bukkit.getWorld()).getHandle();
        var fake = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.nameUUIDFromBytes("inv".getBytes()), "[Inv]"),
                new ClientInformation("en_US", 16, ChatVisiblity.FULL, true, 0, HumanoidArm.RIGHT, false, false, net.minecraft.server.level.ParticleStatus.ALL));
        Inventory inv = fake.getInventory();
        assertTrue(inv.isEmpty());
        ItemStack stone = new ItemStack(Items.STONE, 3);
        fake.setItemInHand(InteractionHand.MAIN_HAND, stone);
        assertSame(stone, inv.getItem(0), "바닐라: 월드에 없는 플레이어의 주 손은 제 인벤토리의 고른 칸");
        assertSame(stone, inv.getSelected());
        ItemStack boots = new ItemStack(Items.IRON_BOOTS);
        inv.setItem(36, boots);
        assertSame(boots, inv.getArmor(0));
        assertSame(boots, fake.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET));
        // 제 인벤토리는 서버와 이어지지 않는다
        assertTrue(bukkit.getInventory().getItem(0) == null || bukkit.getInventory().getItem(0).getType() != Material.STONE || bukkit.getInventory().getItem(0).getAmount() != 3);
        // 바닐라 생성자의 인벤토리도 같다 + add 규칙
        Inventory own = new Inventory(fake);
        ItemStack dirt = new ItemStack(Items.DIRT, 70);
        assertTrue(own.add(dirt));
        assertTrue(dirt.isEmpty());
        assertEquals(64, own.getItem(0).getCount());
        assertEquals(6, own.getItem(1).getCount());
        // 인벤토리 창도 제 칸으로 만든다
        InventoryMenu menu = new InventoryMenu(own, true, fake);
        assertEquals(46, menu.slots.size());
        assertSame(own.getItem(0), menu.getSlot(36).getItem());
        assertSame(org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$inventoryMenu(fake), org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$containerMenu(fake));
        assertEquals(0, org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$containerMenu(fake).containerId);
    }

    @Test
    void twoThreadsAddingAtTheSameTimeLoseNothing() throws Exception {
        clear();
        ServerPlayer p = bukkit.getHandle();
        Inventory inv = p.getInventory();
        int per = 40;
        Runnable job = () -> {
            for (int i = 0; i < per; i++) inv.add(new ItemStack(Items.DIRT, 1));
        };
        var a = new Thread(job);
        var b = new Thread(job);
        a.start();
        b.start();
        a.join(30_000);
        b.join(30_000);
        int total = 0;
        for (var st : bukkit.getInventory().getContents()) if (st != null && st.getType() == Material.DIRT) total += st.getAmount();
        assertEquals(2 * per, total, "두 스레드가 동시에 넣어도 하나도 잃거나 겹치지 않는다");
        clear();
    }

    @Test
    void nextContainerCounterCyclesOneToHundredLikeVanilla() {
        ServerPlayer handle = bukkit.getHandle();
        int first = handle.nextContainerCounter();
        assertTrue(first >= 1 && first <= 100);
        int prev = first;
        for (int i = 0; i < 205; i++) {
            int next = handle.nextContainerCounter();
            assertEquals(prev % 100 + 1, next, "1..100 순환, 0 은 인벤토리 창이라 건너뛴다");
            prev = next;
        }
    }

    @Test
    void itemStackSetItemKeepsCountAndPopTimeIsCopied() {
        ItemStack stack = new ItemStack(Items.STONE, 5);
        stack.setPopTime(7);
        stack.setItem(Items.DIRT);
        assertSame(Items.DIRT, stack.getItem(), "종류만 바뀐다");
        assertEquals(5, stack.getCount(), "개수는 그대로");
        assertEquals(7, stack.getPopTime());
        assertEquals(7, stack.copy().getPopTime(), "바닐라 copy 가 popTime 을 옮긴다");
        assertThrows(IllegalStateException.class, () -> ItemStack.EMPTY.setItem(Items.DIRT));
    }
}
